package ie.griffith.digitalatlas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ie.griffith.digitalatlas.ui.main.MainScreen
import org.osmdroid.config.Configuration
import java.io.File
import ie.griffith.digitalatlas.ui.detail.PlaceDetailActivity
import android.content.Intent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import ie.griffith.digitalatlas.ui.settings.SettingsActivity
import ie.griffith.digitalatlas.ui.theme.DigitalAtlasAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        //shows the splash screen (app icon on teal) until the first frame is ready, must be called before super
        installSplashScreen()
        super.onCreate(savedInstanceState)
        //drawing behind the status and navigation bars, scaffold handles the padding
        enableEdgeToEdge()

        //setting up osmdroid once before any map is created
        val osmConfig = Configuration.getInstance()
        osmConfig.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        //OpenStreetMap blocks apps that don't identify themselves, using the package name as the user agent
        osmConfig.userAgentValue = packageName
        //keeping downloaded tiles in the app's own cache folder so no storage permission is needed
        osmConfig.osmdroidBasePath = File(cacheDir, "osmdroid")
        osmConfig.osmdroidTileCache = File(osmConfig.osmdroidBasePath, "tiles")

        setContent {
            DigitalAtlasAppTheme {
                MainScreen(
                    //explicit intent to SettingsActivity, no extras needed
                    onSettingsClick = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    },
                    //explicit intent to the details screen, carrying the tapped place as extras
                    onSeeDetails = { place ->
                        startActivity(PlaceDetailActivity.newIntent(this, place))
                    }
                )
            }
        }
    }
}