package ie.griffith.digitalatlas.ui.pinned

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ie.griffith.digitalatlas.data.PinRepository
import ie.griffith.digitalatlas.data.local.PinStatus
import ie.griffith.digitalatlas.data.local.PinnedPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

//the orders the pinned list can be sorted in, picked from the sort menu
enum class PinSort {
    NEWEST,
    OLDEST,
    NAME
}

//holds the pinned list and handles filtering, sorting, editing and removing pins
class PinnedViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PinRepository(application)

    //Milestone 3: which status chip is picked (null = all) and the sort order.
    //kept in the viewmodel so they survive rotating the phone
    private val _filter = MutableStateFlow<PinStatus?>(null)
    val filter: StateFlow<PinStatus?> = _filter.asStateFlow()
    private val _sort = MutableStateFlow(PinSort.NEWEST)
    val sort: StateFlow<PinSort> = _sort.asStateFlow()

    //every pin, null until the database has answered, so the screen shows a spinner instead of
    //flashing "no pinned places yet" for a split second. also used for the counts on the chips
    val pins: StateFlow<List<PinnedPlace>?> = repository.allPins
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    //the pins actually shown: combine re-runs this whenever the pins, the filter or the sort changes,
    //so the list updates by itself (e.g. editing a pin's status moves it out of the filtered list)
    val shownPins: StateFlow<List<PinnedPlace>> = combine(repository.allPins, _filter, _sort) { all, status, sort ->
        val filtered = if (status == null) all else all.filter { it.status == status }
        when (sort) {
            PinSort.NEWEST -> filtered.sortedByDescending { it.pinnedAt }
            PinSort.OLDEST -> filtered.sortedBy { it.pinnedAt }
            //ignoring case so "athlone" doesn't end up after "Zurich"
            PinSort.NAME -> filtered.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    //the last pin removed, kept so the snackbar's undo can put it back
    private var lastRemoved: PinnedPlace? = null

    fun setFilter(status: PinStatus?) {
        _filter.value = status
    }

    fun setSort(sort: PinSort) {
        _sort.value = sort
    }

    //the update part of CRUD
    fun updatePin(pin: PinnedPlace, status: PinStatus, note: String) {
        viewModelScope.launch { repository.update(pin, status, note) }
    }

    //the delete part of CRUD. Milestone 3: no confirm dialog any more, the pin is removed
    //straight away and the screen offers undo instead, which is quicker for the user
    fun removePin(pin: PinnedPlace) {
        lastRemoved = pin
        viewModelScope.launch { repository.unpin(pin) }
    }

    //putting the removed pin back exactly as it was (same id, note and pinned date)
    fun undoRemove() {
        val pin = lastRemoved ?: return
        lastRemoved = null
        viewModelScope.launch { repository.restore(pin) }
    }
}