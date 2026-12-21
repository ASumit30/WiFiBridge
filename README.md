# WiFiBridge — Android 10+ Wi-Fi networking research app

**Status:** Phase 1 compiled successfully and was installed on a Redmi Note 12 Pro 5G (Android 14, API 34). That phone reported STA/AP concurrency support and validated Wi-Fi; **actual hotspot concurrency has not been tested yet**. The Phase 2 branch introduces an opt-in local-only hotspot experiment. **No HTTP proxy or Internet forwarding has been implemented.**

WiFiBridge aims to help compatible Android phones share their existing Wi-Fi Internet connection with a laptop, without root and without a laptop companion app. Android OEM/firmware restrictions mean universal support cannot be guaranteed.

## What's implemented
- Multi-module Android Studio Kotlin project (Android 10+, min API 29).
- Device/OS capability evidence including STA/AP concurrency (where exposed) and Wi-Fi Direct feature.
- Observes Wi-Fi transport, Android Internet validation, cellular visibility, and active VPN.
- Policy gates that refuse cellular and VPN fallback or unvalidated Wi-Fi.
- Network-specific DNS and outbound socket creation via Android `Network` (currently not invoked by UI; reserved for Phase 2).
- HTTP CONNECT-only protocol parser, temporary proxy credentials and public-address filters (no running proxy).
- Deterministic session-lifecycle state machine for Phase 2, including immediate stop transitions on Wi-Fi/VPN/permission loss.
- Phase 1 diagnostic Activity with explicit manual report sharing; no SSIDs, passwords, GPS, IP/MAC addresses or unique device identifiers in reports.
- Phase 2 branch: opt-in LocalOnlyHotspot experiment, Android 13+ Nearby Wi-Fi permission, upstream preservation checks, lifecycle cleanup, and secret-free export. [Testing instructions](docs/PHASE2-HOTSPOT-TEST.md).
- JVM tests, local Kotlin CLI smoke test and CI workflow.

- Experimental offline Wi-Fi QR pairing to avoid retyping newly generated credentials on Windows 11; sensitive QR and password are hidden by default and cannot be screenshotted while revealed. See [QR pairing](docs/QR-PAIRING.md).

## Quick start (Android Studio)
1. Open the **project root directory** in Android Studio.
2. Use **JDK 17**, Android SDK Platform **35**, Gradle **8.9**, and Android Gradle Plugin **8.7.3**. Kotlin plugin **2.0.21**.
3. If Android Studio asks for a Gradle distribution, select/use **Gradle 8.9**. This archive deliberately doesn't contain an unverified Gradle wrapper JAR.
4. Sync Gradle. Run `:core:model:test`, `:core:transport:test`, then `:app:assembleDebug`.
5. APK should appear at `app/build/outputs/apk/debug/app-debug.apk` **after a successful build**.
6. Install on your Android phone and select **Refresh compatibility report**. On Phase 2 builds, the optional **Start local hotspot test** only checks concurrent Wi-Fi and local hotspot operation; it does **not** share Internet.

You can build an APK without Android Studio using the included GitHub Actions workflow. The first verified successful run is [Phase 1 build #50600249174](https://github.com/ASumit30/WiFiBridge/actions/runs/50600249174). Download the `wifibridge-phase1-debug-apk` artifact on that run, extract `app-debug.apk`, and install it only on a trusted test phone.

## Offline pure-Kotlin smoke test
`bash scripts/smoke-core.sh` (needs a local `kotlinc` command; no network/SDK required).

## Scope boundaries
Phase 1 does not start a hotspot. Phase 2 can start an explicitly requested **local-only hotspot** via public Android APIs; this does not relay TCP traffic, forward Internet packets or alter system tethering. Wi-Fi concurrency requires physical test evidence; the Android capability flag alone is not proof of Internet sharing.

## GitHub/cloud builds
See [REPOSITORY_SETUP.md](REPOSITORY_SETUP.md). You do **not** need Android Studio when GitHub Actions builds the debug APK. The repository is published under ASumit30; check Actions for the latest build status.

## Next phase
Continue controlled hotspot experiments and collect redacted reports from Redmi Note 12 Pro 5G and Moto G84 5G before enabling a TCP proxy. See [architecture](docs/ARCHITECTURE.md), [security](docs/SECURITY.md) and [test plan](docs/TEST-PLAN.md).

## Official API references
- https://developer.android.com/reference/android/net/wifi/WifiManager
- https://developer.android.com/reference/android/net/Network
- https://developer.android.com/develop/connectivity/network-ops/reading-network-state
- https://developer.android.com/privacy-and-security/local-network-permission
- https://developer.android.com/develop/background-work/services/fgs/service-types
