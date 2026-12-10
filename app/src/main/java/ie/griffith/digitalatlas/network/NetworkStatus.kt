package ie.griffith.digitalatlas.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

//Milestone 3: true while the phone has a network connection, updates by itself when it changes
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val connectivityManager = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    //starting value: is there a network right now
    var online by remember { mutableStateOf(connectivityManager.activeNetwork != null) }

    DisposableEffect(connectivityManager) {
        //android calls these whenever the connection comes back or drops
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online = true
            }

            override fun onLost(network: Network) {
                online = false
            }
        }
        connectivityManager.registerDefaultNetworkCallback(callback)
        //stop listening when the screen is closed
        onDispose { connectivityManager.unregisterNetworkCallback(callback) }
    }
    return online
}