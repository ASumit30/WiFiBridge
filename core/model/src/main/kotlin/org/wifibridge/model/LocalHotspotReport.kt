package org.wifibridge.model

/**
 * Public diagnostic evidence only. Never put Wi-Fi credentials, network identifiers,
 * exception messages, or client addresses into this type.
 */
enum class HotspotPhase { NOT_STARTED, STARTING, ACTIVE, STOPPED, FAILED }

data class LocalHotspotReport(
    val phase: HotspotPhase = HotspotPhase.NOT_STARTED,
    val wifiValidatedBefore: Boolean? = null,
    val wifiValidatedAfterStart: Boolean? = null,
    val wifiStayedValidated: Boolean? = null,
    val reasonCode: String = "NONE"
) {
    fun redactedText(): String = buildString {
        appendLine("Local-only hotspot experiment (no Internet forwarding)")
        appendLine("Hotspot test phase: $phase")
        appendLine("Validated Wi-Fi before hotspot: ${wifiValidatedBefore ?: "NOT_MEASURED"}")
        appendLine("Validated Wi-Fi after hotspot started: ${wifiValidatedAfterStart ?: "NOT_MEASURED"}")
        appendLine("Upstream Wi-Fi maintained throughout observation: ${wifiStayedValidated ?: "NOT_MEASURED"}")
        // Only hardcoded, non-sensitive reason codes supplied by the app.
        appendLine("Result code: $reasonCode")
        appendLine("Local hotspot DOES NOT grant Internet access to connected devices.")
        appendLine("No hotspot SSID or password is included.")
    }
}
