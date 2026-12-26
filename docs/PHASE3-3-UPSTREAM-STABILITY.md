# Phase 3.3 — Upstream Wi-Fi stability and password-only feasibility

## Real device observation
- Redmi Note 12 Pro 5G, Android 14; user reports intermittent upstream router Wi-Fi disconnect after starting the LocalOnlyHotspot.
- Prior testing showed the Windows 11 laptop can associate locally, and a previous build preserved validated upstream Wi-Fi and survived pressing Home, but this does not prove sustained firmware concurrency or proxy Internet success.
- Two distinct failure causes are possible: Android/firmware really stops Wi-Fi STA, or WiFiBridge stops its LocalOnlyHotspot reservation on a **single transient failed validation sample**. The existing app source definitively did the latter.

## Software fix in 0.3.3
- New pure Kotlin `UpstreamTransitionPolicy` tolerates up to **8 seconds of continuous Wi-Fi validation instability** before closing the LOCAL-ONLY hotspot. If Wi-Fi revalidates, the local hotspot remains in place, preserving Windows association.
- VPN detection or unexpected cellular default route is a **hard failure**: immediate close, without grace.
- The **HTTPS proxy has NO recovery grace**: stop its listening socket and existing tunnels immediately when the selected Wi-Fi Network or its safe validation/default route is unavailable. Never route traffic through cellular; never claim internet access from a mere listener.
- Exported diagnostics can reveal `UPSTREAM_REVALIDATING_HOTSPOT_HELD` during the grace window. The report retains `wifiStayedValidated=false` if any loss was observed, even if validation later returns.
- Unit tests cover transient loss/recovery, sustained loss, VPN/cellular hard failures, and reset.
- WiFiBridge does not toggle Wi-Fi ON/OFF or change the phone's network routing. If firmware physically disables Wi-Fi STA when SoftAP starts, this patch cannot override it with standard SDK permissions.

## True password-only internet versus proxy
**Desired:** On Android press On; on Windows enter hotspot password; all Internet works automatically with no Windows application or proxy setup.

This is possible **only if Android's native SYSTEM tethering mode actually shares the existing upstream Wi-Fi** on that device/firmware combination. Standard public `LocalOnlyHotspot` is intentionally local-only and does **not** NAT/route Internet traffic. The standard Android tethering control is privileged or user-operated. WiFiBridge cannot silently change Windows proxy settings or force Internet tethering through Android 14 public APIs.

The dashboard now prioritizes **Password-only sharing → Open Android hotspot settings**. It closes the current LocalOnlyHotspot first to avoid conflicting AP sessions. To test:
1. Keep the phone connected to router Wi-Fi, switch off mobile data.
2. Open system hotspot settings, choose a custom SSID/password where Android allows.
3. If the device offers `Share Wi-Fi connection` / `Wi-Fi sharing` / concurrent tethering, enable that user-facing option.
4. Enable the system hotspot, check the phone remains connected to its router Wi-Fi AND can open an HTTPS page.
5. Connect Windows to the chosen system-hotspot name and password, open an HTTPS page on Windows.
6. If enabling system hotspot disconnects router Wi-Fi, stop it. No ordinary application permission can guarantee upstream preservation on this firmware.

For the *experimental* WiFiBridge LocalOnlyHotspot, Windows browser Internet may work only after manual HTTP proxy configuration and successful authenticated CONNECT; Windows NCSI may still show `No internet`. This is not general tethering.

## Acceptance
- GitHub Actions JVM and Android compilation must pass.
- Local-only mode: test with mobile data OFF; open/stop repeatedly; inspect `wifiRadioEnabledAtFailure`, `wifiNetworkVisibleAtFailure`, validation/default-route flags. Compare the prior version's disconnect frequency.
- Verify Home does not stop hotspot, Stop does, and upstream loss closes proxy immediately.
- Native SYSTEM tethering: real HTTPS on Windows **without Windows proxy setting** and with the phone still receiving its existing router Wi-Fi. Record success only if physically verified.
- Repeat on Moto G84 remotely after the Redmi baseline. Do not assume the OEMs share firmware behavior.
- Do not export Wi-Fi passwords, QR contents, public/internal addresses, client IPs, or URLs.

## Official platform references
- Android WifiManager LocalOnlyHotspot: https://developer.android.com/reference/android/net/wifi/WifiManager
- Android TetheringManager (entitlement/privileges): https://developer.android.com/reference/android/net/TetheringManager
- Windows proxy autodiscovery uses network DHCP/DNS: https://learn.microsoft.com/en-us/windows/win32/winhttp/winhttp-autoproxy-support
