package org.wifibridge.connectivity

import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import org.wifibridge.model.DeviceCapabilities
import org.wifibridge.model.Evidence

/** Only queries public Android APIs. Does not ask for passwords or location. */
class AndroidCapabilityReader(context: Context) {
    private val appContext = context.applicationContext
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun snapshot(): DeviceCapabilities {
        val concurrency = if (Build.VERSION.SDK_INT < 30) Evidence.NOT_EXPOSED else {
            try {
                if (wifi.isStaApConcurrencySupported) Evidence.REPORTED_YES
                else Evidence.REPORTED_NO
            } catch (_: SecurityException) {
                Evidence.QUERY_FAILED
            } catch (_: RuntimeException) {
                Evidence.QUERY_FAILED
            }
        }
        val wifiEnabled = try { wifi.isWifiEnabled } catch (_: SecurityException) { false }
        return DeviceCapabilities(
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            androidApi = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            wifiEnabled = wifiEnabled,
            staApConcurrency = concurrency,
            wifiDirectFeature = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)
        )
    }
}
