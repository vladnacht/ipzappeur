package io.github.vladnacht.ipzappeur.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/** Tells whether the device has any network, so a reconnection waits for it instead of burning attempts. */
class ConnectivityWatcher(context: Context) {
    private val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val networks = HashSet<Network>()
    private val _online = MutableStateFlow(manager.activeNetwork != null)
    val online: StateFlow<Boolean> = _online

    init {
        val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = update { networks.add(network) }
            override fun onLost(network: Network) = update { networks.remove(network) }
        }
        // A device that refuses the callback is treated as always online: retries then follow the normal delays.
        runCatching { manager.registerNetworkCallback(request, callback) }.onFailure { _online.value = true }
    }

    private fun update(change: () -> Unit) {
        synchronized(networks) {
            change()
            _online.value = networks.isNotEmpty()
        }
    }

    suspend fun awaitOnline() {
        online.first { it }
    }
}
