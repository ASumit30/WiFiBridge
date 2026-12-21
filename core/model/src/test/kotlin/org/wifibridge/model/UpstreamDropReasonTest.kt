package org.wifibridge.model

import org.junit.Assert.assertEquals
import org.junit.Test

class UpstreamDropReasonTest {
    private val validated = NetworkObservation(
        wifiNetworkVisible = true,
        validatedWifiVisible = true,
        vpnDetected = false,
        cellularNetworkVisible = false
    )

    @Test fun noFaultWhenWifiValidated() {
        assertEquals("UPSTREAM_WIFI_VALIDATED", UpstreamDropReason.classify(true, validated))
    }

    @Test fun detectRadioOff() {
        assertEquals("WIFI_RADIO_DISABLED_DURING_HOTSPOT",
            UpstreamDropReason.classify(false, validated.copy(
                wifiNetworkVisible = false, validatedWifiVisible = false
            )))
    }

    @Test fun distinguishDisconnectFromRadioOff() {
        assertEquals("UPSTREAM_WIFI_NETWORK_DISCONNECTED",
            UpstreamDropReason.classify(true, validated.copy(
                wifiNetworkVisible = false, validatedWifiVisible = false
            )))
    }

    @Test fun distinguishValidationLossFromDisconnection() {
        assertEquals("UPSTREAM_WIFI_PRESENT_BUT_UNVALIDATED",
            UpstreamDropReason.classify(true, validated.copy(validatedWifiVisible = false)))
    }

    @Test fun unknownRadioIsNotFalselyCalledDisabled() {
        assertEquals("UPSTREAM_WIFI_NETWORK_DISCONNECTED",
            UpstreamDropReason.classify(null, validated.copy(
                wifiNetworkVisible = false, validatedWifiVisible = false
            )))
    }

    @Test fun vpnIsNeverMisclassifiedAsNormalWifi() {
        assertEquals("VPN_DETECTED_AUTO_STOP",
            UpstreamDropReason.classify(true, validated.copy(vpnDetected = true)))
    }

    @Test fun presenceOfCellularDoesNotPreventWiFiClassification() {
        assertEquals("UPSTREAM_WIFI_PRESENT_BUT_UNVALIDATED",
            UpstreamDropReason.classify(true, validated.copy(
                validatedWifiVisible = false, cellularNetworkVisible = true
            )))
    }

    @Test fun detectDefaultRouteLostEvenWhenWifiUpstreamValidated() {
        assertEquals("DEFAULT_ROUTE_UNVALIDATED",
            UpstreamDropReason.classify(true, validated.copy(
                defaultNetworkPresent = true, defaultNetworkWifi = true,
                defaultNetworkValidated = false
            )))
    }

    @Test fun detectUnexpectedCellularDefaultEvenIfWifiValidated() {
        assertEquals("DEFAULT_ROUTE_SWITCHED_TO_CELLULAR",
            UpstreamDropReason.classify(true, validated.copy(
                defaultNetworkPresent = true, defaultNetworkCellular = true,
                defaultNetworkValidated = true
            )))
    }

    @Test fun detectDefaultRouteMissingWithoutCallingRadioOff() {
        assertEquals("DEFAULT_ROUTE_MISSING",
            UpstreamDropReason.classify(true, validated.copy(defaultNetworkPresent = false)))
    }
}
