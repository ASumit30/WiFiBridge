package org.wifibridge.transport

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.util.Base64

class ProtocolTest {
    private fun parse(request: String) = ConnectProtocol.parse(ByteArrayInputStream(request.toByteArray(Charsets.US_ASCII)))
    @Test fun validHttpsConnect() {
        val result = parse("CONNECT example.com:443 HTTP/1.1\r\nHost: example.com:443\r\n\r\n")
        assertEquals("example.com", (result as ConnectParseResult.Accepted).request.host)
    }
    @Test fun ordinaryHttpRejected() { assertEquals(405, (parse("GET / HTTP/1.1\r\n\r\n") as ConnectParseResult.Rejected).httpStatus) }
    @Test fun nonHttpsPortRejected() { assertTrue(parse("CONNECT example.com:80 HTTP/1.1\r\n\r\n") is ConnectParseResult.Rejected) }
    @Test fun localhostRejected() { assertTrue(parse("CONNECT localhost:443 HTTP/1.1\r\n\r\n") is ConnectParseResult.Rejected) }
    @Test fun duplicateAuthorizationRejected() { assertTrue(parse("CONNECT example.com:443 HTTP/1.1\r\nProxy-Authorization: A\r\nProxy-Authorization: B\r\n\r\n") is ConnectParseResult.Rejected) }
    @Test fun giantHeadersRejected() { assertEquals(431, (parse("CONNECT example.com:443 HTTP/1.1\r\nX: ${"a".repeat(9000)}\r\n\r\n") as ConnectParseResult.Rejected).httpStatus) }
    @Test fun authenticationWorksAndDeniesWrongSecret() {
        val cred = SessionCredentials("wfb", "secret")
        val value = Base64.getEncoder().encodeToString("wfb:secret".toByteArray())
        assertTrue(ProxyAuthentication.isValid("Basic $value", cred))
        assertFalse(ProxyAuthentication.isValid("Basic wrong", cred))
        assertFalse(ProxyAuthentication.isValid(null, cred))
    }
    @Test fun rejectPrivateTargets() {
        listOf("127.0.0.1", "192.168.1.1", "10.0.0.1", "172.16.0.1", "100.64.0.1", "169.254.1.1", "fc00::1", "::1").forEach {
            assertFalse(it, PublicDestinationPolicy.isPublic(InetAddress.getByName(it)))
        }
    }
    @Test fun allowPublicIp() { assertTrue(PublicDestinationPolicy.isPublic(InetAddress.getByName("1.1.1.1"))) }
}
