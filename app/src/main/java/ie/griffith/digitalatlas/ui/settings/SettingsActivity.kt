package ie.griffith.digitalatlas.ui.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ie.griffith.digitalatlas.data.CacheRepository
import ie.griffith.digitalatlas.data.SettingsRepository
import ie.griffith.digitalatlas.sensors.hasAccelerometer
import ie.griffith.digitalatlas.ui.theme.DigitalAtlasTheme
import ie.griffith.digitalatlas.ui.theme.ThemeMode
import kotlinx.coroutines.launch

//third activity, opened from the settings icon in the main screen's top bar
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val repository = remember { SettingsRepository(applicationContext) }
            //reading the saved choices so the screen shows what's actually saved
            val themeMode by repository.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val shakeEnabled by repository.shakeEnabled.collectAsStateWithLifecycle(initialValue = true)
            val tiltEnabled by repository.tiltEnabled.collectAsStateWithLifecycle(initialValue = false)
            //checked once, a phone doesn't gain or lose sensors while the app is open
            val sensorsAvailable = remember { hasAccelerometer(applicationContext) }
            //the place cache, so settings can show how big it is and clear it
            val cacheRepository = remember { CacheRepository(applicationContext) }
            val cachedCount by cacheRepository.cachedCount.collectAsStateWithLifecycle(initialValue = 0)
            //scope for saving, since writing to datastore is a suspend function
            val scope = rememberCoroutineScope()

            DigitalAtlasTheme(themeMode = themeMode) {
                SettingsScreen(
                    themeMode = themeMode,
                    //saving straight away, every open screen is listening and updates itself
                    onThemeModeChange = { mode -> scope.launch { repository.setThemeMode(mode) } },
                    shakeEnabled = shakeEnabled,
                    onShakeEnabledChange = { on -> scope.launch { repository.setShakeEnabled(on) } },
                    tiltEnabled = tiltEnabled,
                    onTiltEnabledChange = { on -> scope.launch { repository.setTiltEnabled(on) } },
                    sensorsAvailable = sensorsAvailable,
                    cachedCount = cachedCount,
                    onClearCache = { scope.launch { cacheRepository.clear() } },
                    onBack = { finish() }
                )
            }
        }
    }
}