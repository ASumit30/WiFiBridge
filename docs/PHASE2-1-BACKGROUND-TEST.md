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
