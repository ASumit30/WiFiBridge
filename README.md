# WiFiBridge — Android 10+ Wi-Fi networking research app

**Status:** Redmi Note 12 Pro 5G (Android 14) has physically maintained its Wi-Fi upstream while Windows 11 connected to the Android LocalOnlyHotspot, and the connection survived pressing Home. Phase 3 adds a **new authenticated HTTPS CONNECT proxy prototype** that compiles and passes JVM tests, but has **not yet been tested for real Internet access on Windows**. No system-wide NAT, transparent tethering or universal application support.

WiFiBridge aims to help compatible Android phones share their existing Wi-Fi Internet connection with a laptop, without root and without a laptop companion app. Android OEM/firmware restrictions mean universal support cannot be guaranteed.

## v0.3.3 — Wi-Fi transition stability and password-only route
- Addresses a confirmed app-side reliability bug: earlier versions closed the local hotspot on the first missed Wi-Fi validation sample.
- Holds only the **local connection** for up to 8 seconds during temporary validation loss; VPN/cellular routing hard failures stop immediately. HTTPS proxy egress fails closed **immediately** when the approved Wi-Fi route is unavailable.
- Adds a prominent **Open Android hotspot settings** route for native system tethering, the only practical password-only Windows connection **if the OEM supports Wi-Fi sharing while connected**.
- Does **not** silently enable system tethering, configure Windows, or provide native Internet over LocalOnlyHotspot.
- Unit tests verify transient Wi-Fi loss/recovery and sustained upstream failure. Physical Redmi reliability and HTTPS tests remain pending.
- See [Wi-Fi stability and native tethering guidance](docs/PHASE3-3-UPSTREAM-STABILITY.md).

## v0.3.2 — Internet relay verification and identity compatibility
- Windows **Connected, no internet** is not proof of proxy failure. A local-only hotspot does not perform NAT. Set the Windows manual HTTP proxy to the hotspot gateway on port **18888**, then authenticate and open an HTTPS site.
- Adds live, in-memory aggregate counts for client connections, authentication challenges, authenticated CONNECT tunnels and transferred bytes. **This does not yet constitute a successful physical relay test.**
- Adds Keystore-encrypted custom SSID/password storage where public Android **36.1** methods exist; on Android 14 the generated local-only hotspot credentials cannot be overridden using public APIs. QR pairing and a separate native system-hotspot settings shortcut remain available.
- New troubleshooting guide: [Connectivity and custom credentials](docs/CONNECTIVITY-FIX-AND-STATIC-IDENTITY.md).
- This remains an experimental proxy-aware HTTPS implementation, **not** transparent Windows internet tethering.

## v0.3.1 — redesigned Android interface
- Native, graphite-dark dashboard with rounded surfaces and a live router → phone → Windows path illustration.
- Real-time upstream Wi-Fi, hotspot and HTTPS proxy states (no fabricated Internet status).
- A guided four-step flow for connecting Windows 11, QR pairing, and configuring the authenticated HTTPS proxy.
- Credentials hidden by default; screenshot protection when showing QR, Wi-Fi password or proxy login.
- Diagnostics collapsed until needed; explicit, redacted manual sharing remains available.
- Branded adaptive Android launcher icon, no third-party UI tracking or remote images.
- This is a **UI beta**. The Phase 3 HTTPS proxy still needs real-device browser verification.

See [the dashboard design notes](docs/UI-DESIGN.md).

