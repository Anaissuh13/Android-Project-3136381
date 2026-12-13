package ie.griffith.digitalatlas.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.model.Place

//what the search results can be showing, same idea as PlaceLookupState for the card
sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val places: List<Place>) : SearchState
    data object NoResults : SearchState
    data object Error : SearchState
}

//rounded search box floating over the top of the map, with the results dropping down underneath it.
//when the box is tapped but empty it shows the recently viewed places instead (from the place cache)
@Composable
fun MapSearchBar(
    query: String,
    state: SearchState,
    //the last few places opened, these work offline since they're saved in the database
    recentPlaces: List<Place>,
    onQueryChange: (String) -> Unit,
    onResultClick: (Place) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    //used to close the keyboard once a result is picked
    val focusManager = LocalFocusManager.current
    //whether the search box is selected, the recent places only show while it is
    var focused by remember { mutableStateOf(false) }
    val showRecent = focused && query.isEmpty() && recentPlaces.isNotEmpty()
    //back closes the recently viewed list first instead of leaving the app
    BackHandler(enabled = showRecent) { focusManager.clearFocus() }

    Column(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            //shadow so it stands out from the map behind it
            shadowElevation = 4.dp
        ) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(text = stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    //clear button only shows once something has been typed
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            onClear()
                            focusManager.clearFocus()
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.clear_search_cd)
                            )
                        }
                    }
                },
                singleLine = true,
                //the keyboard's enter key shows a search icon and just closes the keyboard,
                //since results already appear while typing
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                //see-through so the rounded surface behind it shows, and no underline
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }

        //nothing underneath the box until there's something to show
        if (state != SearchState.Idle || showRecent) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                when {
                    showRecent -> PlaceList(
                        header = stringResource(R.string.recently_viewed),
                        places = recentPlaces,
                        icon = Icons.Outlined.History,
                        onClick = { place ->
                            focusManager.clearFocus()
                            onResultClick(place)
                        }
                    )
                    state == SearchState.Loading -> LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                    state == SearchState.NoResults -> SearchMessage(text = stringResource(R.string.search_no_results, query.trim()))
                    state == SearchState.Error -> SearchMessage(text = stringResource(R.string.search_error))
                    state is SearchState.Results -> PlaceList(
                        header = null,
                        places = state.places,
                        icon = Icons.Outlined.Place,
                        onClick = { place ->
                            focusManager.clearFocus()
                            onResultClick(place)
                        }
                    )
                }
            }
        }
    }
}

//the list under the search box, used for both the search results and the recently viewed places
@Composable
private fun PlaceList(header: String?, places: List<Place>, icon: ImageVector, onClick: (Place) -> Unit) {
    //heightIn caps the list so it never covers the whole map, it scrolls instead
    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
        if (header != null) {
            item {
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                )
            }
        }
        items(places) { place ->
            ListItem(
                headlineContent = {
                    Text(text = place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                supportingContent = {
                    Text(text = place.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                leadingContent = { Icon(imageVector = icon, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { onClick(place) }
            )
        }
    }
}

@Composable
private fun SearchMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp)
    )
}