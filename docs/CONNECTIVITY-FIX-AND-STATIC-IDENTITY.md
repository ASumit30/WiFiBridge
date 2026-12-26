# WiFiBridge 0.3.2 — Internet connectivity and custom identity

## Read this first: “Connected, no internet” on Windows

On Android's public `LocalOnlyHotspot`, Windows correctly joins a local wireless network **without native IP routing/NAT**. The Windows indicator does not establish whether HTTPS traffic succeeds through our *separate* HTTP CONNECT proxy. Windows Network Connectivity Status Indicator (NCSI) has its own DNS and HTTP probes, which do not necessarily work with an authenticated HTTPS-only proxy.

**Do not attempt to fake Windows' Internet indicator, bypass the OS test or silently use mobile data.** Our goal is *real, demonstrable HTTPS browsing*, not a green badge. Native system-wide Internet for all Windows applications remains unsupported on this build.

### Windows 11 end-to-end acceptance test
1. On the Redmi (Android 14), disable mobile data. Confirm the phone can open HTTPS websites over its upstream Wi-Fi.
2. Start the WiFiBridge local hotspot. Connect the laptop to the generated SSID using QR pairing or its temporary password.
3. Windows may say **No internet**. That is normal at this stage.
4. Run `ipconfig` in Windows Terminal. Locate the **Default Gateway** for the Wi-Fi network connected to WiFiBridge, not the original router. Do not post private addresses publicly.
5. Enter the exact Default Gateway in the WiFiBridge HTTPS Proxy section; it must appear in **eligible local IPs**.
6. Tap **Start HTTPS proxy**. The app must show `PROXY_LISTENING_WIFI_ONLY` with port **18888**.
7. On Windows: **Settings → Network & internet → Proxy → Manual proxy setup → Use a proxy server**. Enter that gateway IP and port `18888`, then Save.
8. Open Edge or Chrome and load `https://example.com`. If prompted for proxy authentication, tap **Reveal private proxy sign-in** in WiFiBridge. This password is **not** the hotspot Wi-Fi password.
9. As a more deterministic test, Windows Terminal can use:
   ```powershell
   curl.exe -I --proxy http://<HOTSPOT_GATEWAY>:18888 --proxy-user wfb https://example.com
   ```
   Replace `<HOTSPOT_GATEWAY>` with the value from `ipconfig`. Curl requests the proxy password interactively; do not type the secret directly into a shell command.
10. Observe **Authenticated HTTPS tunnels** and **TCP payload relayed** counters on the phone. A successful HTTPS page and nonzero bytes establish an Internet-relay result. A positive tunnel count alone does not guarantee a working webpage.
11. Press Home on Android to check continuity. Stop the proxy when finished. **Turn Windows manual proxy OFF** before disconnecting.

If the proxy status is not `LISTENING`, capture only the reason code. If tunnel count stays zero, investigate the Windows proxy settings, gateway IP and browser auth. If tunnels appear but no webpage loads, investigate upstream Wi-Fi DNS, remote TCP/TLS, and proxy stream lifecycle. Never export proxy passwords or browsing destinations.

## Static network name + password — platform restrictions

### Android 16 builds with public API 36.1 custom-SSID support
- Android's public `WifiManager.startLocalOnlyHotspotWithConfiguration()` is available from API 36. A **public SSID setter** (`SoftApConfiguration.Builder.setWifiSsid`) was added in API 36.1. WiFiBridge enables this feature only if that public setter is present. It intentionally does not use hidden/system-only setters.
- Enter custom SSID (1–32 UTF-8 bytes) and WPA2 password (8–63 printable ASCII characters), then choose **Save & use fixed network identity**.
- An Android Keystore AES/GCM key encrypts the opt-in saved identity locally. It is neither uploaded nor added to any diagnostic report.
- Restart the local hotspot for changes to take effect. Actual support can vary by OEM and must be tested; an API call can fail on unsupported combinations.
- Choose **Use Android-generated credentials** or **Erase saved Wi-Fi identity** at any time.

### Devices without the public custom-SSID setter (including Redmi Android 14)
- The public LocalOnlyHotspot API cannot request a custom SSID/password. Merely presenting a form would be misleading.
- QR pairing remains available for the generated credentials. Android 36.0 builds without the public SSID setter also use Android-generated credentials.
- The **Open system hotspot settings** shortcut opens a different manufacturer-provided tethering mode where a persistent SSID/password may be available. **It may disconnect upstream Wi-Fi and is not controlled by WiFiBridge**. Test on device, without assuming this mode can retransmit Wi-Fi.
- No root, private/hidden APIs, device-owner privileges, undocumented workarounds, Windows companion apps or cellular fallback.

## Known limitations
- This build implements **HTTPS CONNECT for proxy-aware TCP/443 only**. Not a transparent repeater, NAT, all apps, QUIC/UDP or full Windows system Internet status.
- Windows 11 browser proxy authentication behavior may vary. Use the interactive `curl.exe` test to diagnose, then troubleshoot browser settings separately.
- No physical proof of Windows HTTPS success has yet been supplied. Compiling this APK does **not** prove Internet works.
- No secret credentials appear in reports or notifications.

Official docs:
- https://developer.android.com/reference/android/net/wifi/WifiManager
- https://developer.android.com/sdk/api_diff/36/changes/android.net.wifi.WifiManager
- https://learn.microsoft.com/en-us/windows-server/networking/ncsi/ncsi-overview