## What's implemented
- Multi-module Android Studio Kotlin project (Android 10+, min API 29).
- Device/OS capability evidence including STA/AP concurrency (where exposed) and Wi-Fi Direct feature.
- Observes Wi-Fi transport, Android Internet validation, cellular visibility, and active VPN.
- Policy gates that refuse cellular and VPN fallback or unvalidated Wi-Fi.
- Phase 3 Internet proxy: Wi-Fi-network-specific DNS via `Network.getAllByName()` and outbound sockets via `Network.socketFactory`, blocked on cellular/VPN/lost Wi-Fi.
- HTTP CONNECT-only authenticated TCP/443 proxy with randomized per-start credentials, explicit hotspot IP binding and public-address checks. **Not yet validated on real laptop browsing**.
- Deterministic session-lifecycle state machine for Phase 2, including immediate stop transitions on Wi-Fi/VPN/permission loss.
- Phase 1 diagnostic Activity with explicit manual report sharing; no SSIDs, passwords, GPS, IP/MAC addresses or unique device identifiers in reports.
- Phase 2 branch: opt-in LocalOnlyHotspot experiment, Android 13+ Nearby Wi-Fi permission, upstream preservation checks, lifecycle cleanup, and secret-free export. [Testing instructions](docs/PHASE2-HOTSPOT-TEST.md).
- JVM tests, local Kotlin CLI smoke test and CI workflow.
- [Phase 3 Windows 11 HTTPS proxy setup and security guidance](docs/PHASE3-HTTPS-PROXY.md).

- Experimental offline Wi-Fi QR pairing to avoid retyping newly generated credentials on Windows 11; sensitive QR and password are hidden by default and cannot be screenshotted while revealed. See [QR pairing](docs/QR-PAIRING.md).

## Quick start (Android Studio)
1. Open the **project root directory** in Android Studio.
2. Use **JDK 17**, Android SDK Platform **36**, Gradle **8.9**, and Android Gradle Plugin **8.7.3**. Kotlin plugin **2.0.21**.
3. If Android Studio asks for a Gradle distribution, select/use **Gradle 8.9**. This archive deliberately doesn't contain an unverified Gradle wrapper JAR.
4. Sync Gradle. Run `:core:model:test`, `:core:transport:test`, then `:app:assembleDebug`.
5. APK should appear at `app/build/outputs/apk/debug/app-debug.apk` **after a successful build**.
6. Install on your Android phone and select **Refresh compatibility report**. On Phase 3 builds, connect Windows to the local hotspot, then configure the authenticated Wi-Fi-only HTTPS proxy per [Phase 3 guide](docs/PHASE3-HTTPS-PROXY.md).

You can build an APK without Android Studio using the included GitHub Actions workflow. The first verified successful run is [Phase 1 build #50600249174](https://github.com/ASumit30/WiFiBridge/actions/runs/50600249174). Download the `wifibridge-phase1-debug-apk` artifact on that run, extract `app-debug.apk`, and install it only on a trusted test phone.

## Offline pure-Kotlin smoke test
`bash scripts/smoke-core.sh` (needs a local `kotlinc` command; no network/SDK required).

## Scope boundaries
Phase 1 observes capabilities. Phase 2 starts an opt-in **local-only hotspot**. Phase 3 uses an authenticated, user-enabled TCP/443 HTTP CONNECT proxy for proxy-aware HTTPS clients, without root or system NAT. It is not native Android tethering and it does not support UDP, every Windows application or a guaranteed full-Internet Windows status. Browser testing remains pending.

## GitHub/cloud builds
See [REPOSITORY_SETUP.md](REPOSITORY_SETUP.md). You do **not** need Android Studio when GitHub Actions builds the debug APK. The repository is published under ASumit30; check Actions for the latest build status.

## Next phase
Confirm real HTTPS browsing using the Phase 3 Wi-Fi-only proxy with mobile data disabled on Redmi + Windows 11; test authentication, Wi-Fi-loss shutdown and cleanup before trying remote Moto G84. Never claim success from build-only evidence. See [architecture](docs/ARCHITECTURE.md), [security](docs/SECURITY.md) and [test plan](docs/TEST-PLAN.md).

## Official API references
- https://developer.android.com/reference/android/net/wifi/WifiManager
- https://developer.android.com/reference/android/net/Network
- https://developer.android.com/develop/connectivity/network-ops/reading-network-state
- https://developer.android.com/privacy-and-security/local-network-permission
- https://developer.android.com/develop/background-work/services/fgs/service-types
