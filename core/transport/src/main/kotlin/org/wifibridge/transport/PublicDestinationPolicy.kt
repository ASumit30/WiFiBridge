package org.wifibridge.transport

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/** Second check after DNS resolution, to limit private-network access via CONNECT. */
object PublicDestinationPolicy {
    fun isPublic(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return false
        val b = address.address
        if (address is Inet4Address) {
            val a = b[0].toInt() and 0xff
            val c = b[1].toInt() and 0xff
            return when {
                a == 0 || a == 10 || a == 127 || a >= 224 -> false
                a == 100 && c in 64..127 -> false  // CGNAT
                a == 169 && c == 254 -> false
                a == 172 && c in 16..31 -> false
                a == 192 && c == 168 -> false
                a == 192 && c == 0 -> false
                a == 192 && c == 88 && (b[2].toInt() and 0xff) == 99 -> false
                a == 198 && c in 18..19 -> false  // benchmarking
                a == 198 && c == 51 && (b[2].toInt() and 0xff) == 100 -> false
                a == 203 && c == 0 && (b[2].toInt() and 0xff) == 113 -> false
                else -> true
            }
        }
        if (address is Inet6Address) {
            // Unique-local fc00::/7, and any IPv4-mapped IPv6 if represented as v6.
            val first = b[0].toInt() and 0xff
            if (first and 0xfe == 0xfc) return false
            if (b.sliceArray(0..9).all { it.toInt() == 0 } && b[10].toInt() == -1 && b[11].toInt() == -1) {
                return isPublic(InetAddress.getByAddress(b.sliceArray(12..15)))
            }
        }
        return true
    }
}
