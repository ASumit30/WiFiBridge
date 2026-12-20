package org.wifibridge.model

/**
 * Policy gate for creating an outbound socket. Must be re-checked immediately
 * before and after connect. Being on a Wi-Fi transport does not prove the
 * connection is a real router uplink; Android validation is required as well.
 */
data class UpstreamFlags(
    val hasWifiTransport: Boolean,
    val hasCellularTransport: Boolean,
    val hasVpnTransport: Boolean,
    val hasInternetCapability: Boolean,
    val isValidated: Boolean,
    val isCaptivePortal: Boolean,
    val anyVpnDetected: Boolean
)

object WifiEgressPolicy {
    fun isAllowed(flags: UpstreamFlags): Boolean =
        flags.hasWifiTransport &&
        !flags.hasCellularTransport &&
        !flags.hasVpnTransport &&
        flags.hasInternetCapability &&
        flags.isValidated &&
        !flags.isCaptivePortal &&
        !flags.anyVpnDetected
}
