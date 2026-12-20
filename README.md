# WiFiBridge — Android 10+ Wi-Fi sharing research app (Phase 1)

**Status:** Source implemented. Pure-Kotlin core smoke tests executed successfully (31 checks). **Android APK not compiled or device-tested in this environment. No hotspot, local TCP relay or Wi-Fi internet sharing yet.**

WiFiBridge aims to help compatible Android phones share their existing Wi-Fi Internet connection with a laptop, without root and without a laptop companion app. Android OEM/firmware restrictions mean universal support cannot be guaranteed.

## What's implemented
- Multi-module Android Studio Kotlin project (Android 10+, min API 29).
- Device/OS capability evidence including STA/AP concurrency (where exposed) and Wi-Fi Direct feature.
- Observes Wi-Fi transport, Android Internet validation, cellular visibility, and active VPN.
- Policy gates that refuse cellular and VPN fallback or unvalidated Wi-Fi.
- Network-specific DNS and outbound socket creation via Android `Network` (currently not invoked by UI; reserved for Phase 2).
- HTTP CONNECT-only protocol parser, temporary proxy credentials and public-address filters (no running proxy).
- Deterministic session-lifecycle state machine for Phase 2, including immediate stop transitions on Wi-Fi/VPN/permission loss.
- Minimal diagnostics Activity with explicit manual report sharing; no SSIDs, passwords, GPS, IP/MAC addresses or device identifiers.
- JVM tests, local Kotlin CLI smoke test and CI workflow.

## Quick start (Android Studio)
1. Open the **project root directory** in Android Studio.
2. Use **JDK 17**, Android SDK Platform **35**, Gradle **8.9**, and Android Gradle Plugin **8.7.3**. Kotlin plugin **2.0.21**.
3. If Android Studio asks for a Gradle distribution, select/use **Gradle 8.9**. This archive deliberately doesn't contain an unverified Gradle wrapper JAR.
4. Sync Gradle. Run `:core:model:test`, `:core:transport:test`, then `:app:assembleDebug`.
5. APK should appear at `app/build/outputs/apk/debug/app-debug.apk` **after a successful build**.
6. Install on your Android phone and select **Refresh compatibility report**. Optionally use **Share redacted report** to share it manually. It does **not** test hotspot sharing yet.

You can build an APK without local Android Studio using the included GitHub Actions workflow after pushing the project to a repository; check the build log and download the **debug artifact** only after CI succeeds.

## Offline pure-Kotlin smoke test
`bash scripts/smoke-core.sh` (needs a local `kotlinc` command; no network/SDK required).

## Scope boundaries
Phase 1 does not start a hotspot, relay TCP traffic, forward packets, modify tethering settings, alter Wi-Fi, or ask for elevated permissions. Wi-Fi concurrency requires physical test evidence. A reported concurrency flag is not proof of Internet sharing.

## GitHub/cloud builds
See [REPOSITORY_SETUP.md](REPOSITORY_SETUP.md). You do **not** need Android Studio when GitHub Actions builds the debug APK. The repository must first exist under your account; this ZIP is not evidence that it has been created or that Actions succeeded.

## Next phase
See [architecture](docs/ARCHITECTURE.md), [security](docs/SECURITY.md) and [test plan](docs/TEST-PLAN.md).

## Official API references
- https://developer.android.com/reference/android/net/wifi/WifiManager
- https://developer.android.com/reference/android/net/Network
- https://developer.android.com/develop/connectivity/network-ops/reading-network-state
- https://developer.android.com/privacy-and-security/local-network-permission
- https://developer.android.com/develop/background-work/services/fgs/service-types
