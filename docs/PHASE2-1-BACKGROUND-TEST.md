# WiFiBridge Phase 2.1: foreground-service / Home-button test

## Already verified on Redmi Note 12 Pro 5G
- Android 14 (API 34), hardware reports STA/AP concurrency.
- LocalOnlyHotspot starts and upstream Wi-Fi remains validated during observation.
- Windows 11 successfully associates to the temporary hotspot.
- Windows reports **Connected, no internet**, expected because the app has no forwarding proxy.
- The Phase 2.0 build disconnects on Home because MainActivity.onStop() closes the reservation.

## What changed in Phase 2.1
The explicit user-initiated **connectedDevice foreground service** holds the LocalOnlyHotspot reservation and Wi-Fi monitor. The Activity binds to the running service for status, but pressing Home only unbinds the Activity.

The notification has an explicit **Stop** action. A watchdog checks upstream state every 2.5 seconds. VPN detection or loss of validated Wi-Fi closes the hotspot. Swiping the app away from Recents also stops the hotspot. The service is START_NOT_STICKY: no automatic restart or boot receiver.

Android 14+ requires FOREGROUND_SERVICE_CONNECTED_DEVICE; CHANGE_WIFI_STATE satisfies the connected-device prerequisite. POST_NOTIFICATIONS is not required to launch an FGS, though notification visibility can be limited when app notifications are disabled. See [Android docs](https://developer.android.com/develop/background-work/services/fgs/service-types).

## How to test
1. **Uninstall old cloud-built debug APK if Android says signatures differ.** Stable signing remains Issue #3.
2. Disable mobile data. Connect the phone to a valid Wi-Fi upstream.
3. Open Phase 2.1; press **Start local hotspot test** and grant Nearby Wi-Fi devices if prompted.
4. Keep the WiFiBridge foreground service notification available. Note the new temporary hotspot credentials privately; **do not send screenshots containing passwords**.
5. Connect Windows 11 to the displayed hotspot. Expect **Connected, no internet**.
6. Press **Home** on Android, leaving WiFiBridge in the background.
7. Verify Windows 11 remains locally connected for 30 seconds; then lock the phone and check again.
8. Return to WiFiBridge. Confirm ACTIVE and validated Wi-Fi upstream remain true.
9. Press **Stop hotspot test** (or Stop from notification). Confirm Windows disconnects and the service notification disappears.
10. Repeat with upstream Wi-Fi disconnected (mobile data OFF); confirm it stops without cellular fallback.
11. Repeat with VPN enabled, if available; confirm it stops the hotspot.

## Acceptance evidence
Report device model / Android version, ACTIVE status and upstream result, whether Windows connects, Home persistence, Stop teardown, and failure reason codes. Export must contain no SSIDs, hotspot passwords or network addresses.

## Limitations
This is still **local networking only**, not an Internet repeater. OEM restrictions can stop the hotspot despite foreground service. Background operation improves lifetime but cannot guarantee survival against Android process termination, battery policy or firmware restrictions.


## Unexpected upstream Wi-Fi loss — Android 14 Redmi observation (21 Dec 2026)
Tester reported the **phone itself** showing Google's offline state after enabling the v0.2.1 local-only hotspot. This is a regression/compatibility concern, **not** proof that the app explicitly disabled the radio or that Wi-Fi-to-Wi-Fi forwarding works. Google offline alone cannot distinguish a disabled Wi-Fi radio from a lost router association or lost validation. Never claim a hardware limitation from that screenshot alone.

A follow-up diagnostic build distinguishes:
- `WIFI_RADIO_DISABLED_DURING_HOTSPOT`: Android reports Wi-Fi radio disabled while local hotspot is active.
- `UPSTREAM_WIFI_NETWORK_DISCONNECTED`: radio is still enabled, but Android reports no Wi-Fi Network.
- `UPSTREAM_WIFI_PRESENT_BUT_UNVALIDATED`: a Wi-Fi Network remains visible but fails Android's Internet validation.
- `VPN_DETECTED_AUTO_STOP`: VPN detected; service terminates to avoid bypass.
- `UPSTREAM_WIFI_VALIDATED`: network still present and validated during the recorded sample.

It also records read-only Wi-Fi radio state before startup, at hotspot start, at failure, Wi-Fi network presence, and the number of samples. When validation is lost it stops the experiment; it never uses cellular as a fallback. No network identifiers, packet content, credentials or GPS are included in exported results.

### Targeted recovery check
1. Disable mobile data; confirm the phone itself loads a webpage over the original router Wi-Fi before starting.
2. Start the diagnostic hotspot, watch whether the **Wi-Fi toggle** stays on and whether the original router reports Connected in Android settings (without sharing any SSIDs publicly).
3. If the phone goes offline, press Stop in the persistent notification; confirm whether normal router Wi-Fi returns without rebooting.
4. Return to WiFiBridge and use **Share redacted report** only. Do not share any credential-bearing screenshots.
5. If the earlier v0.2.0 build consistently retains validated Wi-Fi while v0.2.1 does not under the same router and location, treat it as a software regression, not an OEM limitation.
6. Do not proceed to an Internet relay until the hotspot is stable and the phone's upstream Wi-Fi is independently verified.

The classification is observational: it indicates **what Android reported**, not why the radio or connection changed.
