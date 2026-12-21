# WiFiBridge Phase 3 — Internet over Wi-Fi using HTTPS CONNECT

## Precisely what this prototype provides
A Windows 11 laptop connects to the phone's **LocalOnlyHotspot**. Browsers that use Windows' manual HTTP proxy settings can send HTTP CONNECT requests to an authenticated proxy on the phone. The proxy uses **Android's selected, validated Wi-Fi network for DNS and outbound TCP sockets**, not cellular. TLS stays end-to-end between the browser and the destination website; WiFiBridge does not decrypt HTTPS.

This does **not** implement Android system NAT, transparent tethering, UDP, games, QUIC/HTTP3, VPN bypass, or general Internet for every Windows app. Windows can continue saying **Connected, no internet** despite working proxy-aware browser HTTPS.

## Two separate credentials
1. Hotspot Wi-Fi name/password: Android 14's LocalOnlyHotspot generates these each new hotspot session. Use WiFiBridge's offline QR to join from Windows, or enter the Wi-Fi password.
2. **Proxy username/password:** independent, cryptographically random temporary sign-in generated when Start Internet Proxy is pressed. The username is `wfb`, and the password rotates when the proxy restarts. The proxy requires HTTP Basic authentication; Windows manual proxy settings set only host/port, while compatible browsers can respond to an HTTP 407 Proxy Authentication Required challenge. This local Basic credential travels over the WPA-protected hotspot network, not end-to-end TLS — use only on trusted devices and networks. Do not send credential screenshots or copy into public reports.

## Step-by-step Windows 11 test (Redmi first)
1. On the phone, turn off **mobile data**; confirm its existing Wi-Fi router internet works normally. Disable VPNs for initial test.
2. Open WiFiBridge Phase 3 Lab, start the local hotspot, and pair Windows 11 with the current hotspot using the QR or temporary Wi-Fi password.
3. On Windows 11 open **Terminal / Command Prompt** and type `ipconfig`. Under the Wi-Fi adapter connected to the phone, find its **Default Gateway IPv4**. This should belong to the phone's hotspot (not your normal router). Keep that value private.
4. On the phone, scroll to **Phase 3 — Internet Proxy**. Compare the Windows gateway with the **Eligible local IPs** shown. Enter the exact matching gateway IP. If it isn't listed, the app deliberately refuses to bind; do not use your router's gateway.
5. Press **Start HTTPS Internet Proxy**. The phone should show `PROXY_LISTENING_WIFI_ONLY` and an IP with port **18888**.
6. On Windows 11 open **Settings → Network & internet → Proxy → Manual proxy setup → Set up**. Turn **Use a proxy server** on, enter the exact hotspot gateway as proxy address, port **18888**, and Save. (For a first test, avoid custom bypass rules.)
7. Open a fresh Edge or Chrome tab and navigate to `https://example.com`. If the browser asks for proxy authentication, tap **Reveal Proxy Sign-In** on the phone and enter the temporary username/password on Windows. Windows 11 doesn't directly provide a username/password entry field in its manual proxy settings.
8. Verify a real HTTPS webpage loads **with mobile data disabled**. The Windows Wi-Fi status may still report **No internet**.
9. Press Home on phone. Browser should continue functioning while WiFiBridge foreground notification remains active. Then return to WiFiBridge.
10. Press **Stop Internet Proxy**, and in Windows **turn OFF the manual proxy setting**. Stop the hotspot when finished.

## Safety / failure checks
- Wrong/missing proxy credentials: HTTP 407; no outbound network activity.
- HTTP GET or ports other than 443: rejected (CONNECT only).
- Private/local/loopback/CGNAT resolved targets: rejected; prevents proxy access to your router and LAN devices.
- Bind only an **explicitly selected non-upstream local interface**; never 0.0.0.0 or router Wi-Fi IP. Client IP must be in the selected hotspot subnet.
- No available hotspot IP, VPN, no validated upstream, or wrong Windows gateway: fail closed.
- Upstream Wi-Fi changes/drops, VPN activates, service stops or Stop is pressed: close listener and all tunnels immediately; no cellular fallback.
- Maximum six simultaneous proxy connections; bounded HTTP request headers; connection/read timeouts.
- No DNS leak via Android default network: resolve with `Network.getAllByName()` and connect using `Network.socketFactory` bound to the selected Wi-Fi network.
- No traffic destinations, decrypted content, browsing history, client IPs, Wi-Fi secrets, or proxy credentials are stored, reported, or uploaded.
- Proxy authentication uses Basic over the WPA hotspot link. This is an experimental trusted-local-network design, **not** secure against every hostile local participant.
- Windows or the browser may restrict unauthenticated/insecure proxy schemes. A 407 loop is **not** evidence that Wi-Fi itself is broken.
- Do not test private addresses or try to bypass network policy. This is a legitimate local networking experiment, not a VPN.

## Platform references
- Android Network-bound DNS and sockets: https://developer.android.com/reference/android/net/Network
- LocalOnlyHotspot explicitly no native internet: https://developer.android.com/reference/android/net/wifi/WifiManager
- Windows manual HTTP proxy: https://support.microsoft.com/en-gb/windows/experience/connectivity-networking/use-a-proxy-server-in-windows
- Edge proxy authentication and CONNECT: https://learn.microsoft.com/en-us/deployedge/configure-microsoft-edge-proxy-support

## Acceptance before merging
The app must compile on GitHub Actions and JVM tests pass. A **physical Redmi + Windows 11** test must demonstrate HTTPS website loads using this proxy with mobile data off, 407 authentication handling, stop/connection cleanup, and safe behavior under Wi-Fi-loss/VPN. Only then repeat on the Moto G84 remotely. Until that happens this is **an unverified prototype**, not a working universal repeater.
