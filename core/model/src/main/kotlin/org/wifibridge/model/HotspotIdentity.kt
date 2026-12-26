package org.wifibridge.model

import java.nio.charset.StandardCharsets

/**
 * Only applied by the public Android 16+ LocalOnlyHotspot custom-config API.
 * This data never belongs in diagnostic exports or app logs.
 */
data class HotspotIdentity(val ssid: String, val passphrase: String) {
    fun isValid(): Boolean =
        ssid.isNotBlank() &&
        ssid.toByteArray(StandardCharsets.UTF_8).size in 1..32 &&
        passphrase.length in 8..63 &&
        passphrase.all { it.code in 32..126 }

    companion object {
        const val MIN_PUBLIC_API = 36
    }
}
