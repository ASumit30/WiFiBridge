package org.wifibridge.app

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.wifibridge.connectivity.AndroidCapabilityReader
import org.wifibridge.connectivity.HotspotConnectionDetails
import org.wifibridge.connectivity.WifiUpstreamMonitor
import org.wifibridge.model.PrivacyReport
import org.wifibridge.model.SharingModePlanner

/**
 * Phase 2: explicitly requested local-only hotspot experiment.
 * No proxy, NAT, Internet forwarding or system tethering is performed.
 */
class MainActivity : Activity() {
    private lateinit var capabilityReader: AndroidCapabilityReader
    private lateinit var monitor: WifiUpstreamMonitor
    private var sessionService: HotspotSessionService? = null
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            sessionService = (binder as HotspotSessionService.LocalBinder).service()
            sessionService?.onStateChanged = { runOnUiThread { renderReport() } }
            renderReport()
        }
        override fun onServiceDisconnected(name: ComponentName) {
            sessionService = null
            renderReport()
        }
    }
    private lateinit var status: TextView
    private lateinit var hotspotInfo: TextView
    private lateinit var qrImage: ImageView
    private lateinit var qrButton: Button
    private lateinit var passwordButton: Button
    private lateinit var gatewayEdit: EditText
    private lateinit var gatewayHint: TextView
    private lateinit var proxyStatusText: TextView
    private lateinit var proxyCredentialsText: TextView
    private lateinit var proxyStartButton: Button
    private lateinit var proxyStopButton: Button
    private lateinit var proxyCredentialButton: Button
    private var proxyCredentialsVisible = false
    private var qrVisible = false
    private var passwordVisible = false
    private var activeSessionCredentials: HotspotConnectionDetails? = null
    private var renderedQrCredentials: HotspotConnectionDetails? = null
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private var report = "Not checked yet."
    private var permissionNote: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capabilityReader = AndroidCapabilityReader(applicationContext)
        monitor = WifiUpstreamMonitor(applicationContext) {
            runOnUiThread { if (::status.isInitialized) renderReport() }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val dp = (resources.displayMetrics.density * 20).toInt()
            setPadding(dp, dp, dp, dp)
        }
        root.addView(TextView(this).apply {
            text = "WiFiBridge · Phase 3 Lab"
            textSize = 24f
            setPadding(0, 0, 0, 14)
        })
        root.addView(TextView(this).apply {
            text = "Experimental HTTPS CONNECT relay. Start a hotspot, join Windows 11, then start an authenticated Wi-Fi-only proxy. Only proxy-aware HTTPS works. Switch off mobile data for testing."
            textSize = 15f
        })
        root.addView(Button(this).apply {
            text = "Refresh compatibility report"
            setOnClickListener {
                renderReport()
            }
        })
        startButton = Button(this).apply {
            text = "Start local hotspot test"
            setOnClickListener { startWithPermission() }
        }
        root.addView(startButton)
        stopButton = Button(this).apply {
            text = "Stop hotspot test"
            setOnClickListener { stopHotspot() }
        }
        root.addView(stopButton)
        hotspotInfo = TextView(this).apply {
            textSize = 15f
            setTextIsSelectable(true)
        }
        root.addView(hotspotInfo)
        qrButton = Button(this).apply {
            text = "Show pairing QR code"
            setOnClickListener {
                qrVisible = !qrVisible
                if (qrVisible) passwordVisible = false
                renderReport()
            }
        }
        root.addView(qrButton)
        qrImage = ImageView(this).apply {
            contentDescription = "Private Wi-Fi pairing QR code. Scan with Windows Camera app."
            val size = (resources.displayMetrics.density * 248).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size)
            visibility = View.GONE
        }
        root.addView(qrImage)
        passwordButton = Button(this).apply {
            text = "Show password (manual fallback)"
            setOnClickListener {
                passwordVisible = !passwordVisible
                if (passwordVisible) qrVisible = false
                renderReport()
            }
        }
        root.addView(passwordButton)
        root.addView(TextView(this).apply {
            text = "Windows 11: open Camera, choose barcode mode, scan the QR code on this phone, then confirm the Wi-Fi connection. QR and password are temporary secrets. Screenshot capture is disabled while either is visible."
            textSize = 12f
        })
        root.addView(TextView(this).apply {
            text = "PHASE 3 — INTERNET PROXY (HTTPS ONLY)"
            textSize = 19f
        })
        root.addView(TextView(this).apply {
            text = "After Windows joins the hotspot, run ipconfig on Windows. Enter the hotspot network's Default Gateway IPv4 address below. This prevents the proxy listening on your main Wi-Fi/LAN."
            textSize = 13f
        })
        gatewayHint = TextView(this).apply {
            textSize = 12f
            text = "Eligible local IPs: Hotspot must be active first."
        }
        root.addView(gatewayHint)
        gatewayEdit = EditText(this).apply {
            hint = "Hotspot Default Gateway IPv4"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
        }
        root.addView(gatewayEdit)
        proxyStartButton = Button(this).apply {
            text = "Start HTTPS Internet Proxy"
            setOnClickListener {
                val address = gatewayEdit.text.toString().trim()
                val result = sessionService?.startInternetProxy(address) ?: "SERVICE_UNAVAILABLE"
                permissionNote = if (result == "PROXY_LISTENING_WIFI_ONLY") "" else "Proxy setup: " + result
                renderReport()
            }
        }
        root.addView(proxyStartButton)
        proxyStopButton = Button(this).apply {
            text = "Stop Internet Proxy"
            setOnClickListener {
                sessionService?.stopInternetProxy()
                proxyCredentialsVisible = false
                renderReport()
            }
        }
        root.addView(proxyStopButton)
        proxyCredentialButton = Button(this).apply {
            text = "Reveal Proxy Sign-In (private)"
            setOnClickListener {
                proxyCredentialsVisible = !proxyCredentialsVisible
                renderReport()
            }
        }
        root.addView(proxyCredentialButton)
        proxyCredentialsText = TextView(this).apply {
            textSize = 15f
            setTextIsSelectable(true)
        }
        root.addView(proxyCredentialsText)
        proxyStatusText = TextView(this).apply { textSize = 13f }
        root.addView(proxyStatusText)
        root.addView(TextView(this).apply {
            text = "Windows 11: Settings → Network & internet → Proxy → Manual proxy → On. Address = hotspot Default Gateway; Port = 18888. Edge/Chrome may prompt for the proxy username and password. This does NOT change the Windows 'No internet' indicator, support games/UDP, or share all applications. Turn Windows proxy OFF when finished."
            textSize = 13f
        })
        root.addView(Button(this).apply {
            text = "Share redacted report"
            setOnClickListener { shareReport() }
        })
        status = TextView(this).apply {
            text = report
            textSize = 14f
            setTextIsSelectable(true)
        }
        root.addView(status)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onStart() {
        super.onStart()
        try {
            monitor.start()
        } catch (_: RuntimeException) {
            permissionNote = "Network monitoring unavailable."
        }
        bound = bindService(Intent(this, HotspotSessionService::class.java), connection, Context.BIND_AUTO_CREATE)
        renderReport()
    }

    override fun onStop() {
        // The started foreground service owns the hotspot; Home must not close it.
        if (bound) {
            sessionService?.onStateChanged = null
            unbindService(connection)
            bound = false
            sessionService = null
        }
        // Only temporary credentials leave the UI; the service keeps the hotspot.
        qrVisible = false
        passwordVisible = false
        proxyCredentialsVisible = false
        if (::proxyCredentialsText.isInitialized) proxyCredentialsText.text = ""
        activeSessionCredentials = null
        renderedQrCredentials = null
        if (::qrImage.isInitialized) qrImage.setImageDrawable(null)
        if (::hotspotInfo.isInitialized) hotspotInfo.text = ""
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        monitor.stop()
        super.onStop()
    }

    private fun startWithPermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            beginHotspotTest()
        } else {
            permissionNote = "Android permission is required to start the hotspot test; no GPS location is collected."
            renderReport()
            requestPermissions(arrayOf(permission), PERMISSION_REQUEST_CODE)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != PERMISSION_REQUEST_CODE) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            beginHotspotTest()
        } else {
            permissionNote = "Permission denied. The hotspot test was not started; allow Nearby Wi-Fi devices (Android 13+) or precise location (Android 10-12) to test."
            renderReport()
        }
    }

    private fun beginHotspotTest() {
        try {
            permissionNote = ""
            startForegroundService(
                Intent(this, HotspotSessionService::class.java)
                    .setAction(HotspotSessionService.ACTION_START)
            )
            renderReport()
        } catch (_: RuntimeException) {
            permissionNote = "Android blocked the foreground service. Check permissions."
            renderReport()
        }
    }

    private fun stopHotspot() {
        if (sessionService?.isRunning != true) return
        startService(
            Intent(this, HotspotSessionService::class.java)
                .setAction(HotspotSessionService.ACTION_STOP)
        )
    }

    private fun renderReport() {
        val hotspot = sessionService?.report ?: HotspotSessionService.lastResult
        try {
            val device = capabilityReader.snapshot()
            val network = monitor.snapshot()
            val modes = SharingModePlanner.assess(device).joinToString("\n") {
                "${it.mode}: ${it.readiness} — ${it.reason}"
            }
            report = PrivacyReport.render(device, network) +
                "\n" + hotspot.redactedText() +
                "\nCandidate modes (not verified):\n" + modes +
                if (permissionNote.isBlank()) "" else "\nTest note: " + permissionNote
        } catch (_: RuntimeException) {
            report = "Diagnostic unavailable. No private network identifiers collected.\n" +
                hotspot.redactedText()
        }
        status.text = report
        val running = sessionService?.isRunning == true
        startButton.isEnabled = !running
        stopButton.isEnabled = running
        val details = sessionService?.details
        if (details != activeSessionCredentials) {
            activeSessionCredentials = details
            renderedQrCredentials = null
            qrVisible = false
            passwordVisible = false
            qrImage.setImageDrawable(null)
        }
        hotspotInfo.visibility = if (details != null) View.VISIBLE else View.GONE
        hotspotInfo.text = if (details == null) "" else
            "LOCAL HOTSPOT ONLY (no Internet)\nName: ${details.ssid}" +
            if (passwordVisible) "\nPassword: ${details.passphrase}" else ""
        qrButton.visibility = if (details != null) View.VISIBLE else View.GONE
        passwordButton.visibility = if (details != null) View.VISIBLE else View.GONE
        qrButton.text = if (qrVisible) "Hide pairing QR code" else "Show pairing QR code"
        passwordButton.text = if (passwordVisible) "Hide password" else "Show password (manual fallback)"
        if (details != null && qrVisible) {
            // A QR encodes the current session's SSID and password. Do not
            // write it to files, Android clipboard, diagnostics or logs.
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (renderedQrCredentials != details) {
                try {
                    qrImage.setImageBitmap(WifiQrBitmap.create(details.ssid, details.passphrase))
                    renderedQrCredentials = details
                } catch (_: Exception) {
                    qrVisible = false
                    qrImage.setImageDrawable(null)
                    renderedQrCredentials = null
                    qrButton.text = "QR unavailable — use password option"
                }
            }
        }
        qrImage.visibility = if (details != null && qrVisible) View.VISIBLE else View.GONE
        if (!qrVisible) {
            qrImage.setImageDrawable(null)
            renderedQrCredentials = null
        }
        // Proxy sign-in is separate from the transient Wi-Fi hotspot password.
        val service = sessionService
        val proxyLive = service?.proxyRunning == true
        proxyStartButton.isEnabled = running && details != null && !proxyLive
        proxyStopButton.isEnabled = proxyLive
        proxyCredentialButton.visibility = if (proxyLive) View.VISIBLE else View.GONE
        proxyCredentialButton.text = if (proxyCredentialsVisible) "Hide Proxy Sign-In" else "Reveal Proxy Sign-In (private)"
        proxyStatusText.text = "Proxy: " + (service?.proxyStatus ?: "NOT_RUNNING") +
            if (proxyLive) "\nListening: " + (service?.proxyListeningIp ?: "?") + ":18888" else ""
        // These are candidate AP-side private IPs, not for export/logging.
        val addresses = if (running && details != null) service?.availableLocalIpAddresses().orEmpty() else emptyList()
        gatewayHint.text = if (addresses.isEmpty()) "Eligible local gateway IPs: none detected (fail closed)"
            else "Eligible local IPs (match the Gateway shown by Windows): " + addresses.joinToString(", ")
        if (addresses.size == 1 && gatewayEdit.text.isBlank()) gatewayEdit.setText(addresses[0])
        val creds = service?.proxyCredentials
        if (!proxyLive || creds == null) proxyCredentialsVisible = false
        proxyCredentialsText.visibility = if (proxyCredentialsVisible && creds != null) View.VISIBLE else View.GONE
        proxyCredentialsText.text = if (proxyCredentialsVisible && creds != null)
            "Proxy username: " + creds.username + "\nProxy password: " + creds.password +
                "\n(Do not share. Temporary, regenerated with each proxy start.)"
        else ""
        if (qrVisible || passwordVisible || proxyCredentialsVisible) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun shareReport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WiFiBridge Phase 3 redacted diagnostic")
            putExtra(Intent.EXTRA_TEXT, report + "\nProxy state: " + (sessionService?.proxyStatus ?: "NOT_RUNNING") + "\nNo proxy credentials, client IPs, destinations or session gateway included.")
        }
        startActivity(Intent.createChooser(intent, "Share report only if you choose"))
    }

    companion object {
        private const val PERMISSION_REQUEST_CODE = 314
    }
}
