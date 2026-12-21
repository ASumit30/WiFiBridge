# WiFiBridge Phase 2.2 — QR pairing without retyping credentials

## Evidence from Redmi / Windows 11 (21 December 2026)
- Xiaomi Redmi Note 12 Pro 5G, Android 14 / API 34: local hotspot active, router Wi-Fi validated, Windows 11 connected locally, and hotspot remained active after pressing Home.
- Windows correctly reports **No internet** because there is no HTTP proxy or routing implementation yet.
- The stock Android 14 public LocalOnlyHotspot method generates SSID and password for each new session, so Windows cannot reuse its previous Wi-Fi profile when the credentials change.

## Why not a fixed SSID and password on Android 14?
The public Android API startLocalOnlyHotspotWithConfiguration(SoftApConfiguration, Executor, Callback), which can request a specified configuration, was added in API 36 (Android 16). This phone runs API 34 (Android 14). Avoid hidden-API reflection, root-only privileges, or altering the system hotspot to evade platform restrictions.

Official reference: https://developer.android.com/reference/android/net/wifi/WifiManager#startLocalOnlyHotspotWithConfiguration(android.net.wifi.SoftApConfiguration,%20java.util.concurrent.Executor,%20android.net.wifi.WifiManager.LocalOnlyHotspotCallback)

## How to connect from Windows 11
1. Start WiFiBridge's local hotspot and keep it running.
2. Tap **Show pairing QR code** in WiFiBridge.
3. On the Windows laptop open the built-in **Camera** app. Switch it to **barcode/QR mode**.
4. Point the laptop camera at the QR shown on the phone, open the detected link, and approve adding/connecting to the network in Windows Settings.
5. The laptop should connect locally with **No internet**. This is expected until the network relay is implemented.
6. Tap **Hide pairing QR code** or press Home; the QR disappears, while the foreground service holds the hotspot until Stop.

Windows 11 QR documentation: https://support.microsoft.com/en-us/windows/experience/connectivity-networking/connect-to-a-wi-fi-network-in-windows

If QR scanning is not supported by the Windows Camera version or the laptop has no camera, tap **Show password (manual fallback)**.

## Privacy and security
- QR generation is fully on-device and offline using ZXing core (Apache 2.0).
- The QR contains the **temporary Wi-Fi SSID and passphrase**, so treat it as a secret: anyone who scans it nearby may connect to the current hotspot.
- QR and password are hidden by default. Screenshot capture is blocked with Android FLAG_SECURE while either is revealed.
- Screenshot protection is cleared only after QR and password are removed from the app's view.
- Neither password nor QR is copied to clipboard, stored on disk, logged, added to exported reports, transmitted to a server, or persisted across sessions.
- The app continues to fail closed on Wi-Fi loss, VPN or unsafe default route.
- Custom persistent credentials on Android 16+ require separate platform-capability and physical compatibility testing.

## Acceptance tests
- Same transient credentials are encoded in a Wi-Fi-format QR using standard escaping.
- Windows 11 Camera scans phone's QR and connects locally without manual password entry.
- Android Home preserves the local hotspot, but hides QR/password.
- Stop closes hotspot and invalidates the displayed credentials.
- Report export never includes hotspot credentials.
- QR mode causes Android screenshot protection; redacted diagnostics remain screenshotable when no credentials are shown.

No Internet forwarding is part of Phase 2.2.
