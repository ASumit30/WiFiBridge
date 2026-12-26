package org.wifibridge.connectivity

import android.net.Network
import org.wifibridge.transport.ConnectParseResult
import org.wifibridge.transport.ConnectProtocol
import org.wifibridge.transport.LocalClientPolicy
import org.wifibridge.transport.ProxyAuthentication
import org.wifibridge.transport.PublicDestinationPolicy
import org.wifibridge.transport.SessionCredentials
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Bounded, authenticated HTTP CONNECT server for public HTTPS TCP/443 only.
 *
 * Security boundaries:
 * - Bind ONLY to explicit AP-side IPv4 interface, never 0.0.0.0/upstream LAN.
 * - Client must belong to the AP interface subnet; require Basic auth.
 * - Outbound DNS and sockets are pinned to a validated Wi-Fi Network.
 * - Reject VPN and cellular fallback, private targets and all other ports.
 * - No TLS decryption, destination logs, accounts or cloud services.
 *
 * This is a local transport experiment, NOT system NAT or general tethering.
 */
class WifiConnectProxyServer(
    private val upstreamMonitor: WifiUpstreamMonitor,
    val localInterface: LocalProxyInterface,
    val credentials: SessionCredentials = SessionCredentials.generate(),
    private val onStateChanged: () -> Unit = {}
) {
    @Volatile private var live = false
    private var listener: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val pool = Executors.newFixedThreadPool(MAX_CLIENTS) { job ->
        Thread(job, "wfb-connect-worker").apply { isDaemon = true }
    }
    private val capacity = Semaphore(MAX_CLIENTS)
    private val sockets = Collections.synchronizedSet(mutableSetOf<Socket>())
    private val initialUpstream: Network = upstreamMonitor.requireValidatedWifi()

    /** Aggregate-only counters: no sites, client IPs, or payloads retained. */
    private val acceptedClients = AtomicInteger(0)
    private val authChallenges = AtomicInteger(0)
    private val tunnels = AtomicInteger(0)
    private val transferred = AtomicLong(0)
    val clientConnections: Int get() = acceptedClients.get()
    val rejectedAuthAttempts: Int get() = authChallenges.get()
    val establishedTunnels: Int get() = tunnels.get()
    val relayedBytes: Long get() = transferred.get()

    val isRunning: Boolean get() = live
    val listenAddress: String get() = localInterface.displayIp

    /** True only while the original validated Wi-Fi Network is still selected. */
    fun upstreamStillValid(): Boolean = live && try {
        val state = upstreamMonitor.snapshot()
        state.validatedWifiVisible &&
            !state.vpnDetected &&
            state.defaultNetworkPresent != false &&
            state.defaultNetworkValidated != false &&
            state.defaultNetworkCellular != true &&
            upstreamMonitor.requireValidatedWifi() == initialUpstream
    } catch (_: Exception) { false }

    @Synchronized
    @Throws(IOException::class)
    fun start() {
        check(!live) { "Proxy already running" }
        // Do not bind if a network transition occurred during setup.
        if (upstreamMonitor.requireValidatedWifi() != initialUpstream) {
            throw IOException("Wi-Fi upstream changed during initialization")
        }
        val server = ServerSocket()
        try {
            server.reuseAddress = false
            server.bind(InetSocketAddress(localInterface.address, PORT), 16)
            server.soTimeout = 1000
        } catch (error: Exception) {
            try { server.close() } catch (_: IOException) {}
            throw IOException("Unable to bind selected hotspot IP", error)
        }
        listener = server
        live = true
        acceptThread = Thread({ acceptClients(server) }, "wfb-connect-accept").apply {
            isDaemon = true
            start()
        }
        onStateChanged()
    }

    private fun acceptClients(server: ServerSocket) {
        try {
            while (live) {
                val client = try { server.accept() } catch (_: SocketTimeoutException) { continue }
                catch (_: IOException) { break }
                if (!live ||
                    !LocalClientPolicy.allowed(
                        client.inetAddress, localInterface.address, localInterface.prefixLength
                    ) ||
                    !capacity.tryAcquire()
                ) {
                    safeClose(client)
                    continue
                }
                acceptedClients.incrementAndGet()
                sockets.add(client)
                try {
                    pool.execute {
                        try { handle(client) }
                        finally {
                            sockets.remove(client)
                            safeClose(client)
                            capacity.release()
                        }
                    }
                } catch (_: RuntimeException) {
                    sockets.remove(client)
                    safeClose(client)
                    capacity.release()
                }
            }
        } finally {
            if (live) stop()
        }
    }

    private fun handle(client: Socket) {
        var remote: Socket? = null
        try {
            client.soTimeout = HEADER_TIMEOUT_MS
            val req = when (val parsed = ConnectProtocol.parse(client.getInputStream())) {
                is ConnectParseResult.Rejected -> {
                    respond(client, parsed.httpStatus)
                    return
                }
                is ConnectParseResult.Accepted -> parsed.request
            }
            if (!ProxyAuthentication.isValid(req.proxyAuthorization, credentials)) {
                authChallenges.incrementAndGet()
                onStateChanged()
                respond(client, 407)
                return
            }
            if (req.port != 443) {
                respond(client, 403)
                return
            }
            // The lease is Wi-Fi only. Other Android networks never supply DNS/sockets.
            val network = requireSameWifi()
            val resolved = try { network.getAllByName(req.host) }
            catch (_: IOException) { respond(client, 502); return }
            val publicAddresses = resolved.filter { PublicDestinationPolicy.isPublic(it) }
            if (publicAddresses.isEmpty()) {
                respond(client, 403)
                return
            }
            for (address in publicAddresses) {
                val attempted = network.socketFactory.createSocket()
                try {
                    attempted.connect(InetSocketAddress(address, req.port), CONNECT_TIMEOUT_MS)
                    remote = attempted
                    break
                } catch (_: IOException) {
                    safeClose(attempted)
                }
            }
            if (remote == null) {
                respond(client, 502)
                return
            }
            val target = remote
            sockets.add(target)
            // A network state change between DNS and connection must fail closed.
            requireSameWifi()
            client.soTimeout = TUNNEL_READ_TIMEOUT_MS
            target.soTimeout = TUNNEL_READ_TIMEOUT_MS
            writeAscii(client, "HTTP/1.1 200 Connection Established\r\n\r\n")
            tunnels.incrementAndGet()
            onStateChanged()
            val up = Thread({
                try {
                    pump(client, target)
                } catch (_: IOException) {
                    // Normal tunnel shutdown or Wi-Fi loss; never log destinations.
                } finally {
                    safeClose(target)
                    safeClose(client)
                }
            }, "wfb-connect-upload").apply { isDaemon = true }
            up.start()
            pump(target, client)
        } catch (_: IOException) {
            // No domain/IP/credentials/errors are recorded in any telemetry.
        } catch (_: RuntimeException) {
            // A malformed request or network transition cannot escape this handler.
        } finally {
            remote?.let {
                sockets.remove(it)
                safeClose(it)
            }
        }
    }

    @Throws(IOException::class)
    private fun requireSameWifi(): Network {
        val network = upstreamMonitor.requireValidatedWifi()
        if (!upstreamStillValid() || network != initialUpstream)
            throw IOException("Wi-Fi upstream, validation or default route unavailable")
        return network
    }

    @Throws(IOException::class)
    private fun pump(source: Socket, dest: Socket) {
        val input = source.getInputStream()
        val output = dest.getOutputStream()
        val buffer = ByteArray(16384)
        while (live) {
            val bytes = input.read(buffer)
            if (bytes < 0) return
            if (bytes > 0) {
                requireSameWifi()
                output.write(buffer, 0, bytes)
                output.flush()
                transferred.addAndGet(bytes.toLong())
            }
        }
    }

    private fun respond(client: Socket, code: Int) {
        val response = when (code) {
            400 -> "HTTP/1.1 400 Bad Request\r\n"
            405 -> "HTTP/1.1 405 Method Not Allowed\r\n"
            407 -> "HTTP/1.1 407 Proxy Authentication Required\r\nProxy-Authenticate: Basic realm=\"WiFiBridge local session\"\r\n"
            431 -> "HTTP/1.1 431 Request Header Fields Too Large\r\n"
            403 -> "HTTP/1.1 403 Forbidden\r\n"
            else -> "HTTP/1.1 502 Bad Gateway\r\n"
        }
        try { writeAscii(client, response + "Content-Length: 0\r\nConnection: close\r\n\r\n") }
        catch (_: IOException) {}
    }

    private fun writeAscii(socket: Socket, value: String) {
        socket.getOutputStream().write(value.toByteArray(StandardCharsets.US_ASCII))
        socket.getOutputStream().flush()
    }

    /** Closing all sockets prevents established tunnels from silently persisting. */
    @Synchronized
    fun stop() {
        if (!live) return
        live = false
        try { listener?.close() } catch (_: IOException) {}
        listener = null
        val openSockets = synchronized(sockets) { sockets.toList() }
        openSockets.forEach(::safeClose)
        sockets.clear()
        pool.shutdownNow()
        onStateChanged()
    }

    private fun safeClose(socket: Socket) { try { socket.close() } catch (_: IOException) {} }

    companion object {
        const val PORT = 18888
        private const val MAX_CLIENTS = 6
        private const val HEADER_TIMEOUT_MS = 12000
        private const val CONNECT_TIMEOUT_MS = 7000
        private const val TUNNEL_READ_TIMEOUT_MS = 120000
    }
}
