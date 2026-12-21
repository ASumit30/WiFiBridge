package org.wifibridge.model

/** No SSIDs, MAC addresses, IP addresses, phone numbers or identifiers. */
object PrivacyReport {
    fun render(device: DeviceCapabilities, network: NetworkObservation): String = buildString {
        appendLine("WiFiBridge general compatibility report (manual local export)")
        appendLine("Manufacturer: ${device.manufacturer}")
        appendLine("Model: ${device.model}")
        appendLine("Android API: ${device.androidApi}")
        appendLine("Android version: ${device.androidRelease}")
        appendLine("Wi-Fi enabled: ${device.wifiEnabled}")
        appendLine("STA/AP concurrency flag: ${device.staApConcurrency}")
        appendLine("Wi-Fi Direct feature: ${device.wifiDirectFeature}")
        appendLine("Wi-Fi network visible: ${network.wifiNetworkVisible}")
        appendLine("Validated Wi-Fi visible: ${network.validatedWifiVisible}")
        appendLine("VPN detected: ${network.vpnDetected}")
        appendLine("Cellular network visible: ${network.cellularNetworkVisible}")
        appendLine("Default network present: ${network.defaultNetworkPresent ?: "NOT_MEASURED"}")
        appendLine("Default network uses Wi-Fi: ${network.defaultNetworkWifi ?: "NOT_MEASURED"}")
        appendLine("Default network uses cellular: ${network.defaultNetworkCellular ?: "NOT_MEASURED"}")
        appendLine("Default network Internet-validated: ${network.defaultNetworkValidated ?: "NOT_MEASURED"}")
        appendLine("Native Wi-Fi-to-Wi-Fi tethering: NOT IMPLEMENTED; experimental HTTPS proxy is separate")
        appendLine("HTTP CONNECT proxy: check separate live Phase 3 session status")
        appendLine("Native Internet tethering: NOT IMPLEMENTED; experimental proxy-aware HTTPS only")
        appendLine("No SSID, Wi-Fi password, MAC or IP address collected.")
    }
}
