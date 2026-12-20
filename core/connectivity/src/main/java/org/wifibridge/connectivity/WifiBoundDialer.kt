package org.wifibridge.connectivity

import org.wifibridge.transport.PublicDestinationPolicy
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Reserved for phase 2. DNS and TCP are both bound to the SAME Android Wi-Fi
 * Network, never to the process default network or a cellular fallback.
 *
 * IMPORTANT: The caller must close all sockets when the Wi-Fi network is lost;
 * currently there is no forwarding service wired to this class.
 */
class WifiBoundDialer(private val monitor: WifiUpstreamMonitor) {
    @Throws(IOException::class)
    fun connectHttps(host: String, timeoutMillis: Int = 5000): Socket {
        require(timeoutMillis in 1..30000) { "Invalid connect timeout" }
        val network = monitor.requireValidatedWifi()
        // The network-specific resolver prevents DNS silently using cellular.
        val addresses = network.getAllByName(host).filter(PublicDestinationPolicy::isPublic)
        if (addresses.isEmpty()) throw IOException("No eligible public destination address")
        var lastError: IOException? = null
        for (address in addresses) {
            if (monitor.requireValidatedWifi() != network) throw IOException("Wi-Fi upstream changed")
            val socket = network.socketFactory.createSocket()
            try {
                socket.connect(InetSocketAddress(address, 443), timeoutMillis)
                if (monitor.requireValidatedWifi() != network) throw IOException("Wi-Fi upstream changed")
                return socket
            } catch (e: IOException) {
                try { socket.close() } catch (_: IOException) { }
                lastError = e
            }
        }
        throw IOException("Wi-Fi-bound connection failed", lastError)
    }
}
