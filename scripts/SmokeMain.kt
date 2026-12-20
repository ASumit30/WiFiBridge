import org.wifibridge.model.*
import org.wifibridge.transport.*
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.util.Base64

fun main() {
    var checks = 0
    fun verify(name: String, passed: Boolean) { check(passed) { "FAILED: $name" }; checks++ }
    val ok = UpstreamFlags(true, false, false, true, true, false, false)
    verify("validated Wi-Fi accepted", WifiEgressPolicy.isAllowed(ok))
    verify("mobile-only denied", !WifiEgressPolicy.isAllowed(ok.copy(hasWifiTransport = false, hasCellularTransport = true)))
    verify("mixed cellular denied", !WifiEgressPolicy.isAllowed(ok.copy(hasCellularTransport = true)))
    verify("VPN denied", !WifiEgressPolicy.isAllowed(ok.copy(anyVpnDetected = true)))
    verify("unvalidated denied", !WifiEgressPolicy.isAllowed(ok.copy(isValidated = false)))
    verify("captive portal denied", !WifiEgressPolicy.isAllowed(ok.copy(isCaptivePortal = true)))
    verify("no Internet capability denied", !WifiEgressPolicy.isAllowed(ok.copy(hasInternetCapability = false)))
    val no = DeviceCapabilities("Test", "T", 35, "15", true, Evidence.REPORTED_NO, false)
    verify("unsupported concurrency not advertised", SharingModePlanner.assess(no).first { it.mode == SharingMode.HOTSPOT_PROXY }.readiness == Readiness.NOT_AVAILABLE)
    val yes = no.copy(staApConcurrency = Evidence.REPORTED_YES)
    verify("supported flag still experimental", SharingModePlanner.assess(yes).first { it.mode == SharingMode.HOTSPOT_PROXY }.readiness == Readiness.EXPERIMENTAL)
    val valid = "CONNECT example.com:443 HTTP/1.1\r\nHost: example.com\r\n\r\n"
    fun parse(s: String) = ConnectProtocol.parse(ByteArrayInputStream(s.toByteArray()))
    verify("CONNECT parsed", parse(valid) is ConnectParseResult.Accepted)
    verify("GET denied", parse("GET / HTTP/1.1\r\n\r\n") is ConnectParseResult.Rejected)
    verify("port 80 denied", parse(valid.replace(":443", ":80")) is ConnectParseResult.Rejected)
    verify("localhost denied", parse(valid.replace("example.com", "localhost")) is ConnectParseResult.Rejected)
    verify("oversize denied", parse("CONNECT example.com:443 HTTP/1.1\r\nX: ${"x".repeat(9000)}\r\n\r\n") is ConnectParseResult.Rejected)
    val credentials = SessionCredentials("wfb", "secret")
    val token = Base64.getEncoder().encodeToString("wfb:secret".toByteArray())
    verify("valid auth", ProxyAuthentication.isValid("Basic $token", credentials))
    verify("missing auth denied", !ProxyAuthentication.isValid(null, credentials))
    verify("wrong auth denied", !ProxyAuthentication.isValid("Basic xyz", credentials))
    verify("public IP allowed", PublicDestinationPolicy.isPublic(InetAddress.getByName("1.1.1.1")))
    verify("loopback denied", !PublicDestinationPolicy.isPublic(InetAddress.getByName("127.0.0.1")))
    verify("private IPv6 denied", !PublicDestinationPolicy.isPublic(InetAddress.getByName("fc00::1")))
    val report = PrivacyReport.render(no, NetworkObservation(true, true, false, false))
    verify("no SSIDs in report", !report.contains("SSID:"))
    var session = ShareStage.IDLE
    for (event in listOf(ShareEvent.START_REQUESTED, ShareEvent.WIFI_VALIDATED, ShareEvent.LOCAL_LINK_READY,
        ShareEvent.CLIENT_CONNECTED, ShareEvent.PROXY_READY)) session = ShareSessionTransitions.next(session, event)
    verify("share state machine reaches sharing only through prerequisites", session == ShareStage.SHARING)
    verify("wifi loss tears down session", ShareSessionTransitions.next(session, ShareEvent.WIFI_LOST) == ShareStage.STOPPING)
    verify("vpn forces teardown", ShareSessionTransitions.next(session, ShareEvent.VPN_DETECTED) == ShareStage.STOPPING)
    verify("permissions revoked force teardown", ShareSessionTransitions.next(session, ShareEvent.PERMISSION_REVOKED) == ShareStage.STOPPING)
    verify("stopping finishes idle", ShareSessionTransitions.next(ShareStage.STOPPING, ShareEvent.CLEANUP_COMPLETE) == ShareStage.IDLE)
    verify("idle cannot skip to sharing", ShareSessionTransitions.next(ShareStage.IDLE, ShareEvent.PROXY_READY) == ShareStage.IDLE)
    verify("unvalidated wifi stops", ShareSessionTransitions.next(ShareStage.CHECKING_WIFI, ShareEvent.WIFI_MISSING) == ShareStage.STOPPING)
    verify("link failure stops", ShareSessionTransitions.next(ShareStage.STARTING_LOCAL_LINK, ShareEvent.LOCAL_LINK_FAILED) == ShareStage.STOPPING)
    verify("proxy failure stops", ShareSessionTransitions.next(ShareStage.STARTING_PROXY, ShareEvent.PROXY_FAILED) == ShareStage.STOPPING)
    verify("stopped session cannot be forced to sharing", ShareSessionTransitions.next(ShareStage.STOPPING, ShareEvent.PROXY_READY) == ShareStage.STOPPING)
    println("PASS: $checks core policy, parser, security and privacy smoke assertions")
}
