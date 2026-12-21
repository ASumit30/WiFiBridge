package org.wifibridge.model

/**
 * Non-sensitive, app-authored reason codes for a lost validated Wi-Fi upstream.
 * Never infer that the app disabled Wi-Fi: the radio change can originate from
 * Android firmware, power policy, or user actions.
 */
object UpstreamDropReason {
    fun classify(wifiRadioEnabled: Boolean?, network: NetworkObservation): String = when {
        network.vpnDetected -> "VPN_DETECTED_AUTO_STOP"
        wifiRadioEnabled == false -> "WIFI_RADIO_DISABLED_DURING_HOTSPOT"
        !network.wifiNetworkVisible -> "UPSTREAM_WIFI_NETWORK_DISCONNECTED"
        !network.validatedWifiVisible -> "UPSTREAM_WIFI_PRESENT_BUT_UNVALIDATED"
        network.defaultNetworkCellular == true -> "DEFAULT_ROUTE_SWITCHED_TO_CELLULAR"
        network.defaultNetworkPresent == false -> "DEFAULT_ROUTE_MISSING"
        network.defaultNetworkValidated == false -> "DEFAULT_ROUTE_UNVALIDATED"
        else -> "UPSTREAM_WIFI_VALIDATED"
    }
}
