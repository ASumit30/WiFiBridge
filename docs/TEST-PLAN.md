# Test plan and gates

## Phase 1 completed evidence (toolchain-independent)
Run `bash scripts/smoke-core.sh` where Kotlin CLI is installed. Assertions cover no-cellular fallback, VPN denial, captive portal, validation, capability evidence, CONNECT parser rejection, temporary auth comparison, private-IP denial and report privacy. `:core:model:test` and `:core:transport:test` run JUnit under Gradle.

## Phase 1 Android compile and installation (still needed)
Android Studio, JDK 17, SDK Platform 35, Gradle 8.9 (see README). Run `gradle :app:assembleDebug :core:model:test :core:transport:test`. After installation, refresh report with Wi-Fi on and off, optionally with VPN, and share only explicitly.

## Phase 2 first physical acceptance
- Disable cellular data on phone manually.
- Wi-Fi router -> phone remains connected after local hotspot activation, verified by tracking the original `Network`.
- Laptop connects to phone's local network.
- HTTPS over authenticated proxy works using Wi-Fi-bound DNS/socket only.
- Turn upstream Wi-Fi off: all new AND ongoing forwarding stops, with no cellular fallback.
- Turn VPN on: forwarding blocked clearly.
- Verify exact Windows 11 built-in proxy behavior and browser compatibility.

Two initial devices: Redmi Note 12 Pro 5G (local), Motorola Moto G84 5G (remote). Both are *testing devices*, not hardcoded targets.
