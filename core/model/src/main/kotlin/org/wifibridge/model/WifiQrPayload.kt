package org.wifibridge.model

/**
 * Standard ZXing Wi-Fi QR payload. It contains live session credentials!
 * Never store, log, add to analytics, or include in exported diagnostics.
 */
object WifiQrPayload {
    fun encode(ssid: String, passphrase: String): String {
        require(ssid.isNotBlank()) { "SSID is required" }
        require(passphrase.length >= 8) { "WPA passphrase must be at least 8 characters" }
        // Android LocalOnlyHotspot defaults to WPA-personal security. The
        // payload's T:WPA format is recognized by Windows 11 Camera.
        return "WIFI:T:WPA;S:\${escape(ssid)};P:\${escape(passphrase)};;"
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            if (ch == '\\' || ch == ';' || ch == ',' || ch == ':' || ch == '"') {
                append('\\')
            }
            append(ch)
        }
    }
}
