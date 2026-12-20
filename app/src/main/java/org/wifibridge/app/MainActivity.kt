package org.wifibridge.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.wifibridge.connectivity.AndroidCapabilityReader
import org.wifibridge.connectivity.LocalHotspotExperiment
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
    private lateinit var experiment: LocalHotspotExperiment
    private lateinit var status: TextView
    private lateinit var hotspotInfo: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private var report = "Not checked yet."
    private var permissionNote: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capabilityReader = AndroidCapabilityReader(applicationContext)
        monitor = WifiUpstreamMonitor(applicationContext) {
            runOnUiThread {
                if (::experiment.isInitialized) experiment.refreshObservation()
                if (::status.isInitialized) renderReport()
            }
        }
        experiment = LocalHotspotExperiment(applicationContext, { monitor.snapshot() }) {
            if (::status.isInitialized) renderReport()
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val dp = (resources.displayMetrics.density * 20).toInt()
            setPadding(dp, dp, dp, dp)
        }
        root.addView(TextView(this).apply {
            text = "WiFiBridge · Phase 2 Lab"
            textSize = 24f
            setPadding(0, 0, 0, 14)
        })
        root.addView(TextView(this).apply {
            text = "EXPERIMENT ONLY. A LocalOnlyHotspot connects nearby devices but does not share Internet. Keep this app in the foreground during the test."
            textSize = 15f
        })
        root.addView(Button(this).apply {
            text = "Refresh compatibility report"
            setOnClickListener {
                experiment.refreshObservation()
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
            setOnClickListener { experiment.stop() }
        }
        root.addView(stopButton)
        hotspotInfo = TextView(this).apply {
            textSize = 15f
            setTextIsSelectable(true)
        }
        root.addView(hotspotInfo)
        root.addView(TextView(this).apply {
            text = "Hotspot name and password appear above only while active. They are NOT included in the shared report. Avoid sharing screenshots containing a password."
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
        renderReport()
    }

    override fun onStop() {
        // No background hotspot service: always release the reservation.
        experiment.stop("APP_LEFT_FOREGROUND")
        monitor.stop()
        super.onStop()
    }

    private fun startWithPermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            permissionNote = ""
            experiment.start()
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
            permissionNote = ""
            experiment.start()
        } else {
            permissionNote = "Permission denied. The hotspot test was not started; allow Nearby Wi-Fi devices (Android 13+) or precise location (Android 10-12) to test."
            renderReport()
        }
    }

    private fun renderReport() {
        try {
            val device = capabilityReader.snapshot()
            val network = monitor.snapshot()
            val modes = SharingModePlanner.assess(device).joinToString("\n") {
                "${it.mode}: ${it.readiness} — ${it.reason}"
            }
            report = PrivacyReport.render(device, network) +
                "\n" + experiment.report.redactedText() +
                "\nCandidate modes (not verified):\n" + modes +
                if (permissionNote.isBlank()) "" else "\nTest note: " + permissionNote
        } catch (_: RuntimeException) {
            report = "Diagnostic unavailable. No private network identifiers collected.\n" +
                experiment.report.redactedText()
        }
        status.text = report
        startButton.isEnabled = !experiment.runningOrStarting
        stopButton.isEnabled = experiment.runningOrStarting
        val details = experiment.details
        hotspotInfo.visibility = if (details != null) View.VISIBLE else View.GONE
        hotspotInfo.text = if (details == null) "" else
            "LOCAL HOTSPOT ONLY (no Internet)\nName: ${details.ssid}\nPassword: ${details.passphrase}"
    }

    private fun shareReport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WiFiBridge Phase 2 redacted diagnostic")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        startActivity(Intent.createChooser(intent, "Share report only if you choose"))
    }

    companion object {
        private const val PERMISSION_REQUEST_CODE = 314
    }
}
