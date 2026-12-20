package org.wifibridge.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.wifibridge.connectivity.AndroidCapabilityReader
import org.wifibridge.connectivity.WifiUpstreamMonitor
import org.wifibridge.model.PrivacyReport
import org.wifibridge.model.SharingModePlanner

/**
 * Phase 1 diagnostic UI only. Does NOT create a hotspot, proxy, or outgoing
 * sockets. Never requests permissions, SSIDs, passwords or device identifiers.
 */
class MainActivity : Activity() {
    private lateinit var capabilityReader: AndroidCapabilityReader
    private lateinit var monitor: WifiUpstreamMonitor
    private lateinit var status: TextView
    private var report: String = "Not checked yet."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capabilityReader = AndroidCapabilityReader(applicationContext)
        monitor = WifiUpstreamMonitor(applicationContext) {
            // Never query ConnectivityManager synchronously on its callback thread.
            runOnUiThread { renderReport() }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val dp = (resources.displayMetrics.density * 20).toInt()
            setPadding(dp, dp, dp, dp)
        }
        root.addView(TextView(this).apply {
            text = "WiFiBridge · Phase 1"
            textSize = 24f
            setPadding(0, 0, 0, 14)
        })
        root.addView(TextView(this).apply {
            text = "General-purpose Android networking research. No internet sharing yet. This screen does not change Wi-Fi settings."
            textSize = 15f
        })
        root.addView(Button(this).apply {
            text = "Refresh compatibility report"
            setOnClickListener { renderReport() }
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
        try { monitor.start() } catch (e: RuntimeException) {
            report = "Network monitoring unavailable: ${e.javaClass.simpleName}"
            status.text = report
        }
        renderReport()
    }

    override fun onStop() {
        monitor.stop()
        super.onStop()
    }

    private fun renderReport() {
        try {
            val dev = capabilityReader.snapshot()
            val network = monitor.snapshot()
            val modes = SharingModePlanner.assess(dev).joinToString("\n") {
                "${it.mode}: ${it.readiness} — ${it.reason}"
            }
            report = PrivacyReport.render(dev, network) + "\nCandidate modes (not verified):\n" + modes
        } catch (e: RuntimeException) {
            report = "Diagnostic unavailable: ${e.javaClass.simpleName}\nNo network identifiers were collected."
        }
        status.text = report
    }

    private fun shareReport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WiFiBridge Phase 1 diagnostic")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        startActivity(Intent.createChooser(intent, "Share report only if you choose"))
    }
}
