package org.wifibridge.model

/** A manufacturer claim or Android API flag is not an actual connection test. */
enum class Evidence { REPORTED_YES, REPORTED_NO, NOT_EXPOSED, QUERY_FAILED }

enum class SharingMode { NATIVE_SYSTEM, HOTSPOT_PROXY, WIFI_DIRECT_PROXY, USB_ASSISTED }
enum class Readiness { USER_CHECK_REQUIRED, EXPERIMENTAL, NOT_AVAILABLE }

data class DeviceCapabilities(
    val manufacturer: String,
    val model: String,
    val androidApi: Int,
    val androidRelease: String,
    val wifiEnabled: Boolean,
    val staApConcurrency: Evidence,
    val wifiDirectFeature: Boolean
)

data class NetworkObservation(
    val wifiNetworkVisible: Boolean,
    val validatedWifiVisible: Boolean,
    val vpnDetected: Boolean,
    val cellularNetworkVisible: Boolean,
    // Default network describes *this app's* system-selected route, not all Wi-Fi.
    val defaultNetworkPresent: Boolean? = null,
    val defaultNetworkWifi: Boolean? = null,
    val defaultNetworkValidated: Boolean? = null,
    val defaultNetworkCellular: Boolean? = null
)

data class ModeAssessment(
    val mode: SharingMode,
    val readiness: Readiness,
    val reason: String
)

object SharingModePlanner {
    fun assess(device: DeviceCapabilities): List<ModeAssessment> = listOf(
        ModeAssessment(
            SharingMode.NATIVE_SYSTEM, Readiness.USER_CHECK_REQUIRED,
            "System tethering is user-controlled; device support and Wi-Fi upstream sharing are unverified."
        ),
        ModeAssessment(
            SharingMode.HOTSPOT_PROXY,
            if (device.staApConcurrency == Evidence.REPORTED_NO) Readiness.NOT_AVAILABLE
            else Readiness.EXPERIMENTAL,
            when (device.staApConcurrency) {
                Evidence.REPORTED_YES -> "STA/AP concurrency reported; real hotspot and upstream tests still required."
                Evidence.REPORTED_NO -> "Android reports STA/AP concurrency unsupported."
                Evidence.NOT_EXPOSED -> "Android version does not expose this concurrency flag."
                Evidence.QUERY_FAILED -> "Concurrency query failed; not enough evidence."
            }
        ),
        ModeAssessment(
            SharingMode.WIFI_DIRECT_PROXY,
            if (device.wifiDirectFeature) Readiness.EXPERIMENTAL else Readiness.NOT_AVAILABLE,
            if (device.wifiDirectFeature) "Wi-Fi Direct feature reported; concurrent upstream operation unverified."
            else "Wi-Fi Direct feature not reported."
        ),
        ModeAssessment(
            SharingMode.USB_ASSISTED, Readiness.USER_CHECK_REQUIRED,
            "USB may provide a client link, but stock Android cannot be assumed to share Wi-Fi upstream."
        )
    )
}
