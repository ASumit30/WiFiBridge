# WiFiBridge — Native dashboard redesign (v0.3.1 beta)

## Design intent
Transform the original Android diagnostic wall into a usable, minimalist dark Wi-Fi tool without changing privileges, networking behavior, or creating external accounts.

### Visual system
- Dark graphite canvas (#080E17), slate-blue surfaces and mint/cyan status accents.
- Strong hero headline with a live three-node network illustration: router → Android phone → Windows laptop.
- Connection states are updated by the existing Wi-Fi observer and hotspot/proxy service. The dotted proxy path is not shown as established unless the proxy listener is running.
- Large rounded native buttons, clear primary and Stop actions, readable status labels, safe status colors.
- No webview, external fonts, remote design services, ads, telemetry, or image assets.

### Information architecture
1. **Check your source** — Android's validated Wi-Fi status and VPN warning.
2. **Connect your laptop** — LocalOnlyHotspot controls, QR pairing, hidden Wi-Fi password.
3. **Enable HTTPS access** — Experimental proxy gateway IP, proxy start/stop, private username/password.
4. **Windows 11 setup** — Where to configure manual proxy address and port 18888.
5. **Diagnostics & privacy** — Technical report collapsed until requested, refresh and manual redacted sharing.

### Security and privacy invariants
- Temporary Wi-Fi or HTTP-proxy credentials are hidden by default.
- Revealing a QR, Wi-Fi password or proxy sign-in sets Android `FLAG_SECURE`; secrets are cleared when the Activity stops.
- Reports contain **no** Wi-Fi password, QR payload, proxy password, user IP, browsing history or hostnames.
- Pressing Home does not stop a deliberately running Android foreground service.
- Proxy and hotspot controls still use the existing fail-closed networking architecture; the redesign does not implement universal tethering.
- Native device-specific static SSID/password on Android API 34 remains unsupported; QR pairing remains available.
- The status label **HTTPS proxy active** means only that the local proxy listener is running. It is not evidence that browsing has been verified.

## Testing requirements
- Gradle JVM unit tests and Android debug build must pass.
- Test small Android screens and large font scale for clipping/scrolling.
- Verify Android Wi-Fi permission prompts, hotspot lifecycle, QR show/hide, screenshot protection and Home/background behavior.
- Verify proxy gateway field, start/stop, password reveal and Windows manual proxy instructions.
- Run physical Redmi + Windows 11 internet acceptance tests; never merge based on UI appearance and compilation alone.

This branch is stacked on Phase 3 PR #8 while the underlying feature is still experimental.
