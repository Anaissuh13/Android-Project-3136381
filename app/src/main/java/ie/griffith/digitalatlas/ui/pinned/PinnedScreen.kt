package ie.griffith.digitalatlas.ui.pinned

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.local.PinStatus
import ie.griffith.digitalatlas.data.local.PinnedPlace
import ie.griffith.digitalatlas.ui.components.EmptyState
import kotlinx.coroutines.launch

//the pinned places tab: the read, update and delete parts of CRUD for the pinned_places table.
//Milestone 3: status filter chips, a sort menu, swipe to remove and undo
@Composable
fun PinnedScreen(
    //MainScreen switches to the map tab and flies to the pin
    onPinClick: (PinnedPlace) -> Unit,
    //extra space above the list, used in landscape when the side rail is hidden
    topInset: Dp = 0.dp,
    viewModel: PinnedViewModel = viewModel()
) {
    val pins by viewModel.pins.collectAsStateWithLifecycle()
    val shownPins by viewModel.shownPins.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    //which pin's edit dialog is open, null means it's closed
    var editingPin by remember { mutableStateOf<PinnedPlace?>(null) }

    //the snackbar at the bottom that offers undo after a pin is removed
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.pin_removed)
    val undoLabel = stringResource(R.string.undo)

    //used by both the swipe and the delete button
    fun remove(pin: PinnedPlace) {
        viewModel.removePin(pin)
        scope.launch {
            //dismissing an older snackbar first so removing several pins quickly doesn't queue them up
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = removedMessage.format(pin.name),
                actionLabel = undoLabel,
                //long (10 seconds) so there's time to notice and press undo, short was too quick
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        //copying into a local val so kotlin can smart cast it after the null check
        val list = pins
        when {
            list == null -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            list.isEmpty() -> EmptyState(
                icon = Icons.Outlined.PushPin,
                title = stringResource(R.string.pinned_empty_title),
                message = stringResource(R.string.pinned_empty_message)
            )
            else -> Column(modifier = Modifier.padding(top = topInset)) {
                PinnedToolbar(
                    allPins = list,
                    filter = filter,
                    onFilterChange = viewModel::setFilter,
                    sort = sort,
                    onSortChange = viewModel::setSort
                )
                if (shownPins.isEmpty()) {
                    //there are pins, just none with the picked status
                    EmptyState(
                        icon = Icons.Outlined.FilterList,
                        title = stringResource(R.string.no_filtered_pins_title),
                        message = stringResource(R.string.no_filtered_pins_message),
                        actionLabel = stringResource(R.string.show_all),
                        onAction = { viewModel.setFilter(null) }
                    )
                } else {
                    //LazyColumn only builds the rows that are on screen, so a long list stays smooth
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        //extra space at the bottom so the snackbar doesn't cover the last card
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        //key lets compose follow each row by its id, so removing, filtering or sorting animates
                        //the rows into place instead of redrawing them all
                        items(shownPins, key = { it.id }) { pin ->
                            PinnedPlaceItem(
                                pin = pin,
                                onClick = { onPinClick(pin) },
                                onEdit = { editingPin = pin },
                                onRemove = { remove(pin) },
                                //no fade out: a removed card is dropped straight away, so if undo brings
                                //the pin back it gets a fresh card instead of the old swiped-away one
                                modifier = Modifier.animateItem(fadeOutSpec = null)
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    editingPin?.let { pin ->
        EditPinDialog(
            pin = pin,
            onDismiss = { editingPin = null },
            onSave = { status, note ->
                viewModel.updatePin(pin, status, note)
                editingPin = null
            }
        )
    }
}

//the row above the list: a chip per status with how many pins have it, and the sort button
@Composable
private fun PinnedToolbar(
    allPins: List<PinnedPlace>,
    filter: PinStatus?,
    onFilterChange: (PinStatus?) -> Unit,
    sort: PinSort,
    onSortChange: (PinSort) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        //the chips scroll sideways if they don't fit, e.g. on a small phone or with large text
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == null,
                onClick = { onFilterChange(null) },
                label = { Text(text = stringResource(R.string.filter_all, allPins.size)) }
            )
            PinStatus.entries.forEach { status ->
                val count = allPins.count { it.status == status }
                FilterChip(
                    selected = filter == status,
                    //tapping the picked chip again goes back to showing all
                    onClick = { onFilterChange(if (filter == status) null else status) },
                    label = {
                        Text(text = stringResource(R.string.filter_count, stringResource(status.labelRes()), count))
                    }
                )
            }
        }
        SortMenu(sort = sort, onSortChange = onSortChange)
    }
}

//sort button that opens a small menu, with a tick next to the current order
@Composable
private fun SortMenu(sort: PinSort, onSortChange: (PinSort) -> Unit) {
    //rememberSaveable so the menu stays open after rotating
    var expanded by rememberSaveable { mutableStateOf(false) }
    //Box so the menu opens just under the button
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(R.string.sort_cd)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PinSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(option.labelRes())) },
                    onClick = {
                        onSortChange(option)
                        expanded = false
                    },
                    leadingIcon = {
                        if (option == sort) Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                    },
                    //the tick is only visual, this tells a screen reader which order is picked
                    modifier = Modifier.semantics { selected = option == sort }
                )
            }
        }
    }
}

//the text shown for each sort order in the menu
@StringRes
private fun PinSort.labelRes(): Int = when (this) {
    PinSort.NEWEST -> R.string.sort_newest
    PinSort.OLDEST -> R.string.sort_oldest
    PinSort.NAME -> R.string.sort_name
}