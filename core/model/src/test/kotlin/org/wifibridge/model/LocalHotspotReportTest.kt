package org.wifibridge.model

import org.junit.Assert.*
import org.junit.Test

class LocalHotspotReportTest {
    @Test fun newExperimentDoesNotClaimSuccess() {
        val report = LocalHotspotReport()
        assertEquals(HotspotPhase.NOT_STARTED, report.phase)
        assertNull(report.wifiValidatedAfterStart)
        assertTrue(report.redactedText().contains("NOT_MEASURED"))
    }

    @Test fun aStartedHotspotIsNotReportedAsInternetSharing() {
        val report = LocalHotspotReport(
            phase = HotspotPhase.ACTIVE,
            wifiValidatedBefore = true,
            wifiValidatedAfterStart = true,
            wifiStayedValidated = true,
            reasonCode = "HOTSPOT_RUNNING_WIFI_VALIDATED"
        )
        assertTrue(report.redactedText().contains("Hotspot test phase: ACTIVE"))
        assertTrue(report.redactedText().contains("DOES NOT grant Internet access"))
    }

    @Test fun wifiLossRemainsVisibleAfterStopped() {
        val report = LocalHotspotReport(
            phase = HotspotPhase.STOPPED,
            wifiValidatedBefore = true,
            wifiValidatedAfterStart = false,
            wifiStayedValidated = false,
            reasonCode = "UPSTREAM_WIFI_LOST_AUTO_STOP"
        )
        assertTrue(report.redactedText().contains("maintained throughout observation: false"))
        assertTrue(report.redactedText().contains("UPSTREAM_WIFI_LOST_AUTO_STOP"))
    }

    @Test fun reportModelContainsNoSecretsOrNetworkIdentifiers() {
        val report = LocalHotspotReport(
            HotspotPhase.ACTIVE, true, true, true,
            "HOTSPOT_RUNNING_WIFI_VALIDATED"
        ).redactedText()
        assertFalse(report.contains("WPA3"))
        assertFalse(report.contains("Password:"))
        assertFalse(report.contains("SSID:"))
        assertFalse(report.contains("BSSID:"))
        assertFalse(report.contains("MAC:"))
        assertFalse(report.contains("IP address:"))
    }
}
