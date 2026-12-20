# Phase 2 LocalOnlyHotspot test — no Internet forwarding

## Scope
Android's `startLocalOnlyHotspot` creates a local Wi-Fi network but does not provide Internet access to the laptop. This test only observes whether the upstream validated Wi-Fi remains connected while the temporary hotspot is active.

## Steps (Redmi and Motorola)
1. **Uninstall any previously installed WiFiBridge Phase 1 debug APK** before installing Phase 2. Cloud-built debug APKs currently use different ephemeral signing certificates, so Android will reject an in-place update.\n2. Connect the Android phone to a Wi-Fi router with Internet access.
3. Disable **mobile data** manually. Do not disable the SIM itself; cellular network visibility alone does not prove mobile Internet usage.
4. Open WiFiBridge Phase 2 Lab and select **Refresh compatibility report**.
5. Press **Start local hotspot test**. Grant the narrowly-scoped runtime permission when prompted.
6. Wait for a status of `ACTIVE` or `FAILED`; check `Validated Wi-Fi after hotspot started`.
7. To test that the access point is visible, keep the app open in the foreground and connect the Windows 11 laptop to the displayed hotspot name using its temporary password. Windows may correctly show **No Internet** — that is expected in Phase 2.
8. Press **Stop hotspot test**. Confirm the hotspot disappears from the laptop's network list, then select **Share redacted report** and send only the exported text.

## Android permissions
- Android 13+ (API 33+): **Nearby Wi-Fi devices**, requested only when the user starts the test.
- Android 10–12 (API 29–32): **Precise location** is required by the platform's hotspot API. The app does not obtain GPS coordinates or save location data. Android Location Services may need to be enabled for older versions.
- **Change Wi-Fi state** is a standard manifest permission for this operation.
- The application never requests root privileges or modifies system tethering settings.

## Security and cleanup
- Only the screen shows the temporary hotspot SSID and password, and only while the experiment is active. Never send a screenshot containing credentials.
- The exported report contains only platform/device type and boolean status, not Wi-Fi names, passwords, network addresses or traffic.
- The app closes the hotspot reservation when Stop is pressed or when the app leaves the foreground. Closing the app, rotating the phone, switching apps, or opening the Share sheet may end the test.
- On Wi-Fi loss or VPN detection while active, the experiment stops automatically.
- `STA/AP concurrency reported YES` is advisory; it does not prove upstream preservation.
- If the Android system denies the local-only hotspot, the app displays a failure code rather than attempting a privileged workaround.

## Redmi initial Phase 1 observation
One on-device report for Xiaomi model `22101316I`, Android 14 / API 34, shows validated Wi-Fi present, STA/AP concurrency `REPORTED_YES`, Wi-Fi Direct feature present, and no VPN. This is **not a hotspot test**.

## Acceptance criteria
- Android APK compiles and tests pass.
- First explicit activation returns `ACTIVE` with a local connection link, or a documented `FAILED` code.
- User can stop and app automatically closes reservation when backgrounded.
- Wi-Fi validation before and after activation is reported.
- No credentials or identifiers leave the app via report export.

