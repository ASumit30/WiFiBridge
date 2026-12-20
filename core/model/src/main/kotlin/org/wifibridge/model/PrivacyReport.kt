package org.wifibridge.model

/** No SSIDs, MAC addresses, IP addresses, phone numbers or identifiers. */
object PrivacyReport {
    fun render(device: DeviceCapabilities, network: NetworkObservation): String = buildString {
        appendLine("WiFiBridge phase 1 diagnostic (manual local export)")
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
        appendLine("Wi-Fi-to-Wi-Fi sharing: NOT TESTED")
        appendLine("HTTP CONNECT proxy: NOT RUNNING")
        appendLine("Internet sharing: NOT IMPLEMENTED IN PHASE 1")
        appendLine("No SSID, Wi-Fi password, MAC or IP address collected.")
    }
}
