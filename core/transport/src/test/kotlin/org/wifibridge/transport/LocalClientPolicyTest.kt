package org.wifibridge.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class LocalClientPolicyTest {
    private val ap = InetAddress.getByName("192.168.48.1") as java.net.Inet4Address

    @Test fun adjacentDhcpClientMayConnect() {
        assertTrue(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.23"), ap, 24))
    }

    @Test fun gatewayItselfAndDifferentSubnetAreRejected() {
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.1"), ap, 24))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("192.168.49.23"), ap, 24))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("10.1.2.2"), ap, 24))
    }

    @Test fun rejectsPublicAndLoopbackAndIpv6() {
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("8.8.8.8"), ap, 24))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("127.0.0.1"), ap, 24))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("fd00::5"), ap, 24))
    }

    @Test fun nonOctetPrefixMustBeHonored() {
        assertTrue(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.126"), ap, 25))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.200"), ap, 25))
    }

    @Test fun unsafePrefixesAreRejected() {
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.2"), ap, 0))
        assertFalse(LocalClientPolicy.allowed(InetAddress.getByName("192.168.48.2"), ap, 32))
    }
}
