package org.wifibridge.connectivity

import android.content.Context
import android.net.ConnectivityManager
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

/** The exact AP-side IPv4 address the Windows client calls its default gateway. */
data class LocalProxyInterface(val address: Inet4Address, val prefixLength: Int) {
    val displayIp: String get() = address.hostAddress ?: ""
}

object LocalProxyInterfaces {
    /**
     * Conservative inventory: NEVER bind to all interfaces or to the upstream
     * router Wi-Fi address. Fail closed when Android hides upstream properties.
     * A user must explicitly choose the address matching Windows' Gateway.
     */
    fun candidates(context: Context, monitor: WifiUpstreamMonitor): List<LocalProxyInterface> {
        val upstream = try { monitor.requireValidatedWifi() } catch (_: Exception) { return emptyList() }
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val upstreamProperties = cm.getLinkProperties(upstream) ?: return emptyList()
        val upstreamIps = upstreamProperties.linkAddresses.map { it.address }.toSet()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()?.let { Collections.list(it) } ?: return emptyList()
        } catch (_: Exception) { return emptyList() }
        return interfaces.asSequence()
            .filter { nic ->
                try { nic.isUp && !nic.isLoopback && !nic.isVirtual } catch (_: Exception) { false }
            }
            .flatMap { nic ->
                nic.interfaceAddresses.orEmpty().asSequence().mapNotNull { assigned ->
                    val address = assigned.address as? Inet4Address ?: return@mapNotNull null
                    val prefix = assigned.networkPrefixLength.toInt()
                    if (!address.isSiteLocalAddress || address in upstreamIps || prefix !in 16..30) null
                    else LocalProxyInterface(address, prefix)
                }
            }
            .distinctBy { it.displayIp }
            .sortedBy { it.displayIp }
            .toList()
    }
}
