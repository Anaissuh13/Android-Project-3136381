package ie.griffith.digitalatlas.ui.map

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ie.griffith.digitalatlas.data.CacheRepository
import ie.griffith.digitalatlas.data.PinRepository
import ie.griffith.digitalatlas.data.DISCOVER_CITIES
import ie.griffith.digitalatlas.data.DiscoverCity
import ie.griffith.digitalatlas.data.local.PinnedPlace
import ie.griffith.digitalatlas.data.local.toPlace
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.network.NominatimClient
import ie.griffith.digitalatlas.network.PhotonClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint


//every state the preview card can be in, using a sealed interface so the
//card's when() has to handle all of them
sealed interface PlaceLookupState {
    data object Idle : PlaceLookupState
    data object Loading : PlaceLookupState
    data class Found(val place: Place) : PlaceLookupState
    data object NothingHere : PlaceLookupState
    data object Error : PlaceLookupState
}

//AndroidViewModel instead of ViewModel because the database needs the app's context
class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val pinRepository = PinRepository(application)
    private val cacheRepository = CacheRepository(application)

    //every pinned place, so the map can draw a marker for each one.
    //stateIn turns room's flow into a value the screen can read straight away,
    //WhileSubscribed stops listening to the database 5 seconds after the map screen goes away
    val pins: StateFlow<List<PinnedPlace>> = pinRepository.allPins
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    //the last few places opened, shown when the search box is clicked, they work offline
    val recentPlaces: StateFlow<List<Place>> = cacheRepository.recentPlaces
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    //where the pin is, null when nothing is selected
    //private set so only the viewmodel can change it, the screen just reads it
    var selectedPoint by mutableStateOf<GeoPoint?>(null)
        private set

    var lookupState by mutableStateOf<PlaceLookupState>(PlaceLookupState.Idle)
        private set

    //set when the map should animate to a place, e.g. after tapping a pin in the pinned list.
    //the map screen starts the animation and then clears it with onFlyToHandled()
    var flyToTarget by mutableStateOf<GeoPoint?>(null)
        private set

    //where the user is, null until they press the location button. kept in the viewmodel only,
    //never saved to the database or sent to any server
    var myLocation by mutableStateOf<GeoPoint?>(null)
        private set

    //true while waiting for the phone's location, the button shows a spinner
    var isLocating by mutableStateOf(false)
        private set

    //why the location couldn't be found, the map shows it as a message then clears it
    var locationProblem by mutableStateOf<LocationProblem?>(null)
        private set

    private var lookupJob: Job? = null
    private var lastRequestTime = 0L
    //what's typed in the search box and what the results are showing
    var searchQuery by mutableStateOf("")
        private set
    var searchState by mutableStateOf<SearchState>(SearchState.Idle)
        private set
    private var searchJob: Job? = null
    private var lastDiscovered: DiscoverCity? = null

    fun onMapTapped(lat: Double, lon: Double) {
        selectedPoint = GeoPoint(lat, lon)
        lookupState = PlaceLookupState.Loading

        //cancelling the previous lookup so a slow old answer can't overwrite a newer tap
        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            //nominatim allows max 1 request per second, so waiting out the rest of the second if needed.
            //delay() gets cancelled by the next tap, so tapping quickly only sends the last one
            val wait = MIN_REQUEST_GAP_MS - (SystemClock.elapsedRealtime() - lastRequestTime)
            if (wait > 0) delay(wait)
            lastRequestTime = SystemClock.elapsedRealtime()

            lookupState = try {
                val place = NominatimClient.reverseGeocode(lat, lon)
                if (place == null) {
                    Log.d(TAG, "Nothing at $lat, $lon")
                    PlaceLookupState.NothingHere
                } else {
                    Log.d(TAG, "Found ${place.name}, ${place.subtitle}")
                    PlaceLookupState.Found(place)
                }
            } catch (e: CancellationException) {
                //rethrowing so cancelling a lookup doesn't get shown to the user as an error
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lookup failed", e)
                PlaceLookupState.Error
            }
        }
    }

    //tapping a saved pin on the map shows its card straight away from the database,
    //no internet lookup needed
    fun onPinTapped(pinId: Long) {
        val pin = pins.value.find { it.id == pinId } ?: return
        lookupJob?.cancel()
        selectedPoint = GeoPoint(pin.latitude, pin.longitude)
        lookupState = PlaceLookupState.Found(pin.toPlace())
    }

    //called from the pinned list, selects the pin and asks the map to fly to it
    fun focusOn(pin: PinnedPlace) {
        lookupJob?.cancel()
        selectedPoint = GeoPoint(pin.latitude, pin.longitude)
        lookupState = PlaceLookupState.Found(pin.toPlace())
        flyToTarget = GeoPoint(pin.latitude, pin.longitude)
    }

    //the map screen calls this once it has started the animation, so it doesn't fly there again
    fun onFlyToHandled() {
        flyToTarget = null
    }

    //the card's pin button, saves the place or removes it if it's already pinned
    fun togglePin(place: Place) {
        viewModelScope.launch {
            val existing = pins.value.find { it.latitude == place.latitude && it.longitude == place.longitude }
            if (existing == null) pinRepository.pin(place) else pinRepository.unpin(existing)
        }
    }

    //shake or the dice button: picks a random city (never the same one twice in a row),
    //flies there and looks it up like a normal tap so its card opens
    fun discoverRandomPlace() {
        val city = DISCOVER_CITIES.filter { it != lastDiscovered }.random()
        lastDiscovered = city
        flyToTarget = GeoPoint(city.latitude, city.longitude)
        onMapTapped(city.latitude, city.longitude)
    }

    //the "my location" button. finds the phone once, puts the blue dot there and flies to it
    fun locateUser() {
        //ignoring extra presses while it's still looking
        if (isLocating) return
        isLocating = true
        viewModelScope.launch {
            val result = try {
                findMyLocation(getApplication())
            } catch (e: SecurityException) {
                //permission was taken away in settings while the app was open
                LocationResult.Failed(LocationProblem.PERMISSION_DENIED)
            }
            when (result) {
                is LocationResult.Success -> {
                    //closing the old place's card, otherwise it stays open showing a place far away from the dot
                    clearSelection()
                    val point = GeoPoint(result.location.latitude, result.location.longitude)
                    myLocation = point
                    flyToTarget = point
                }
                is LocationResult.Failed -> locationProblem = result.problem
            }
            isLocating = false
        }
    }

    //the user said no in the permission popup
    fun onLocationDenied() {
        locationProblem = LocationProblem.PERMISSION_DENIED
    }

    //the map screen calls this once the message has been shown
    fun onLocationProblemShown() {
        locationProblem = null
    }

    //used by the retry button on the card when the lookup failed
    fun retry() {
        selectedPoint?.let { onMapTapped(it.latitude, it.longitude) }
    }

    //used by the close button on the card, removes the pin too.
    //leaving lookupState as it is so the card doesn't go blank while it slides away
    fun clearSelection() {
        lookupJob?.cancel()
        selectedPoint = null
    }

    //called on every key press in the search box. waits until the user stops typing for a moment
    //(debouncing) so photon gets one request instead of one per letter
    fun onSearchQueryChange(query: String) {
        searchQuery = query
        //cancelling the search for the older text, its results would be out of date anyway
        searchJob?.cancel()
        if (query.isBlank() || query.trim().length < MIN_SEARCH_LENGTH) {
            searchState = SearchState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            searchState = SearchState.Loading
            searchState = try {
                val places = PhotonClient.search(query.trim())
                if (places.isEmpty()) SearchState.NoResults else SearchState.Results(places)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search failed", e)
                SearchState.Error
            }
        }
    }

    //a search result was tapped: closing the search, flying there and opening its card straight away.
    //photon already gave us the name and region, so no extra nominatim lookup is needed
    fun onSearchResultClick(place: Place) {
        clearSearch()
        lookupJob?.cancel()
        val point = GeoPoint(place.latitude, place.longitude)
        selectedPoint = point
        lookupState = PlaceLookupState.Found(place)
        flyToTarget = point
    }

    fun clearSearch() {
        searchJob?.cancel()
        searchQuery = ""
        searchState = SearchState.Idle
    }

    companion object {
        private const val TAG = "DigitalAtlas"
        private const val MIN_REQUEST_GAP_MS = 1_000L
        //waiting this long after the last key press before searching
        private const val SEARCH_DEBOUNCE_MS = 400L
        //a single letter would match half the world, so waiting for at least two
        private const val MIN_SEARCH_LENGTH = 2
    }
}