# Security and privacy policy — Phase 1

- No accounts, SDK trackers, advertising ID, analytics services, remote endpoints, SSIDs, IP/MAC addresses, device serials, location coordinates or traffic logs.
- The diagnostic is local in memory. Export occurs only via Android's share chooser.
- The app declares `INTERNET` for later networking architecture, but Phase 1 does **not initiate Internet requests** or listen for clients.
- No `ACCESS_FINE_LOCATION`, `NEARBY_WIFI_DEVICES` or `ACCESS_LOCAL_NETWORK` is requested by Phase 1. Phase 2 needs capability-dependent, user-triggered permissions.
- The `WifiEgressPolicy` requires explicit validated Wi-Fi and denies cellular (even as a mixed transport), VPN, captive portal, and unvalidated Internet. `WifiBoundDialer` refuses local/private resolved addresses to limit LAN scanning/SSRF.
- HTTP CONNECT parser rejects non-CONNECT, non-443 ports, oversized headers, folded headers and duplicate auth headers. This does not imply an audited secure proxy; no proxy server exists yet.
- **Basic proxy authorization is not encrypted itself**. Phase 2 must bind only to the per-session local network, use a strong temporary password, and explain the limitation. Never expose Basic credentials on an untrusted LAN or use a wildcard public listener.
- The Phase 1 state machine models fail-closed shutdown but does not actually close sockets. Network callbacks cannot be used as a replacement for closing active sockets on upstream loss. Phase 2 must enforce full teardown.
- Active VPN connections are excluded: direct Wi-Fi `Network` binding can bypass a VPN, which could violate user expectations.
- HTTPS traffic must remain end-to-end TLS; no certificate injection or TLS inspection.
