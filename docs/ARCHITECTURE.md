# WiFiBridge architecture (Phase 1)

## Scope
Single, device-agnostic Kotlin Android source tree with public APIs and no privileged or root operations. Android 10+ (API 29). No Wi-Fi sharing is claimed at Phase 1.

## Modules
- `core:model`: immutable feature/evidence models, per-method readiness plan, egress policy, privacy-safe reporting and an offline-tested fail-closed session state machine. JVM-only and testable without Android.
- `core:transport`: bounded HTTP CONNECT parser, temporary Basic proxy authentication, public-IP target restrictions. **No TCP listener/relay is started.** JVM-only; policy foundation for Phase 2.
- `core:connectivity`: public Android Wi-Fi capability reader, network observation, approved Wi-Fi egress lease, DNS and socket binding explicitly to the selected `Network`.
- `app`: minimal foreground Activity to refresh and manually share an anonymized report. No root, login, cloud, permissions prompt, background service or hotspot activation.

## Internet egress rule
No implicit/default `Socket()` or `InetAddress.getByName()` for outgoing proxy traffic. Call `WifiUpstreamMonitor.requireValidatedWifi()` and use `network.getAllByName(host)` plus `network.socketFactory.createSocket()`. Re-check the approved upstream immediately before/after connect. Exclude cellular, VPN, captive portals and unvalidated Internet. A future relay engine must close all existing sockets on Wi-Fi loss; otherwise *existing sockets could outlive policy validation*. Phase 1 does not establish a relay.

## Known limitation
Android `NetworkCapabilities.NET_CAPABILITY_VALIDATED` is a connectivity test, not a guarantee of unrestricted Internet. Wi-Fi Direct availability does not imply simultaneous upstream. LocalOnlyHotspot creates a non-routed local network. Native tethering is system-controlled. Windows system proxy will only help applications that honor it.

## Phase 2 entry criteria
1. Add manual LocalOnlyHotspot exercise with Android 10–12 location / Android 13+ nearby-Wi-Fi runtime permission handling.
2. Preserve the exact pre-hotspot Wi-Fi `Network` identity and show disconnect/validation changes.
3. Bind future listening sockets only to an explicitly identified local-only client interface, not `0.0.0.0`.
4. Implement foreground service with `connectedDevice` type where required, explicit notification, stop, cleanup and onLost/permission loss teardown.
5. Build authenticated TCP CONNECT relay with temporary credentials and a strict connection limit.
6. Validate Windows 11 browser proxy behavior. The OS-wide manual proxy may not prompt for credentials in every application.
7. Require mobile data OFF as a user action for acceptance testing; app cannot toggle it silently.
8. Test Android 17+ `ACCESS_LOCAL_NETWORK` before upgrading targetSdk to 37. Do not exploit targetSdk as a permanent bypass.
9. Track compatibility by exact model, OS build, and observed behavior; no universal success claim.
