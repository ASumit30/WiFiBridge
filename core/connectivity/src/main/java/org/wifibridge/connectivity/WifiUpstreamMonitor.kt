package org.wifibridge.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import org.wifibridge.model.NetworkObservation
import org.wifibridge.model.UpstreamFlags
import org.wifibridge.model.WifiEgressPolicy
import java.io.IOException

/**
 * Observes Wi-Fi state. A Wi-Fi egress lease is only issued while Android
 * reports a validated Internet-capable Wi-Fi network and no active VPN.
 * No network/process-wide binding, no cellular data fallback.
 *
 * Phase 2 will stop all active relay sockets on lost/capability-change events.
 * This class itself does not open a listener or forward traffic.
 */
class WifiUpstreamMonitor(context: Context, private val onChanged: () -> Unit = {}) {
    private val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val lock = Any()
    private var running = false
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = onChanged()
        override fun onLost(network: Network) = onChanged()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = onChanged()
    }

    fun start() {
        synchronized(lock) {
            if (running) return
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            manager.registerNetworkCallback(request, callback)
            running = true
        }
        onChanged()
    }

    fun stop() {
        synchronized(lock) {
            if (!running) return
            running = false
            try { manager.unregisterNetworkCallback(callback) } catch (_: IllegalArgumentException) { }
        }
    }

    /** Call from an ordinary thread, not synchronously from NetworkCallback. */
    fun snapshot(): NetworkObservation {
        val all = manager.allNetworks.mapNotNull { manager.getNetworkCapabilities(it) }
        val wifi = all.filter { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        val defaultCaps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        return NetworkObservation(
            wifiNetworkVisible = wifi.isNotEmpty(),
            validatedWifiVisible = wifi.any {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            },
            vpnDetected = all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) },
            cellularNetworkVisible = all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) },
            defaultNetworkPresent = defaultCaps != null,
            defaultNetworkWifi = defaultCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            defaultNetworkValidated = defaultCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            defaultNetworkCellular = defaultCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        )
    }

    /** Fails closed. It deliberately refuses to route around a VPN. */
    @Throws(IOException::class)
    fun requireValidatedWifi(): Network {
        val caps = manager.allNetworks.mapNotNull { net ->
            manager.getNetworkCapabilities(net)?.let { net to it }
        }
        val vpnDetected = caps.any { (_, c) -> c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
        val eligible = caps.firstOrNull { (_, c) ->
            WifiEgressPolicy.isAllowed(
                UpstreamFlags(
                    hasWifiTransport = c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                    hasCellularTransport = c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                    hasVpnTransport = c.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                    hasInternetCapability = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                    isValidated = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                    isCaptivePortal = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                    anyVpnDetected = vpnDetected
                )
            )
        }
        return eligible?.first ?: throw IOException("No approved validated Wi-Fi upstream")
    }
}
