package org.wifibridge.connectivity

import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiSsid
import android.os.Build
import org.wifibridge.model.HotspotIdentity

/**
 * Guard the Android 36.1 PUBLIC SSID setter explicitly.
 *
 * Android 36.0 exposes a public custom LocalOnlyHotspot overload but its
 * public SoftApConfiguration.Builder does not yet expose an SSID setter.
 * We use reflection ONLY to call setWifiSsid if it is a public method on the
 * running OS. Hidden/system-only setSsid is deliberately never invoked.
 */
object LocalHotspotCustomization {
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 36 && try {
        SoftApConfiguration.Builder::class.java
            .getMethod("setWifiSsid", WifiSsid::class.java)
        true
    } catch (_: NoSuchMethodException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun build(identity: HotspotIdentity): SoftApConfiguration {
        require(identity.isValid()) { "Invalid custom hotspot identity" }
        check(isSupported()) { "Public custom SSID API not available on this Android version" }
        val builder = SoftApConfiguration.Builder()
        val setter = SoftApConfiguration.Builder::class.java
            .getMethod("setWifiSsid", WifiSsid::class.java)
        setter.invoke(builder, WifiSsid.fromBytes(identity.ssid.toByteArray(Charsets.UTF_8)))
        return builder
            .setPassphrase(identity.passphrase, SoftApConfiguration.SECURITY_TYPE_WPA2_PSK)
            .build()
    }
}
