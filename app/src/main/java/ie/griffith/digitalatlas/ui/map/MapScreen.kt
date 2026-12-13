package ie.griffith.digitalatlas.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment
import ie.griffith.digitalatlas.data.model.Place
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.GradientDrawable
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ie.griffith.digitalatlas.ui.theme.CoralTertiaryLight
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalHapticFeedback
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.SettingsRepository
import ie.griffith.digitalatlas.sensors.AccelerometerEffect
import ie.griffith.digitalatlas.sensors.ShakeDetector
import ie.griffith.digitalatlas.sensors.TiltPanner
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp


//starting position, centred on ireland
private const val START_LAT = 53.4
private const val START_LON = -7.9
private const val START_ZOOM = 6.5

//how close and how fast the map zooms in when flying to a pinned place
private const val FLY_TO_ZOOM = 12.0
private const val FLY_TO_SPEED_MS = 1_200L
//the usual "you are here" blue that map apps use, so people recognise it straight away
private const val MY_LOCATION_BLUE = 0xFF1A73E8.toInt()

//Milestone 1 feedback correction
//dark mode filter for the map tiles. inverting on its own turned the sea brown and the land purple,
//so the colours are inverted and then rotated 180 degrees round the colour wheel, which brings
//the real colours back (blue sea, green parks) but dark. everything is then dimmed to 80%
//and a dark slate base is added so it matches the app's dark theme.
//each row works out one colour channel: red, green, blue, alpha (last number = amount added)
private val DarkMapFilter = ColorMatrixColorFilter(
    floatArrayOf(
        0.4592f, -1.1440f, -0.1152f, 0f, 226f,
        -0.3408f, -0.3440f, -0.1152f, 0f, 234f,
        -0.3408f, -1.1440f, 0.6848f, 0f, 240f,
        0f, 0f, 0f, 1f, 0f
    )
)

