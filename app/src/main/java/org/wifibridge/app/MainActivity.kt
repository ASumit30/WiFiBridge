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
            text = "WiFiBridge · Phase 2.1 Lab"
            textSize = 24f
            setPadding(0, 0, 0, 14)
        })
        root.addView(TextView(this).apply {
            text = "Local hotspot only; no Internet forwarding. Press Home to test background continuity. Stop from the notification or return to this app."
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
        if (qrVisible || passwordVisible) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun shareReport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WiFiBridge Phase 2.1 redacted diagnostic")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        startActivity(Intent.createChooser(intent, "Share report only if you choose"))
    }

    companion object {
        private const val PERMISSION_REQUEST_CODE = 314
    }
}
