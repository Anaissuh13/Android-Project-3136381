package ie.griffith.digitalatlas.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.ui.theme.ThemeMode
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    shakeEnabled: Boolean,
    onShakeEnabledChange: (Boolean) -> Unit,
    tiltEnabled: Boolean,
    onTiltEnabledChange: (Boolean) -> Unit,
    //false on phones without an accelerometer, both sensor switches are greyed out then
    sensorsAvailable: Boolean,
    //how many places are saved in the place cache, and clearing it
    cachedCount: Int,
    onClearCache: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        //scrollable so nothing gets cut off on small phones or in landscape
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader(text = stringResource(R.string.appearance))
            Text(
                text = stringResource(R.string.theme),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            ThemeSelector(
                selected = themeMode,
                onSelect = onThemeModeChange,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            SectionHeader(text = stringResource(R.string.sensors_section))
            SwitchRow(
                title = stringResource(R.string.shake_to_discover),
                description = stringResource(R.string.shake_to_discover_desc),
                checked = shakeEnabled,
                enabled = sensorsAvailable,
                onCheckedChange = onShakeEnabledChange
            )
            SwitchRow(
                title = stringResource(R.string.tilt_to_pan),
                description = stringResource(R.string.tilt_to_pan_desc),
                checked = tiltEnabled,
                enabled = sensorsAvailable,
                onCheckedChange = onTiltEnabledChange
            )

            // storage, so the user can delete the place cache (their pins and additions are kept)
            SectionHeader(text = stringResource(R.string.storage_section))
            ClearCacheRow(cachedCount = cachedCount, onClearCache = onClearCache)

            SectionHeader(text = stringResource(R.string.about_section))
            AboutRow(
                title = stringResource(R.string.source_osm_title),
                description = stringResource(R.string.source_osm_desc)
            )
            AboutRow(
                title = stringResource(R.string.source_nominatim_title),
                description = stringResource(R.string.source_nominatim_desc)
            )
            AboutRow(
                title = stringResource(R.string.source_wikipedia_title),
                description = stringResource(R.string.source_wikipedia_desc)
            )
        }
    }
}

//light/dark/system as one segmented row, so only one can ever be picked
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.SYSTEM to R.string.theme_system
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, labelRes) ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                //itemShape rounds the outer corners of the first and last buttons only
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) {
                Text(text = stringResource(labelRes))
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)
    )
}

//a setting with an on/off switch. toggleable makes the whole row tappable, not just the small switch,
//and tells screen readers it's a switch and whether it's on
@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(text = title) },
        supportingContent = {
            Column {
                Text(text = description)
                if (!enabled) {
                    Text(
                        text = stringResource(R.string.no_accelerometer),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        trailingContent = {
            //onCheckedChange is null because the row above already handles the tap
            Switch(checked = checked && enabled, onCheckedChange = null, enabled = enabled)
        },
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
    )
}

@Composable
private fun AboutRow(title: String, description: String) {
    ListItem(
        headlineContent = { Text(text = title) },
        supportingContent = { Text(text = description) }
    )
}


//shows how many places are cached and a clear button, which asks first
@Composable
private fun ClearCacheRow(cachedCount: Int, onClearCache: () -> Unit) {
    //rememberSaveable so the dialog stays open after rotating
    var showDialog by rememberSaveable { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(text = stringResource(R.string.clear_cache_title)) },
        supportingContent = {
            //plurals picks "1 place" or "5 places" (and the right form in other languages)
            Text(text = pluralStringResource(R.plurals.cached_places_count, cachedCount, cachedCount))
        },
        trailingContent = {
            //greyed out when there's nothing to clear
            TextButton(onClick = { showDialog = true }, enabled = cachedCount > 0) {
                Text(text = stringResource(R.string.clear))
            }
        }
    )
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = stringResource(R.string.clear_cache_dialog_title)) },
            text = { Text(text = stringResource(R.string.clear_cache_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onClearCache()
                    showDialog = false
                }) {
                    Text(text = stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        )
    }
}