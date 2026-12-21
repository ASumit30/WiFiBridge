package org.wifibridge.transport

import java.net.Inet4Address
import java.net.InetAddress

/**
 * Reject client sockets from outside the exact selected local AP IPv4 subnet.
 * Combined with binding to one non-upstream interface IP, this prevents an
 * internet-facing or main-LAN proxy. No client addresses are logged.
 */
object LocalClientPolicy {
    fun allowed(client: InetAddress, local: Inet4Address, prefixLength: Int): Boolean {
        if (client !is Inet4Address || prefixLength !in 16..30) return false
        if (!client.isSiteLocalAddress || client.isLoopbackAddress ||
            client == local || client.isMulticastAddress) return false
        val c = client.address
        val l = local.address
        val full = prefixLength / 8
        for (i in 0 until full) if (c[i] != l[i]) return false
        val extra = prefixLength % 8
        if (extra != 0) {
            val mask = (0xff shl (8 - extra)) and 0xff
            if ((c[full].toInt() and mask) != (l[full].toInt() and mask)) return false
        }
        return true
    }
}
