package ie.griffith.digitalatlas.ui.detail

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Attractions
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.model.NearbyPlace
import ie.griffith.digitalatlas.ui.components.EmptyState

//what the "to visit" tab can be showing
sealed interface ToVisitState {
    data object Loading : ToVisitState
    data class Loaded(val places: List<NearbyPlace>) : ToVisitState
    data object Empty : ToVisitState
    data object Error : ToVisitState
}

//the "to visit" tab: notable spots within 10 km that have a wikipedia article, closest first.
//tapping one opens its own details page
@Composable
fun ToVisitTab(
    state: ToVisitState,
    onPlaceClick: (NearbyPlace) -> Unit,
    onRetry: () -> Unit
) {
    when (state) {
        ToVisitState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        ToVisitState.Empty -> EmptyState(
            icon = Icons.Outlined.Attractions,
            title = stringResource(R.string.to_visit_empty_title),
            message = stringResource(R.string.to_visit_empty_message)
        )
        ToVisitState.Error -> EmptyState(
            icon = Icons.Outlined.CloudOff,
            title = stringResource(R.string.to_visit_error_title),
            message = stringResource(R.string.lookup_error_message),
            actionLabel = stringResource(R.string.retry),
            onAction = onRetry
        )
        is ToVisitState.Loaded -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.places, key = { it.title }) { place ->
                NearbyPlaceItem(place = place, onClick = { onPlaceClick(place) })
            }
        }
    }
}

//one nearby spot: its name, what it is, and how far away it is
@Composable
private fun NearbyPlaceItem(place: NearbyPlace, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                place.description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatDistance(place.distanceMetres),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            //arrow hints that the card opens another page, the card itself is what gets tapped
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

//"350 m away" under a kilometre, "2.4 km away" above it
@Composable
private fun formatDistance(metres: Float): String =
    if (metres < 1000) {
        stringResource(R.string.distance_metres, metres.toInt())
    } else {
        //%.1f in the string rounds to one decimal, using a comma instead of a dot if the phone's language does
        stringResource(R.string.distance_km, metres / 1000)
    }