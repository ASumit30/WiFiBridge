package org.wifibridge.connectivity

import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.SoftApConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.wifibridge.model.HotspotPhase
import org.wifibridge.model.HotspotIdentity
import org.wifibridge.model.LocalHotspotReport
import org.wifibridge.model.NetworkObservation
import org.wifibridge.model.UpstreamDropReason

/** On-screen only: these secrets are NEVER added to the exported report. */
data class HotspotConnectionDetails(val ssid: String, val passphrase: String)

/**
 * User-controlled LocalOnlyHotspot experiment, now owned by a foreground Service.
 *
 * This does NOT activate system Internet tethering or relay packets. All
 * callbacks are posted to the main thread. On stop, the reservation is closed.
 * An epoch invalidates callbacks arriving after a stop or a new attempt.
 */
class LocalHotspotExperiment(
    context: Context,
    private val observe: () -> NetworkObservation,
    private val onChanged: () -> Unit
) {
    private val appContext = context.applicationContext
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val main = Handler(Looper.getMainLooper())
    private var epoch = 0
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    var report: LocalHotspotReport = LocalHotspotReport()
        private set

    var details: HotspotConnectionDetails? = null
        private set

    val runningOrStarting: Boolean
        get() = report.phase == HotspotPhase.ACTIVE || report.phase == HotspotPhase.STARTING

    fun start(custom: HotspotIdentity? = null) {
        if (runningOrStarting) return
        if (custom != null && (Build.VERSION.SDK_INT < 36 || !custom.isValid())) {
            report = LocalHotspotReport(
                HotspotPhase.FAILED, reasonCode = if (Build.VERSION.SDK_INT < 36)
                    "CUSTOM_HOTSPOT_REQUIRES_ANDROID_16" else "INVALID_CUSTOM_HOTSPOT_IDENTITY"
            )
            onChanged()
            return
        }
        val before = observe()
        val radioBefore = readWifiRadioEnabled()
        details = null
        if (before.vpnDetected) {
            report = LocalHotspotReport(HotspotPhase.FAILED, before.validatedWifiVisible, reasonCode = "VPN_DETECTED", wifiRadioEnabledBefore = radioBefore)
            onChanged()
            return
        }
        if (!before.validatedWifiVisible) {
            report = LocalHotspotReport(HotspotPhase.FAILED, false, reasonCode = "NO_VALIDATED_WIFI_UPSTREAM", wifiRadioEnabledBefore = radioBefore)
            onChanged()
            return
        }
        if (before.defaultNetworkCellular == true) {
            report = LocalHotspotReport(
                HotspotPhase.FAILED, before.validatedWifiVisible,
                reasonCode = "CELLULAR_DEFAULT_ROUTE_REJECTED",
                wifiRadioEnabledBefore = radioBefore,
                defaultValidatedBefore = before.defaultNetworkValidated
            )
            onChanged()
            return
        }
        val attempt = ++epoch
        report = LocalHotspotReport(
            HotspotPhase.STARTING, wifiValidatedBefore = true,
            reasonCode = "WAITING_FOR_ANDROID", wifiRadioEnabledBefore = radioBefore,
            defaultValidatedBefore = before.defaultNetworkValidated
        )
        onChanged()
        try {
            val callback = object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(newReservation: WifiManager.LocalOnlyHotspotReservation) {
                    if (epoch != attempt || report.phase != HotspotPhase.STARTING) {
                        safeClose(newReservation)
                        return
                    }
                    reservation = newReservation
                    details = getDetails(newReservation)
                    val network = observe()
                    report = report.copy(
                        phase = HotspotPhase.ACTIVE,
                        wifiValidatedAfterStart = network.validatedWifiVisible,
                        wifiStayedValidated = network.validatedWifiVisible,
                        wifiRadioEnabledAtStart = readWifiRadioEnabled(),
                        wifiNetworkVisibleAtStart = network.wifiNetworkVisible,
                        defaultValidatedAtStart = network.defaultNetworkValidated,
                        defaultCellularAtStart = network.defaultNetworkCellular,
                        observedSamples = 1,
                        reasonCode = if (network.validatedWifiVisible) "HOTSPOT_STARTED_UPSTREAM_PRESENT"
                            else "HOTSPOT_STARTED_UPSTREAM_NOT_VALIDATED"
                    )
                    onChanged()
                    // Allow Android connectivity callbacks to settle before classifying.
                    main.postDelayed({
                        if (epoch == attempt && report.phase == HotspotPhase.ACTIVE) refreshObservation()
                    }, 1500L)
                }

                override fun onStopped() {
                    if (epoch != attempt) return
                    reservation = null
                    details = null
                    report = report.copy(phase = HotspotPhase.STOPPED, reasonCode = "ANDROID_STOPPED_HOTSPOT")
                    onChanged()
                }

                override fun onFailed(reason: Int) {
                    if (epoch != attempt) return
                    reservation = null
                    details = null
                    report = report.copy(phase = HotspotPhase.FAILED, reasonCode = failureCode(reason))
                    onChanged()
                }
            }
            if (custom != null && Build.VERSION.SDK_INT >= 36) {
                val config = SoftApConfiguration.Builder()
                    .setSsid(custom.ssid)
                    .setPassphrase(custom.passphrase, SoftApConfiguration.SECURITY_TYPE_WPA2_PSK)
                    .build()
                wifi.startLocalOnlyHotspotWithConfiguration(config, appContext.mainExecutor, callback)
            } else {
                wifi.startLocalOnlyHotspot(callback, main)
            }
        } catch (_: IllegalArgumentException) {
            fail(attempt, "CUSTOM_HOTSPOT_CONFIG_REJECTED")
        } catch (_: SecurityException) {
            fail(attempt, "PERMISSION_OR_SYSTEM_RESTRICTION")
        } catch (_: UnsupportedOperationException) {
            fail(attempt, "HOTSPOT_API_UNSUPPORTED")
        } catch (_: RuntimeException) {
            fail(attempt, "HOTSPOT_START_RUNTIME_ERROR")
        }
    }

    fun refreshObservation() {
        if (report.phase != HotspotPhase.ACTIVE) return
        val network = observe()
        val radioEnabled = readWifiRadioEnabled()
        report = report.copy(observedSamples = report.observedSamples + 1)
        if (network.vpnDetected) {
            report = report.copy(
                wifiRadioEnabledAtFailure = radioEnabled,
                wifiNetworkVisibleAtFailure = network.wifiNetworkVisible,
                defaultValidatedAtFailure = network.defaultNetworkValidated,
                defaultCellularAtFailure = network.defaultNetworkCellular
            )
            stop("VPN_DETECTED_AUTO_STOP")
            return
        }
        if (!network.validatedWifiVisible ||
            network.defaultNetworkCellular == true ||
            network.defaultNetworkPresent == false ||
            network.defaultNetworkValidated == false
        ) {
            // This deliberately does NOT keep the hotspot running and does
            // NOT enable cellular fallback. We record the failing condition
            // before closing the reservation so users can distinguish an
            // Android radio transition from a router or validation failure.
            val code = UpstreamDropReason.classify(radioEnabled, network)
            report = report.copy(
                wifiStayedValidated = false,
                wifiRadioEnabledAtFailure = radioEnabled,
                wifiNetworkVisibleAtFailure = network.wifiNetworkVisible,
                defaultValidatedAtFailure = network.defaultNetworkValidated,
                defaultCellularAtFailure = network.defaultNetworkCellular
            )
            stop(code)
            return
        }
        report = report.copy(
            wifiValidatedAfterStart = true,
            wifiStayedValidated = report.wifiStayedValidated != false,
            reasonCode = "HOTSPOT_RUNNING_WIFI_VALIDATED"
        )
        onChanged()
    }

    /** We never ask Android to enable or disable Wi-Fi; read-only evidence. */
    private fun readWifiRadioEnabled(): Boolean? = try {
        wifi.isWifiEnabled
    } catch (_: SecurityException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    /** Stop also invalidates a pending Android start callback. */
    fun stop(reasonCode: String = "USER_STOPPED") {
        if (!runningOrStarting) return
        ++epoch
        val old = reservation
        reservation = null
        details = null
        report = report.copy(phase = HotspotPhase.STOPPED, reasonCode = reasonCode)
        safeClose(old)
        onChanged()
    }

    private fun fail(attempt: Int, code: String) {
        if (epoch != attempt) return
        ++epoch
        details = null
        report = report.copy(phase = HotspotPhase.FAILED, reasonCode = code)
        onChanged()
    }

    private fun failureCode(reason: Int): String = when (reason) {
        WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> "NO_AVAILABLE_CHANNEL"
        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> "INCOMPATIBLE_HOTSPOT_MODE"
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> "TETHERING_DISALLOWED"
        WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC -> "ANDROID_HOTSPOT_FAILURE"
        else -> "UNKNOWN_HOTSPOT_FAILURE"
    }

    @Suppress("DEPRECATION")
    private fun getDetails(r: WifiManager.LocalOnlyHotspotReservation): HotspotConnectionDetails? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val config = r.softApConfiguration
                HotspotConnectionDetails(config.ssid ?: "(not available)", config.passphrase ?: "(not available)")
            } else {
                val config = r.wifiConfiguration ?: return null
                HotspotConnectionDetails(config.SSID ?: "(not available)", config.preSharedKey ?: "(not available)")
            }
        } catch (_: RuntimeException) { null }
    }

    private fun safeClose(r: WifiManager.LocalOnlyHotspotReservation?) {
        try { r?.close() } catch (_: RuntimeException) { }
    }
}
