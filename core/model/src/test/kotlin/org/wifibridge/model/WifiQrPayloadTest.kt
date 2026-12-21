package org.wifibridge.model

import org.junit.Assert.*
import org.junit.Test

class WifiQrPayloadTest {
    @Test fun simpleWpaNetworkMatchesStandard() {
        assertEquals(
            "WIFI:T:WPA;S:TestNet;P:password123;;",
            WifiQrPayload.encode("TestNet", "password123")
        )
    }

    @Test fun specialCharsAreEscapedAccordingToZxingFormat() {
        val result = WifiQrPayload.encode("Net;A:B", "pa;ss,word\\\"123")
        assertTrue(result.startsWith("WIFI:T:WPA;S:Net\\;A\\:B;P:"))
        assertTrue(result.contains("pa\\;ss\\,word\\\\\\\"123"))
    }

    @Test fun rejectsMissingOrTooShortCredential() {
        try {
            WifiQrPayload.encode("", "password123")
            fail("Empty SSID should be rejected")
        } catch (_: IllegalArgumentException) {}
        try {
            WifiQrPayload.encode("Test", "123")
            fail("Too-short key should be rejected")
        } catch (_: IllegalArgumentException) {}
    }

    @Test fun resultHasNoUriOrRemoteEndpoint() {
        val payload = WifiQrPayload.encode("OfflineLab", "transient_pass123")
        assertTrue(payload.startsWith("WIFI:"))
        assertFalse(payload.contains("https://"))
        assertFalse(payload.contains("http://"))
    }
}
