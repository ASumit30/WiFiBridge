package org.wifibridge.model

import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    private val good = UpstreamFlags(true, false, false, true, true, false, false)

    @Test fun validatedWifiAllowed() { assertTrue(WifiEgressPolicy.isAllowed(good)) }
    @Test fun cellularFallbackDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(hasWifiTransport = false, hasCellularTransport = true))) }
    @Test fun mixedCellularWifiDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(hasCellularTransport = true))) }
    @Test fun captivePortalDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(isCaptivePortal = true))) }
    @Test fun unvalidatedDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(isValidated = false))) }
    @Test fun vpnDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(anyVpnDetected = true))) }
    @Test fun vpnTransportDenied() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(hasVpnTransport = true))) }
    @Test fun internetCapabilityRequired() { assertFalse(WifiEgressPolicy.isAllowed(good.copy(hasInternetCapability = false))) }
    @Test fun concurrencyNoCannotBeAdvertisedAsAvailable() {
        val dev = DeviceCapabilities("Test", "T", 35, "15", true, Evidence.REPORTED_NO, true)
        assertEquals(Readiness.NOT_AVAILABLE, SharingModePlanner.assess(dev).first { it.mode == SharingMode.HOTSPOT_PROXY }.readiness)
    }
    @Test fun reportedConcurrencyStillExperimental() {
        val dev = DeviceCapabilities("Test", "T", 35, "15", true, Evidence.REPORTED_YES, true)
        assertEquals(Readiness.EXPERIMENTAL, SharingModePlanner.assess(dev).first { it.mode == SharingMode.HOTSPOT_PROXY }.readiness)
    }
    @Test fun reportDoesNotContainSensitiveNetworkIdentifiers() {
        val report = PrivacyReport.render(DeviceCapabilities("Test", "T", 35, "15", true, Evidence.NOT_EXPOSED, false), NetworkObservation(true, true, false, false))
        assertFalse(report.contains("BSSID:")); assertFalse(report.contains("SSID:"))
        assertFalse(report.contains("MAC:"))
    }
    @Test fun happyPathStateMachine() {
        var state = ShareStage.IDLE
        listOf(
            ShareEvent.START_REQUESTED, ShareEvent.WIFI_VALIDATED,
            ShareEvent.LOCAL_LINK_READY, ShareEvent.CLIENT_CONNECTED,
            ShareEvent.PROXY_READY
        ).forEach { state = ShareSessionTransitions.next(state, it) }
        assertEquals(ShareStage.SHARING, state)
    }
    @Test fun activeSessionFailsClosedOnWifiLoss() {
        assertEquals(ShareStage.STOPPING, ShareSessionTransitions.next(ShareStage.SHARING, ShareEvent.WIFI_LOST))
        assertEquals(ShareStage.STOPPING, ShareSessionTransitions.next(ShareStage.STARTING_PROXY, ShareEvent.VPN_DETECTED))
        assertEquals(ShareStage.STOPPING, ShareSessionTransitions.next(ShareStage.WAITING_FOR_CLIENT, ShareEvent.PERMISSION_REVOKED))
        assertEquals(ShareStage.IDLE, ShareSessionTransitions.next(ShareStage.STOPPING, ShareEvent.CLEANUP_COMPLETE))
    }
    @Test fun stateMachineRejectsPrematureSharing() {
        assertEquals(ShareStage.IDLE, ShareSessionTransitions.next(ShareStage.IDLE, ShareEvent.PROXY_READY))
        assertEquals(ShareStage.CHECKING_WIFI, ShareSessionTransitions.next(ShareStage.CHECKING_WIFI, ShareEvent.PROXY_READY))
    }
}
