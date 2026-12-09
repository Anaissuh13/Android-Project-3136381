package ie.griffith.digitalatlas.ui.detail

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ie.griffith.digitalatlas.data.AdditionRepository
import ie.griffith.digitalatlas.data.CacheRepository
import ie.griffith.digitalatlas.data.PinRepository
import ie.griffith.digitalatlas.data.local.AdditionType
import ie.griffith.digitalatlas.data.local.PinnedPlace
import ie.griffith.digitalatlas.data.local.UserAddition
import ie.griffith.digitalatlas.data.local.toSummary
import ie.griffith.digitalatlas.data.model.Place
import ie.griffith.digitalatlas.data.model.WikiSummary
import ie.griffith.digitalatlas.network.WikipediaClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch


//what the facts tab can be showing
sealed interface FactsState {
    data object Loading : FactsState
    data class Loaded(val summary: WikiSummary) : FactsState
    data object NotFound : FactsState
    data object Error : FactsState
}

//loads the wikipedia facts, keeps track of whether this place is pinned and holds the user's own
//additions, survives rotation. AndroidViewModel because the database needs the app's context
class PlaceDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val pinRepository = PinRepository(application)
    private val additionRepository = AdditionRepository(application)
    //the saved copies of recently opened places (database version 2)
    private val cacheRepository = CacheRepository(application)

    var factsState by mutableStateOf<FactsState>(FactsState.Loading)
        private set

    //the saved pin for this place, null while it isn't pinned
    var pin by mutableStateOf<PinnedPlace?>(null)
        private set

    //the user's facts and tips for this place, null until the database has answered
    //so the tab shows a spinner instead of flashing "nothing added yet"
    var additions by mutableStateOf<List<UserAddition>?>(null)
        private set

    //notable spots near this place for the "to visit" tab
    var toVisitState by mutableStateOf<ToVisitState>(ToVisitState.Loading)
        private set

    private var loadedTitle: String? = null
    private var loadedPlace: Place? = null
    private var pinWatchJob: Job? = null
    private var additionsWatchJob: Job? = null
    private var latitude = 0.0
    private var longitude = 0.0
    private var nearbyRequested = false
    private var excludedTitle: String? = null

    //called when the screen opens, skips it if this article is already loaded, e.g. after rotating the phone,
    // so it doesn't download it again. the place is kept so it can be saved in the place cache along with
    // its facts
    fun loadFacts(title: String, place: Place) {
        if (title == loadedTitle) return
        loadedTitle = title
        loadedPlace = place
        fetch(title)
    }

    fun retry() {
        loadedTitle?.let { fetch(it) }
    }

    //listening to the database for this place, so the pin button and the additions list stay right
    //even if something changes elsewhere. only started once, rotating doesn't start them again
    fun watchPlace(latitude: Double, longitude: Double) {
        this.latitude = latitude
        this.longitude = longitude
        if (pinWatchJob == null) {
            pinWatchJob = viewModelScope.launch {
                pinRepository.pinFor(latitude, longitude).collect { pin = it }
            }
        }
        if (additionsWatchJob == null) {
            additionsWatchJob = viewModelScope.launch {
                additionRepository.additionsFor(latitude, longitude).collect { additions = it }
            }
        }
    }

    //the "to visit" tab. only downloads once, so rotating the phone doesn't load it again.
    //the place's own article is left out since it's already on the facts tab
    fun loadNearby(latitude: Double, longitude: Double, ownTitle: String) {
        if (nearbyRequested) return
        nearbyRequested = true
        this.latitude = latitude
        this.longitude = longitude
        excludedTitle = ownTitle
        fetchNearby()
    }

    fun retryNearby() {
        fetchNearby()
    }

    private fun fetchNearby() {
        toVisitState = ToVisitState.Loading
        viewModelScope.launch {
            toVisitState = try {
                val places = WikipediaClient.nearby(latitude, longitude)
                    .filterNot { it.title.equals(excludedTitle, ignoreCase = true) }
                if (places.isEmpty()) ToVisitState.Empty else ToVisitState.Loaded(places)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DigitalAtlas", "Nearby lookup failed", e)
                ToVisitState.Error
            }
        }
    }

    //the pin button in the top bar, saves the place or removes it if it's already saved
    fun togglePin(place: Place) {
        viewModelScope.launch {
            val current = pin
            if (current == null) pinRepository.pin(place) else pinRepository.unpin(current)
        }
    }

    //the create part of CRUD for the user_additions table
    fun addAddition(type: AdditionType, title: String, text: String) {
        viewModelScope.launch { additionRepository.add(latitude, longitude, type, title, text) }
    }

    //the update part
    fun updateAddition(addition: UserAddition, type: AdditionType, title: String, text: String) {
        viewModelScope.launch { additionRepository.update(addition, type, title, text) }
    }

    //the delete part, only called after the user confirms in the dialog
    fun deleteAddition(addition: UserAddition) {
        viewModelScope.launch { additionRepository.delete(addition) }
    }

    //shows the saved copy straight away if this place was opened before (so it works offline),
    //then asks wikipedia for a fresh copy and saves that for next time
    private fun fetch(title: String) {
        val place = loadedPlace ?: return
        viewModelScope.launch {
            val cached = cacheRepository.find(title)
            factsState = when {
                cached == null -> FactsState.Loading
                else -> cached.toSummary()?.let { FactsState.Loaded(it) } ?: FactsState.NotFound
            }
            try {
                val summary = WikipediaClient.getSummary(title)
                factsState = if (summary == null) FactsState.NotFound else FactsState.Loaded(summary)
                cacheRepository.save(title, place, summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DigitalAtlas", "Wikipedia lookup failed for $title", e)
                //offline: keeping the saved copy on screen if there is one, otherwise showing the error
                if (cached == null) factsState = FactsState.Error
            }
        }
    }
}