//the search box and the place card stop at this width on wide screens like landscape,
//so the map still shows around them. narrower than any phone in portrait, so it only matters in landscape
private val MAX_OVERLAY_WIDTH = 420.dp
//the thin one-row card in landscape needs a bit more width for its buttons
private val COMPACT_CARD_WIDTH = 600.dp

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    //"see details" on the card, MainActivity opens PlaceDetailActivity from this
    onSeeDetails: (Place) -> Unit = {},
    //extra space on the left of the search box for the "show menu" button, when the rail is hidden in landscape
    searchStartInset: Dp = 0.dp,
    viewModel: MapViewModel = viewModel()
) {
    val context = LocalContext.current
    //pixels per dp, used to size the pins and the blue dot the same on every screen
    val screenDensity = LocalDensity.current.density
    val lifecycleOwner = LocalLifecycleOwner.current
    //touching the map or its buttons takes the focus away from the search box, which closes the keyboard
    //and the recently viewed list. it only notices the touch, the map still gets it as normal
    val focusManager = LocalFocusManager.current
    val closeSearchOnTouch = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            focusManager.clearFocus()
        }
    }

    //rememberSaveable survives switching tabs, so the map reopens where the user left it
    var savedLat by rememberSaveable { mutableDoubleStateOf(START_LAT) }
    var savedLon by rememberSaveable { mutableDoubleStateOf(START_LON) }
    var savedZoom by rememberSaveable { mutableDoubleStateOf(START_ZOOM) }

    //checking the theme's background instead of the phone setting,
    //so this still works once the user can pick light/dark in settings
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    //same red-coral pin in light and dark mode, the dark theme's lighter coral looked orange on the dark map
    val pinColor = CoralTertiaryLight.toArgb()
    //reading this here so the map gets updated whenever the selected point changes
    val selectedPoint = viewModel.selectedPoint
    //every saved pin from the database, the markers get redrawn whenever this list changes
    val pins by viewModel.pins.collectAsStateWithLifecycle()
    //recently opened places for the search box
    val recentPlaces by viewModel.recentPlaces.collectAsStateWithLifecycle()
    //teal for saved pins so they look different from the coral pin of the place being looked at
    val savedPinColor = MaterialTheme.colorScheme.primary.toArgb()

    //the blue "you are here" dot, null until the user presses the location button
    val myLocation = viewModel.myLocation
    //for reading strings outside of compose text, e.g. the marker title and the messages
    val resources = LocalResources.current
    //holds the location messages shown at the bottom of the map
    val snackbarHostState = remember { SnackbarHostState() }
    //the permission popup, android shows it and then tells us what the user picked
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        //either precise or approximate is enough to find the user
        if (granted.values.any { it }) viewModel.locateUser() else viewModel.onLocationDenied()
    }

    //creating the mapview once and remembering it, otherwise every recomposition would build a new map
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            //scaling tiles to the screen density, otherwise on high dpi phones the map text is tiny
            isTilesScaledToDpi = true
            //hiding osmdroid's own +/- buttons, the app draws its own material ones on top of the map instead
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

            //stopping the world from repeating sideways and scrolling into empty grey space
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(
                MapView.getTileSystem().maxLatitude,
                MapView.getTileSystem().minLatitude,
                0
            )
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            controller.setZoom(savedZoom)
            controller.setCenter(GeoPoint(savedLat, savedLon))
            //openstreetmap's tile policy requires the attribution to be visible on the map
            overlays.add(CopyrightOverlay(context))
            //saving the position every time the user drags or zooms
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    savedLat = mapCenter.latitude
                    savedLon = mapCenter.longitude
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    savedZoom = zoomLevelDouble
                    return false
                }
            })
            //listening for taps, added at index 0 so it sits underneath everything else
            //and the pin on top still gets its own taps first
            overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    if (p == null) return false
                    viewModel.onMapTapped(p.latitude, p.longitude)
                    return true
                }

                //long press isn't used yet
                override fun longPressHelper(p: GeoPoint?): Boolean = false
            }))
        }
    }

    //one marker for the selected place, moved around instead of making a new one on every tap
    val selectionMarker = remember(mapView) {
        Marker(mapView).apply {
            //anchoring at the bottom centre so the tip of the pin points at the exact spot
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            //the preview card shows the place info, so turning off osmdroid's default popup bubble
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true }
        }
    }
    //only rebuilding the pin when the theme colour changes
    val pinIcon = remember(pinColor) {
        AtlasPinDrawable(
            fillColor = pinColor,
            dotColor = android.graphics.Color.WHITE,
            density = screenDensity
        )
    }
    //teal version of the same pin for saved places
    val savedPinIcon = remember(savedPinColor) {
        AtlasPinDrawable(
            fillColor = savedPinColor,
            dotColor = android.graphics.Color.WHITE,
            density = screenDensity
        )
    }
    //one marker per saved pin, stored by the pin's database id so each can be added or removed on its own
    val pinMarkers = remember(mapView) { mutableMapOf<Long, Marker>() }

    //blue dot for the user's own location, a plain circle so it can't be mixed up with the place pins
    val myLocationMarker = remember(mapView) {
        val density = screenDensity
        Marker(mapView).apply {
            //centred on the spot, unlike the pins which point down at it
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            title = resources.getString(R.string.you_are_here)
            icon = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setSize((18 * density).toInt(), (18 * density).toInt())
                setColor(MY_LOCATION_BLUE)
                //white ring so the dot stands out on both the light and dark map
                setStroke((3 * density).toInt(), android.graphics.Color.WHITE)
            }
            //tapping the dot does nothing, returning true stops the tap reaching the map underneath
            setOnMarkerClickListener { _, _ -> true }
        }
    }

    //pausing and resuming the map with the activity so it stops loading tiles in the background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            //freeing the map's tile threads and memory when leaving the map tab
            mapView.onDetach()
        }
    }

    //flying to a place when asked, e.g. after tapping a pin in the pinned list.
    //post{} waits until the map has been laid out, since it was only just created when the tab opened
    val flyToTarget = viewModel.flyToTarget
    LaunchedEffect(flyToTarget) {
        if (flyToTarget != null) {
            mapView.post { mapView.controller.animateTo(flyToTarget, FLY_TO_ZOOM, FLY_TO_SPEED_MS) }
            viewModel.onFlyToHandled()
        }
    }

    //the sensor switches from settings. both off until the saved values load, so nothing fires by accident
    val settingsRepository = remember { SettingsRepository(context.applicationContext) }
    val shakeEnabled by settingsRepository.shakeEnabled.collectAsStateWithLifecycle(initialValue = false)
    val tiltEnabled by settingsRepository.tiltEnabled.collectAsStateWithLifecycle(initialValue = false)
    //a short buzz when a shake is picked up, so the user knows it worked
    val haptics = LocalHapticFeedback.current
    val shakeDetector = remember {
        ShakeDetector {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.discoverRandomPlace()
        }
    }
    //moving the centre of the map a few pixels for every tilt reading
    val tiltPanner = remember(mapView) {
        TiltPanner { dx, dy ->
            val centre =
                mapView.projection.fromPixels(mapView.width / 2 + dx, mapView.height / 2 + dy)
            mapView.controller.setCenter(centre)
        }
    }
    //one accelerometer listener feeds both features. it's only registered while one of them is switched on
    //and the map is on screen
    AccelerometerEffect(enabled = shakeEnabled || tiltEnabled) { x, y, z ->
        if (shakeEnabled) shakeDetector.onReading(x, y, z)
        if (tiltEnabled) tiltPanner.onReading(x, y, z)
    }

    //showing a message when the location couldn't be found, with a button to the right settings page.
    //the message is cleared after it's shown, so it doesn't come back after rotating the phone
    val locationProblem = viewModel.locationProblem
    LaunchedEffect(locationProblem) {
        if (locationProblem != null) {
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(locationProblem.messageRes()),
                //no settings button for "not found", there's nothing to change there
                actionLabel = if (locationProblem == LocationProblem.NOT_FOUND) null
                else resources.getString(R.string.open_settings),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) openSettingsFor(context, locationProblem)
            viewModel.onLocationProblemShown()
        }
    }

    //BoxWithConstraints instead of Box so the buttons can be placed differently in landscape
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        //wrapping osmdroid in AndroidView as it is a classic Android View, therefore sitting it inside Compose
        AndroidView(
            factory = { mapView },
            //clipToBounds stops the map drawing outside its own box. without it the map
            //was drawn over the side rail in landscape
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(closeSearchOnTouch),
            //update runs again whenever the theme or the selected point changes
            update = { map ->
                //darkening the tiles in dark mode so the map isn't bright white
                map.overlayManager.tilesOverlay.setColorFilter(
                    if (darkMap) DarkMapFilter else null
                )

                //removing the markers of pins that have been deleted
                val pinIds = pins.map { it.id }.toSet()
                pinMarkers.keys.filter { it !in pinIds }.forEach { id ->
                    map.overlays.remove(pinMarkers.remove(id))
                }
                //adding a marker for every new pin. index 1 puts it just above the tap listener,
                //so the coral pin of the selected place is still drawn on top
                pins.forEach { pin ->
                    val marker = pinMarkers.getOrPut(pin.id) {
                        Marker(map).apply {
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            infoWindow = null
                            //read out by screen readers
                            title = pin.name
                            //tapping a saved pin opens its card without looking it up again
                            setOnMarkerClickListener { _, _ ->
                                viewModel.onPinTapped(pin.id)
                                true
                            }
                        }.also { map.overlays.add(1, it) }
                    }
                    marker.position = GeoPoint(pin.latitude, pin.longitude)
                    marker.icon = savedPinIcon
                }

                //showing, moving or hiding the pin depending on what's selected
                if (selectedPoint == null) {
                    map.overlays.remove(selectionMarker)
                } else {
                    selectionMarker.position = selectedPoint
                    selectionMarker.icon = pinIcon
                    if (!map.overlays.contains(selectionMarker)) map.overlays.add(selectionMarker)
                }

                //the blue dot, added after the pins so it's drawn on top of them
                if (myLocation == null) {
                    map.overlays.remove(myLocationMarker)
                } else {
                    myLocationMarker.position = myLocation
                    if (!map.overlays.contains(myLocationMarker)) map.overlays.add(myLocationMarker)
                }
                map.invalidate()
            }
        )

        //search box across the top, leaving room on the right for the column of map buttons.
        //searchStartInset makes room on the left for the "show menu" button when the side rail is hidden
        MapSearchBar(
            query = viewModel.searchQuery,
            state = viewModel.searchState,
            recentPlaces = recentPlaces,
            onQueryChange = viewModel::onSearchQueryChange,
            onResultClick = viewModel::onSearchResultClick,
            onClear = viewModel::clearSearch,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp + searchStartInset, top = 12.dp, end = 72.dp)
                .widthIn(max = MAX_OVERLAY_WIDTH)
        )

        //all the map buttons in one column on the right, starting beside the search box
        MapControls(
            isLocating = viewModel.isLocating,
            //only asks for permission the first time, after that it goes straight to finding the user
            onMyLocation = {
                if (hasLocationPermission(context)) viewModel.locateUser()
                else permissionLauncher.launch(LOCATION_PERMISSIONS)
            },
            onDiscover = viewModel::discoverRandomPlace,
            onZoomIn = { mapView.controller.zoomIn() },
            onZoomOut = { mapView.controller.zoomOut() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 20.dp, end = 16.dp)
                .then(closeSearchOnTouch)
        )

        //card slides up from the bottom when a place is selected and back down when it's closed
        AnimatedVisibility(
            visible = selectedPoint != null,
            modifier = Modifier
                //in landscape the card sits bottom left under the search box, leaving the middle of the map clear
                .align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                //in landscape the card is a thin row, wide enough for its buttons but not the whole map
                .widthIn(max = if (wide) COMPACT_CARD_WIDTH else MAX_OVERLAY_WIDTH),
            enter = slideInVertically { fullHeight -> fullHeight } + fadeIn(),
            exit = slideOutVertically { fullHeight -> fullHeight } + fadeOut()
        ) {
            //the place on the card, null while it's loading or there's nothing there
            val shownPlace = (viewModel.lookupState as? PlaceLookupState.Found)?.place
            PlacePreviewCard(
                state = viewModel.lookupState,
                //checking the saved pins so the button says "pinned" for places that are already saved
                isPinned = shownPlace != null && pins.any {
                    it.latitude == shownPlace.latitude && it.longitude == shownPlace.longitude
                },
                //landscape gets the thin one-row card
                compact = wide,
                onSeeDetails = onSeeDetails,
                onPinClick = viewModel::togglePin,
                onRetry = viewModel::retry,
                onClose = viewModel::clearSelection
            )
        }
        //location messages pop up from the bottom, on top of the card if it's open
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    //back button closes the card first instead of leaving the app
    BackHandler(enabled = selectedPoint != null) {
        viewModel.clearSelection()
    }

    //back closes the search first, it's added after the card's handler so it gets the back press first
    BackHandler(enabled = viewModel.searchQuery.isNotEmpty()) {
        viewModel.clearSearch()
    }
}

//the message shown for each location problem
@StringRes
private fun LocationProblem.messageRes(): Int = when (this) {
    LocationProblem.PERMISSION_DENIED -> R.string.location_denied
    LocationProblem.LOCATION_OFF -> R.string.location_off
    LocationProblem.NOT_FOUND -> R.string.location_not_found
}

//implicit intents to the phone's own settings: the app's permission page if location was denied,
//or the location page if location is switched off for the whole phone
private fun openSettingsFor(context: Context, problem: LocationProblem) {
    val intent = when (problem) {
        LocationProblem.PERMISSION_DENIED -> Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        LocationProblem.LOCATION_OFF -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        LocationProblem.NOT_FOUND -> return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show()
    }
}