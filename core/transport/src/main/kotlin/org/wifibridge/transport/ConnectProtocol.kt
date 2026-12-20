package org.wifibridge.transport

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Only HTTPS CONNECT is planned. Never treat this as a general HTTP gateway. */
data class ConnectRequest(val host: String, val port: Int, val proxyAuthorization: String?)
sealed class ConnectParseResult {
    data class Accepted(val request: ConnectRequest) : ConnectParseResult()
    data class Rejected(val httpStatus: Int, val reason: String) : ConnectParseResult()
}

object ConnectProtocol {
    const val MAX_HEADER_BYTES = 8192
    private const val MAX_LINE_BYTES = 2048

    /** Reads exactly one bounded HTTP header; leaves tunneled payload unread. */
    fun parse(input: InputStream): ConnectParseResult {
        val header = ByteArrayOutputStream()
        var consecutiveEndBytes = 0
        while (header.size() < MAX_HEADER_BYTES) {
            val c = input.read()
            if (c < 0) return ConnectParseResult.Rejected(400, "Incomplete HTTP headers")
            if (c == 0 || c > 127) return ConnectParseResult.Rejected(400, "Invalid header byte")
            header.write(c)
            // End of headers must be \r\n\r\n, not LF-only framing.
            consecutiveEndBytes = when {
                c == "\r\n\r\n"[consecutiveEndBytes].code -> consecutiveEndBytes + 1
                c == '\r'.code -> 1
                else -> 0
            }
            if (consecutiveEndBytes == 4) break
        }
        if (consecutiveEndBytes != 4) return ConnectParseResult.Rejected(431, "Headers too large")
        val raw = header.toString(StandardCharsets.US_ASCII.name())
        val lines = raw.removeSuffix("\r\n\r\n").split("\r\n")
        if (lines.isEmpty() || lines.any { it.length > MAX_LINE_BYTES })
            return ConnectParseResult.Rejected(400, "Invalid header length")
        if (lines.any { it.contains('\r') || it.contains('\n') })
            return ConnectParseResult.Rejected(400, "Invalid header framing")
        val first = lines.first().split(' ')
        if (first.size != 3 || first[2] != "HTTP/1.1")
            return ConnectParseResult.Rejected(400, "Invalid request line")
        if (first[0] != "CONNECT")
            return ConnectParseResult.Rejected(405, "CONNECT only")
        val hostAndPort = authority(first[1])
            ?: return ConnectParseResult.Rejected(400, "Invalid CONNECT authority")
        var auth: String? = null
        var seenAuth = false
        for (line in lines.drop(1)) {
            if (line.startsWith(' ') || line.startsWith('\t')) return ConnectParseResult.Rejected(400, "Folded headers forbidden")
            val colon = line.indexOf(':')
            if (colon <= 0) return ConnectParseResult.Rejected(400, "Invalid header")
            val name = line.substring(0, colon)
            if (!name.matches(Regex("[!#\\$%&'*+.^_`|~0-9A-Za-z-]+")))
                return ConnectParseResult.Rejected(400, "Invalid header name")
            val value = line.substring(colon + 1).trim()
            if (name.equals("transfer-encoding", ignoreCase = true)) return ConnectParseResult.Rejected(400, "Transfer encoding forbidden")
            if (name.equals("content-length", ignoreCase = true) && value != "0") return ConnectParseResult.Rejected(400, "Request body forbidden")
            if (name.equals("proxy-authorization", ignoreCase = true)) {
                if (seenAuth) return ConnectParseResult.Rejected(400, "Repeated authentication header")
                seenAuth = true
                auth = value
            }
        }
        return ConnectParseResult.Accepted(ConnectRequest(hostAndPort.first, hostAndPort.second, auth))
    }

    private fun authority(value: String): Pair<String, Int>? {
        val delim = value.lastIndexOf(':')
        if (delim <= 0 || delim == value.lastIndex) return null
        val host = value.substring(0, delim)
        val portText = value.substring(delim + 1)
        if (!portText.matches(Regex("[0-9]{1,5}"))) return null
        val port = portText.toIntOrNull() ?: return null
        // Default policy: HTTPS TCP only; no CONNECT to arbitrary internal services.
        if (port != 443) return null
        val unbracketedHost = if (host.startsWith("[") && host.endsWith("]")) {
            host.substring(1, host.length - 1).takeIf { it.contains(':') && it.matches(Regex("[0-9A-Fa-f:.]+")) } ?: return null
        } else {
            if (!host.matches(Regex("[A-Za-z0-9.-]{1,253}"))) return null
            if (host.startsWith('.') || host.endsWith('.') || host.contains("..") || host.startsWith('-')) return null
            if (host.equals("localhost", ignoreCase = true) || host.endsWith(".localhost", ignoreCase = true) || host.endsWith(".local", ignoreCase = true)) return null
            host
        }
        return unbracketedHost to port
    }
}

data class SessionCredentials(val username: String, val password: String) {
    companion object {
        fun generate(): SessionCredentials {
            val random = ByteArray(24)
            SecureRandom().nextBytes(random)
            return SessionCredentials("wfb", Base64.getUrlEncoder().withoutPadding().encodeToString(random))
        }
    }
}

object ProxyAuthentication {
    /** Constant-time comparison; never log the presented or expected credential. */
    fun isValid(header: String?, credentials: SessionCredentials): Boolean {
        if (header == null) return false
        val expectedToken = Base64.getEncoder().encodeToString("${credentials.username}:${credentials.password}".toByteArray(StandardCharsets.UTF_8))
        val expected = "Basic $expectedToken".toByteArray(StandardCharsets.US_ASCII)
        val actual = header.toByteArray(StandardCharsets.US_ASCII)
        return MessageDigest.isEqual(actual, expected)
    }
}
