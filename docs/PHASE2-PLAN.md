# Phase 2 — Controlled sharing experiment

## Non-negotiable preconditions
- User explicitly starts/stops a session; no background startup.
- Pick an already-validated Wi-Fi upstream; require mobile data off during physical acceptance tests.
- Never bind outbound traffic to the default network, and never bypass an active VPN.
- Detect `onLost`, `onCapabilitiesChanged`, permission loss and hotspot teardown; close **all** active sockets before reporting STOPPED.
- No wild-card inbound listener: bind to a positively identified private local-only client interface; refuse if ambiguous.
- Use ephemeral credentials and hotspot WPA2+ authentication. No traffic/body logging.

## Milestone A — Diagnostic hotspot (no proxy yet)
1. Ask only permissions needed on each Android version, with user explanation.
2. Request `WifiManager.startLocalOnlyHotspot` on a button tap, always release reservation on Stop/onDestroy.
3. Record a Wi-Fi upstream `Network` identity and validation both before and after hotspot activation.
4. Show generated local hotspot SSID/password **only on the user's screen**, never in shared diagnostics.
5. Measure if Windows 11 can join the local-only SSID. Do not claim internet access.

## Milestone B — Bounded HTTPS relay
1. Discover the local-only hotspot listener address unambiguously (Android APIs may not expose it directly). Abort when ambiguous.
2. Accept HTTP CONNECT for port 443 only, with temporary strong credentials. Prefer a browser that supports proxy authentication.
3. Use `network.getAllByName()` and `network.socketFactory.createSocket()` for all outbound calls.
4. Cap concurrent clients, connections, header sizes, duration and idle timeouts.
5. On every upstream change, immediately close the server and all sockets; never fail over to cellular.
6. In Windows 11, validate browser HTTPS traffic first. Explicitly document that many applications ignore OS proxy settings.

## Entry gate for Phase 2 completion
A real Android phone maintains router Wi-Fi while its LocalOnlyHotspot has a Windows 11 client, HTTPS browsing succeeds through Wi-Fi-bound CONNECT, mobile data is off, and unplugging router Wi-Fi ends forwarding. Preserve logs without SSIDs, browsing destinations or identifiers. Repeat on multiple OEMs before general claims.
