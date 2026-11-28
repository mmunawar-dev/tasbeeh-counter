package com.adkit.internal

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Watches the default network. When a validated internet connection comes back after the app saw none, listeners
 * hear [onRestored] (on the main thread, debounced), so slots left empty while offline load at once instead of on
 * the next navigation, and consent, Remote Config and preloads that failed offline are tried again.
 */
internal class NetworkWatcher(app: Application) {

    fun interface Listener {
        fun onRestored()
    }

    private val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _isOnline = MutableStateFlow(app.isOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val listeners = CopyOnWriteArrayList<Listener>()
    private val notify = Runnable { listeners.forEach { it.onRestored() } }

    init {
        runCatching {
            connectivity?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    update(
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    )
                }

                override fun onLost(network: Network) = update(false)
            })
        }.onFailure { AdLog.w("network: callback not registered", it) }
    }

    fun addListener(listener: Listener) {
        listeners.addIfAbsent(listener)
    }

    // Called on a ConnectivityManager thread
    private fun update(online: Boolean) {
        val wasOnline = _isOnline.value
        _isOnline.value = online
        if (online && !wasOnline) {
            AdLog.i("network: back online")
            // Debounced: a flapping connection notifies once, after it settles
            mainHandler.removeCallbacks(notify)
            mainHandler.postDelayed(notify, SETTLE_MS)
        } else if (!online && wasOnline) {
            AdLog.i("network: offline")
            mainHandler.removeCallbacks(notify)
        }
    }

    private companion object {
        const val SETTLE_MS = 1_000L
    }
}
