package ie.griffith.digitalatlas.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

//the two location permissions, asked for together. on android 12+ the user can pick
//"approximate" which only grants coarse, the app still works with that
val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

//giving up after 10 seconds instead of leaving the spinner going forever
private const val LOCATION_TIMEOUT_MS = 10_000L

//a saved location younger than this is still good enough to use without waiting for gps
private const val RECENT_LOCATION_NANOS = 2 * 60 * 1_000_000_000L

//what can go wrong when looking for the user, the map shows a different message for each
enum class LocationProblem { PERMISSION_DENIED, LOCATION_OFF, NOT_FOUND }

//the answer from findMyLocation, either a location or the reason there isn't one
sealed interface LocationResult {
    data class Success(val location: Location) : LocationResult
    data class Failed(val problem: LocationProblem) : LocationResult
}

//true if the user has allowed either precise or approximate location
fun hasLocationPermission(context: Context): Boolean =
    LOCATION_PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

//gets the phone's location once, only when the user presses the button.
//using android's own LocationManager instead of google play services so no extra library is needed
//and it works on any phone. the location is never saved or sent anywhere, it only moves the map
//(the permission is checked right at the start, so the lint warning about it is suppressed)
@SuppressLint("MissingPermission")
suspend fun findMyLocation(context: Context): LocationResult {
    if (!hasLocationPermission(context)) return LocationResult.Failed(LocationProblem.PERMISSION_DENIED)

    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (!LocationManagerCompat.isLocationEnabled(manager)) return LocationResult.Failed(LocationProblem.LOCATION_OFF)

    //gps needs precise permission, network and fused also work with approximate
    val precise = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val candidates = buildList {
        if (precise) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
    }
    val provider = candidates.firstOrNull { manager.isProviderEnabled(it) }
        ?: return LocationResult.Failed(LocationProblem.LOCATION_OFF)

    //using the last known location straight away if it's under 2 minutes old. a fresh gps fix can take
    //a few seconds, and without this the button looked like it did nothing
    manager.getLastKnownLocation(provider)
        ?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < RECENT_LOCATION_NANOS }
        ?.let { return LocationResult.Success(it) }

    //asking for a fresh fix, and falling back to the last known one if it takes too long
    val location = withTimeoutOrNull(LOCATION_TIMEOUT_MS) { currentLocation(context, manager, provider) }
        ?: manager.getLastKnownLocation(provider)

    return if (location != null) LocationResult.Success(location)
    else LocationResult.Failed(LocationProblem.NOT_FOUND)
}

//turning the callback based location request into a suspend function, so the viewmodel can just
//call it inside a coroutine. if the coroutine is cancelled (timeout) the request is cancelled too
@SuppressLint("MissingPermission")
private suspend fun currentLocation(context: Context, manager: LocationManager, provider: String): Location? =
    suspendCancellableCoroutine { continuation ->
        val cancelSignal = CancellationSignal()
        continuation.invokeOnCancellation { cancelSignal.cancel() }
        //the answer comes back on the main thread, then resume() hands it back to the coroutine
        LocationManagerCompat.getCurrentLocation(
            manager,
            provider,
            cancelSignal,
            ContextCompat.getMainExecutor(context)
        ) { location -> if (continuation.isActive) continuation.resume(location) }
    }