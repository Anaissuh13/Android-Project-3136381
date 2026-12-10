package ie.griffith.digitalatlas.ui.detail

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.model.NearbyPlace
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.data.model.WikiSummary
import ie.griffith.digitalatlas.network.AtlasImageLoader
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import androidx.compose.ui.graphics.Color


//height of the wikipedia photo banner at the top of the page
private val PHOTO_HEIGHT = 160.dp

//the three tabs from the proposal
private enum class DetailTab(@StringRes val labelRes: Int) {
    FACTS(R.string.tab_facts),
    TO_VISIT(R.string.tab_to_visit),
    MY_ADDITIONS(R.string.tab_my_additions)
}

//header width when it sits beside the tabs in landscape
private val SIDE_HEADER_WIDTH = 280.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    country: String,
    name: String,
    subtitle: String,
    latitude: Double,
    longitude: Double,
    //article name from openstreetmap, null if it didn't link one
    wikiTitle: String?,
    onBack: () -> Unit,
    //these three are implicit intents, handled by PlaceDetailActivity
    onShare: () -> Unit,
    onOpenInMaps: () -> Unit,
    onOpenWikipedia: (String) -> Unit,
    //a card in the "to visit" tab was tapped, PlaceDetailActivity opens that place's own details page
    onOpenNearby: (NearbyPlace) -> Unit,
    viewModel: PlaceDetailViewModel = viewModel()
) {
    //the place as one object, so it can be saved when the pin button is pressed
    //and cached with its facts
    val place = remember {
        Place(
            name = name,
            subtitle = subtitle,
            country = country,
            latitude = latitude,
            longitude = longitude,
            population = null,
            wikipediaTitle = wikiTitle
        )
    }
    //loading the facts and the nearby places once when the screen opens (falling back to the place name
    //if osm had no article), and watching the database so the pin button and my additions stay up to date
    LaunchedEffect(Unit) {
        viewModel.loadFacts(wikiTitle ?: name, place)
        viewModel.watchPlace(latitude, longitude)
        viewModel.loadNearby(latitude, longitude, wikiTitle ?: name)
    }
    val isPinned = viewModel.pin != null
    //the wikipedia summary once it has loaded, the header uses its photo
    val summary = (viewModel.factsState as? FactsState.Loaded)?.summary

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(text = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        //automirrored so the arrow flips for right-to-left languages
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    //pin button, filled teal when the place is saved, outlined when it isn't
                    IconButton(onClick = { viewModel.togglePin(place) }) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(
                                if (isPinned) R.string.unpin_place_cd else R.string.pin_place_cd
                            ),
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current
                        )
                    }

                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.share_place)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        //Milestone 1 feedback correction (layout refinement):
        //BoxWithConstraints tells us how much space there is. when the screen is wider than it is tall
        //(landscape) the header goes on the left and the tabs get the full height on the right,
        //before this the header and tabs took up most of the screen and left a thin strip for the content
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (maxWidth > maxHeight) {
                Row(modifier = Modifier.fillMaxSize()) {
                    PlaceHeader(
                        subtitle = subtitle,
                        latitude = latitude,
                        longitude = longitude,
                        summary = summary,
                        onOpenInMaps = onOpenInMaps,
                        //scrollable in case the subtitle is long and the phone is short
                        modifier = Modifier
                            .width(SIDE_HEADER_WIDTH)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                    VerticalDivider()
                    PlaceTabs(
                        viewModel = viewModel,
                        onOpenWikipedia = onOpenWikipedia,
                        onOpenNearby = onOpenNearby,
                        showPhotoInFacts = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PlaceHeader(
                        subtitle = subtitle,
                        latitude = latitude,
                        longitude = longitude,
                        summary = null,
                        onOpenInMaps = onOpenInMaps
                    )
                    PlaceTabs(
                        viewModel = viewModel,
                        onOpenWikipedia = onOpenWikipedia,
                        onOpenNearby = onOpenNearby,
                        showPhotoInFacts = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

//the top of the page: the wikipedia photo as a banner with the region written over it, then "open in maps".
//when there's no photo (still loading, or the place has no article) the region is just plain text
@Composable
private fun PlaceHeader(
    subtitle: String,
    latitude: Double,
    longitude: Double,
    //the wikipedia summary once it has loaded, its photo is used for the banner
    summary: WikiSummary?,
    onOpenInMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        //AnimatedContent fades from the plain text to the photo banner once the photo is ready,
        //instead of the header suddenly jumping in size
        AnimatedContent(targetState = summary?.thumbnailUrl, label = "header photo") { photoUrl ->
            if (photoUrl != null) {
                PhotoBanner(
                    photoUrl = photoUrl,
                    title = summary?.title.orEmpty(),
                    subtitle = subtitle,
                    latitude = latitude,
                    longitude = longitude
                )
            } else {
                Column {
                    if (subtitle.isNotBlank()) {
                        Text(text = subtitle, style = MaterialTheme.typography.titleMedium)
                    }
                    CoordinatesRow(latitude, longitude, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        //tonal button so it stands out without being as loud as a full button
        FilledTonalButton(onClick = onOpenInMaps) {
            Icon(
                imageVector = Icons.Outlined.Directions,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.open_in_maps))
        }
    }
}

//wikipedia photo with the region and coordinates written over the bottom of it
@Composable
private fun PhotoBanner(photoUrl: String, title: String, subtitle: String, latitude: Double, longitude: Double) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PHOTO_HEIGHT)
            .clip(RoundedCornerShape(16.dp))
            //grey box shows while the photo is still loading
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        //coil loads the photo off the main thread and caches it
        AsyncImage(
            model = photoUrl,
            contentDescription = stringResource(R.string.place_photo, title),
            imageLoader = AtlasImageLoader.get(context),
            //crop fills the box without stretching the photo
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        //dark fade over the bottom of the photo, so the white text is readable whatever the photo looks like
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.4f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.75f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            CoordinatesRow(latitude, longitude, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

//the pin icon and the coordinates, used on the photo and on the plain header
@Composable
private fun CoordinatesRow(latitude: Double, longitude: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.Place,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = formatCoordinates(latitude, longitude), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

//the tab row and the swipeable pages under it
@Composable
private fun PlaceTabs(
    viewModel: PlaceDetailViewModel,
    onOpenWikipedia: (String) -> Unit,
    onOpenNearby: (NearbyPlace) -> Unit,
    //true in portrait, where the photo sits in the facts tab instead of the header
    showPhotoInFacts: Boolean,
    modifier: Modifier = Modifier
) {
    val tabs = DetailTab.entries
    //pager state is shared by the tab row and the pager so swiping and tapping stay in sync
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    //scope for animating the pager when a tab is tapped, animateScrollToPage is a suspend function
    val scope = rememberCoroutineScope()

    Column(modifier = modifier) {
        PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(text = stringResource(tab.labelRes)) }
                )
            }
        }

        //pager only composes the page on screen (and its neighbours), so hidden tabs don't waste work
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            when (tabs[page]) {
                DetailTab.FACTS -> FactsTab(
                    state = viewModel.factsState,
                    showPhoto = showPhotoInFacts,
                    onRetry = viewModel::retry,
                    //sliding over to the my additions tab, the same way tapping that tab does
                    onAddOwnFact = {
                        scope.launch { pagerState.animateScrollToPage(DetailTab.MY_ADDITIONS.ordinal) }
                    },
                    onOpenWikipedia = onOpenWikipedia
                )
                DetailTab.TO_VISIT -> ToVisitTab(
                    state = viewModel.toVisitState,
                    onPlaceClick = onOpenNearby,
                    onRetry = viewModel::retryNearby
                )
                DetailTab.MY_ADDITIONS -> AdditionsTab(
                    additions = viewModel.additions,
                    onAdd = viewModel::addAddition,
                    onUpdate = viewModel::updateAddition,
                    onDelete = viewModel::deleteAddition
                )
            }
        }
    }
}

//turning 53.27, -9.05 into "53.2700° N, 9.0500° W", easier to read than negative numbers
private fun formatCoordinates(lat: Double, lon: Double): String {
    val latDirection = if (lat >= 0) "N" else "S"
    val lonDirection = if (lon >= 0) "E" else "W"
    return String.format(
        Locale.getDefault(),
        "%.4f° %s, %.4f° %s",
        abs(lat), latDirection, abs(lon), lonDirection
    )
}