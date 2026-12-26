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
        val api = SoftApConfiguration.Builder::class.java
        api.getMethod("setWifiSsid", WifiSsid::class.java)
        api.getMethod("setPassphrase", String::class.java, Int::class.javaPrimitiveType)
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
        // Both setters are public as of Android API 36.1. Reflect public
        // methods only, without ever invoking the hidden system APIs.
        val passwordSetter = SoftApConfiguration.Builder::class.java
            .getMethod("setPassphrase", String::class.java, Int::class.javaPrimitiveType)
        passwordSetter.invoke(builder, identity.passphrase, SoftApConfiguration.SECURITY_TYPE_WPA2_PSK)
        return builder.build()
    }
}
