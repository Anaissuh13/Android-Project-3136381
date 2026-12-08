package ie.griffith.digitalatlas.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R

//colours for every button that floats over the map, so they all match.
//light mode: pale teal with dark teal icons. dark mode: light teal with dark icons,
//because the darker teal ones blended into the dark sea
@Composable
fun mapButtonColor(): Color {
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (darkMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
}

@Composable
fun mapButtonIconColor(): Color {
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (darkMap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
}

//all the map buttons in one tidy column on the right, starting next to the search box.
//location and dice on top, then zoom in and out joined into one pill so they read as a pair.
//every button is 40dp with the same rounded shape and colour, 8dp apart, so it looks like one set
@Composable
fun MapControls(
    isLocating: Boolean,
    onMyLocation: () -> Unit,
    onDiscover: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val buttonColor = mapButtonColor()
    val iconColor = mapButtonIconColor()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        //"my location", shows a small spinner while it's waiting for the phone's location
        SmallFloatingActionButton(onClick = onMyLocation, containerColor = buttonColor, contentColor = iconColor) {
            if (isLocating) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = iconColor)
            } else {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = stringResource(R.string.my_location_cd)
                )
            }
        }
        //dice does the same as shaking, for the emulator and for anyone who can't shake their phone
        SmallFloatingActionButton(onClick = onDiscover, containerColor = buttonColor, contentColor = iconColor) {
            Icon(
                imageVector = Icons.Filled.Casino,
                contentDescription = stringResource(R.string.discover_cd)
            )
        }
        //zoom pill: same colour, shape and shadow as the small buttons above so the column matches
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = buttonColor,
            contentColor = iconColor,
            shadowElevation = 6.dp,
            modifier = Modifier.width(40.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onZoomIn, modifier = Modifier.size(40.dp)) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = stringResource(R.string.zoom_in_cd))
                }
                HorizontalDivider(modifier = Modifier.width(24.dp), color = iconColor.copy(alpha = 0.25f))
                IconButton(onClick = onZoomOut, modifier = Modifier.size(40.dp)) {
                    Icon(imageVector = Icons.Filled.Remove, contentDescription = stringResource(R.string.zoom_out_cd))
                }
            }
        }
    }
}