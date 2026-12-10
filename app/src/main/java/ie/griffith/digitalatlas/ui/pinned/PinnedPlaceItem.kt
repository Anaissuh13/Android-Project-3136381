package ie.griffith.digitalatlas.ui.pinned

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.local.PinStatus
import ie.griffith.digitalatlas.data.local.PinnedPlace
import ie.griffith.digitalatlas.ui.components.TagLabel
import java.text.DateFormat
import java.util.Date


//the text shown for each status, used by the list, the filter chips and the edit dialog
@StringRes
fun PinStatus.labelRes(): Int = when (this) {
    PinStatus.WANT_TO_VISIT -> R.string.status_want_to_visit
    PinStatus.VISITING -> R.string.status_visiting
}

//one pinned place in the list. tapping the card flies to it on the map,
//the two icons on the right edit or remove it.
//Milestone 3: the card can also be swiped to the left to remove it
@Composable
fun PinnedPlaceItem(
    pin: PinnedPlace,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    //plain remember on purpose, not rememberSwipeToDismissBoxState(): that one uses rememberSaveable, so the
    //LazyColumn saves the "swiped away" position under the pin's id, and when undo brings the same pin back
    //it restores that position and the swipe box removes the pin again straight away
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    //always the newest onRemove, without making a new lambda each time the list redraws
    val currentOnRemove by rememberUpdatedState(onRemove)
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember { { currentOnRemove() } }
    SwipeToDismissBox(
        state = swipeState,
        //only right to left, so a sideways scroll of the chips above can't remove a pin by accident
        enableDismissFromStartToEnd = false,
        //called once the card has been swiped far enough and let go. the swipe box calls this again
        //every time the lambda changes while the card is swiped away, so it has to stay the same object,
        //otherwise a redraw (e.g. after undo) removes the pin a second time
        onDismiss = onDismiss,
        backgroundContent = { RemoveBackground() },
        modifier = modifier
    ) {
        PinCard(pin = pin, onClick = onClick, onEdit = onEdit, onRemove = onRemove)
    }
}

//the red area that shows behind the card while it's being swiped, with a bin icon on the right
@Composable
private fun RemoveBackground() {
    Surface(
        //same corners as the card so the red doesn't stick out around it
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.padding(end = 24.dp)) {
            //decorative, the delete button on the card is what screen readers use
            Icon(imageVector = Icons.Outlined.Delete, contentDescription = null)
        }
    }
}

@Composable
private fun PinCard(pin: PinnedPlace, onClick: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            //weight(1f) lets the text take the space left over after the two buttons
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pin.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (pin.subtitle.isNotBlank()) {
                    Text(
                        text = pin.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                StatusLabel(status = pin.status)
                if (pin.note.isNotBlank()) {
                    Text(
                        text = pin.note,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                //DateFormat writes the date the way the user's region expects, e.g. 14 Nov 2026
                Text(
                    text = stringResource(
                        R.string.pinned_on,
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(pin.pinnedAt))
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            //descriptions include the place name so a screen reader says "edit Galway", not just "edit".
            //the delete button stays even with swiping, since not everyone can do the swipe gesture
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.edit_pin_cd, pin.name)
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.remove_pin_cd, pin.name)
                )
            }
        }
    }
}

//status label: "visiting" is filled teal since it's the active state, "want to visit" is outlined.
//it only shows the status, changing it happens in the edit dialog
@Composable
private fun StatusLabel(status: PinStatus) {
    val visiting = status == PinStatus.VISITING
    TagLabel(
        text = stringResource(status.labelRes()),
        color = if (visiting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        onColor = MaterialTheme.colorScheme.onPrimary,
        filled = visiting
    )
}