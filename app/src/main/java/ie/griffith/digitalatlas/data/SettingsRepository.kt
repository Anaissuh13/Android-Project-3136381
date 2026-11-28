package ie.griffith.digitalatlas.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ie.griffith.digitalatlas.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

//one settings file for the whole app, the delegate makes sure only one datastore instance ever exists
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

//reads and writes the user's settings, every activity goes through this so they all agree
class SettingsRepository(private val context: Context) {

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val shakeEnabledKey = booleanPreferencesKey("shake_enabled")
    private val tiltEnabledKey = booleanPreferencesKey("tilt_enabled")

    //all the saved settings, falling back to defaults if the file can't be read instead of crashing the app
    private val preferences: Flow<Preferences> = context.dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    //flow so screens update straight away whenever the setting changes
    val themeMode: Flow<ThemeMode> = preferences.map { prefs ->
        //saved as the enum's name e.g. "DARK", runCatching in case it's ever something unexpected
        prefs[themeModeKey]
            ?.let { saved -> runCatching { ThemeMode.valueOf(saved) }.getOrNull() }
            ?: ThemeMode.SYSTEM
    }

    //shake is on by default since it only reacts to a hard shake
    val shakeEnabled: Flow<Boolean> = preferences.map { prefs -> prefs[shakeEnabledKey] ?: true }

    //tilt is off by default, a map that moves on its own would surprise someone who hasn't asked for it
    val tiltEnabled: Flow<Boolean> = preferences.map { prefs -> prefs[tiltEnabledKey] ?: false }

    //suspend because writing to storage happens off the main thread
    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs -> prefs[themeModeKey] = mode.name }
    }

    suspend fun setShakeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[shakeEnabledKey] = enabled }
    }

    suspend fun setTiltEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[tiltEnabledKey] = enabled }
    }
}