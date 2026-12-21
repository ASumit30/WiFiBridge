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
    val reasonCode: String = "NONE",
    /** Tri-state to distinguish unknown from an actual radio or network shutdown. */
    val wifiRadioEnabledBefore: Boolean? = null,
    val wifiRadioEnabledAtStart: Boolean? = null,
    val wifiRadioEnabledAtFailure: Boolean? = null,
    val wifiNetworkVisibleAtStart: Boolean? = null,
    val wifiNetworkVisibleAtFailure: Boolean? = null,
    val defaultValidatedBefore: Boolean? = null,
    val defaultValidatedAtStart: Boolean? = null,
    val defaultValidatedAtFailure: Boolean? = null,
    val defaultCellularAtStart: Boolean? = null,
    val defaultCellularAtFailure: Boolean? = null,
    val observedSamples: Int = 0
) {
    fun redactedText(): String = buildString {
        appendLine("Local-only hotspot experiment (no Internet forwarding)")
        appendLine("Hotspot test phase: $phase")
        appendLine("Validated Wi-Fi before hotspot: ${wifiValidatedBefore ?: "NOT_MEASURED"}")
        appendLine("Validated Wi-Fi after hotspot started: ${wifiValidatedAfterStart ?: "NOT_MEASURED"}")
        appendLine("Upstream Wi-Fi maintained throughout observation: ${wifiStayedValidated ?: "NOT_MEASURED"}")
        // Only hardcoded, non-sensitive reason codes supplied by the app.
        appendLine("Wi-Fi radio enabled before hotspot: ${wifiRadioEnabledBefore ?: "NOT_MEASURED"}")
        appendLine("Wi-Fi radio enabled when hotspot started: ${wifiRadioEnabledAtStart ?: "NOT_MEASURED"}")
        appendLine("Wi-Fi network visible when hotspot started: ${wifiNetworkVisibleAtStart ?: "NOT_MEASURED"}")
        appendLine("Wi-Fi radio enabled at failure: ${wifiRadioEnabledAtFailure ?: "NOT_MEASURED"}")
        appendLine("Wi-Fi network visible at failure: ${wifiNetworkVisibleAtFailure ?: "NOT_MEASURED"}")
        appendLine("Default internet route validated before: ${defaultValidatedBefore ?: "NOT_MEASURED"}")
        appendLine("Default internet route validated at start: ${defaultValidatedAtStart ?: "NOT_MEASURED"}")
        appendLine("Default internet route validated at failure: ${defaultValidatedAtFailure ?: "NOT_MEASURED"}")
        appendLine("Default internet route cellular at start: ${defaultCellularAtStart ?: "NOT_MEASURED"}")
        appendLine("Default internet route cellular at failure: ${defaultCellularAtFailure ?: "NOT_MEASURED"}")
        appendLine("Number of observation samples: $observedSamples")
        appendLine("Result code: $reasonCode")
        appendLine("Local hotspot DOES NOT grant Internet access to connected devices.")
        appendLine("No hotspot SSID or password is included.")
    }
}
