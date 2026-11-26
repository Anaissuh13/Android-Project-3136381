package ie.griffith.digitalatlas.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

//shaking harder than 2.7 times gravity counts as a shake, normal walking or turning the phone stays well under it
private const val SHAKE_THRESHOLD_G = 2.7f
//one shake makes several big readings in a row, so ignoring the rest for a second
private const val SHAKE_COOLDOWN_MS = 1_000L

//tilting less than this (in m/s², about 6 degrees) is ignored, so a slightly shaky hand doesn't move the map
private const val TILT_DEAD_ZONE = 1.0f
//how many pixels the map moves per reading for each m/s² of tilt past the dead zone
private const val TILT_SPEED = 2f
//if no reading came in for this long the app was paused, so the current angle becomes the new "flat"
private const val TILT_RECALIBRATE_MS = 500L
//a phone that's only being tilted feels about 1g. readings outside this range mean it's being shaken or bumped
private const val CALM_MIN_G = 0.8f
private const val CALM_MAX_G = 1.2f
//true if the phone has an accelerometer, settings greys out the switches if it doesn't
fun hasAccelerometer(context: Context): Boolean {
    val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    return manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
}

//listens to the accelerometer only while the screen is visible. registered in onResume and
//unregistered in onPause, so the sensor isn't draining the battery while the app is in the background.
//nothing is registered at all when enabled is false
@Composable
fun AccelerometerEffect(enabled: Boolean, onReading: (x: Float, y: Float, z: Float) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    //always calling the newest version of onReading without having to re-register the listener
    val latestOnReading by rememberUpdatedState(onReading)

    DisposableEffect(enabled, lifecycleOwner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        //switched off in settings, or the phone has no accelerometer
        if (!enabled || sensor == null) return@DisposableEffect onDispose { }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                latestOnReading(event.values[0], event.values[1], event.values[2])
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                //SENSOR_DELAY_GAME is about 50 readings a second, smooth enough for panning the map
                Lifecycle.Event.ON_RESUME -> manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                Lifecycle.Event.ON_PAUSE -> manager.unregisterListener(listener)
                else -> Unit
            }
        }
        //addObserver straight away sends ON_RESUME if the screen is already showing, so it starts listening now
        lifecycleOwner.lifecycle.addObserver(observer)
        //runs when the switch is turned off or the user leaves the map tab
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            manager.unregisterListener(listener)
        }
    }
}

//works out from accelerometer readings when the phone has been shaken
class ShakeDetector(private val onShake: () -> Unit) {

    private var lastShakeTime = 0L

    fun onReading(x: Float, y: Float, z: Float) {
        //total force on the phone compared to gravity. lying still it's 1g, a shake spikes way above that
        val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (gForce < SHAKE_THRESHOLD_G) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastShakeTime < SHAKE_COOLDOWN_MS) return
        lastShakeTime = now
        onShake()
    }
}

//turns tilting the phone into map movement, like a marble rolling the way the phone leans.
//whatever angle the phone is held at when it starts counts as "flat", so it works sitting or standing
class TiltPanner(private val onPan: (dx: Int, dy: Int) -> Unit) {

    private var neutralX = 0f
    private var neutralY = 0f
    private var lastReadingTime = 0L

    fun onReading(x: Float, y: Float, z: Float) {
        //skipping readings while the phone is being shaken or bumped. otherwise a shake would count as a
        //huge tilt, and could even be saved as the new "flat" and make the map drift off on its own
        val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (gForce < CALM_MIN_G || gForce > CALM_MAX_G) return

        val now = SystemClock.elapsedRealtime()
        //first reading, or the first one after the app was paused: remembering this angle as flat
        if (now - lastReadingTime > TILT_RECALIBRATE_MS) {
            neutralX = x
            neutralY = y
        }
        lastReadingTime = now

        //x goes negative when the right side dips, so it's flipped to move the map right.
        //y drops when the top dips, which already matches moving the map up
        val dx = -panAmount(x - neutralX)
        val dy = panAmount(y - neutralY)
        if (dx != 0 || dy != 0) onPan(dx, dy)
    }

    //nothing inside the dead zone, then faster the further the phone is tilted
    private fun panAmount(tilt: Float): Int {
        if (abs(tilt) < TILT_DEAD_ZONE) return 0
        return ((tilt - sign(tilt) * TILT_DEAD_ZONE) * TILT_SPEED).toInt()
    }
}