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
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.wifibridge.connectivity.AndroidCapabilityReader
import org.wifibridge.connectivity.LocalHotspotCustomization
import org.wifibridge.connectivity.HotspotConnectionDetails
import org.wifibridge.connectivity.WifiUpstreamMonitor
import org.wifibridge.model.HotspotIdentity
import org.wifibridge.model.HotspotPhase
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
    private lateinit var identityStore: NetworkIdentityStore
    private lateinit var customName: EditText
    private lateinit var customPassword: EditText
    private lateinit var identityStatus: TextView
    private lateinit var status: TextView
    private lateinit var heroState: TextView
    private lateinit var heroSubtext: TextView
    private lateinit var upstreamState: TextView
    private lateinit var hotspotState: TextView
    private lateinit var relayState: TextView
    private lateinit var sourceState: TextView
    private lateinit var localInfo: TextView
    private lateinit var relayInfo: TextView
    private lateinit var signalPath: SignalPathView
    private lateinit var qrContainer: LinearLayout
    private lateinit var diagnosticsPanel: LinearLayout
    private lateinit var diagnosticsToggle: Button
    private var diagnosticsExpanded = false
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
        identityStore = NetworkIdentityStore(applicationContext)
        monitor = WifiUpstreamMonitor(applicationContext) {
            runOnUiThread { if (::status.isInitialized) renderReport() }
        }
        createDashboard()
        if (LocalHotspotCustomization.isSupported()) {
            identityStore.load()?.let { customName.setText(it.ssid) }
        }

    }


    /**
     * Single-screen, native Android dashboard. All network operations remain
     * owned by the existing foreground service; this class only presents state.
     */
    private fun createDashboard() {
        val ui = BridgeUi
        val pad = ui.dp(this, 18)
        window.statusBarColor = ui.BACKGROUND
        window.navigationBarColor = ui.BACKGROUND
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, ui.dp(this@MainActivity, 18), pad, ui.dp(this@MainActivity, 40))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ui.text(this, "≋", 29f, ui.MINT, true).apply {
            gravity = Gravity.CENTER
            background = ui.background(this@MainActivity, 0xFF1E3443.toInt(), 15)
            layoutParams = LinearLayout.LayoutParams(ui.dp(this@MainActivity, 50), ui.dp(this@MainActivity, 50))
        })
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(this@MainActivity, 12), 0, 0, 0)
        }
        brand.addView(ui.text(this, "WiFiBridge", 21f, ui.TEXT, true))
        brand.addView(ui.text(this, "PRIVATE BY DESIGN", 10f, ui.MUTED, true).apply {
            letterSpacing = .13f
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(ui.chip(this, "LAB 03", ui.CYAN))
        root.addView(header)

        root.addView(ui.spacer(this, 21))
        val hero = ui.gradientCard(this)
        hero.addView(ui.label(this, "LOCAL WI-FI SHARING"))
        hero.addView(ui.spacer(this, 9))
        hero.addView(ui.text(this, "One connection.\nMore possibilities.", 29f, ui.TEXT, true).apply {
            setLineSpacing(0f, 1.03f)
        })
        hero.addView(ui.spacer(this, 12))
        hero.addView(ui.text(
            this,
            "Pair your laptop with your phone, then enable experimental HTTPS access. No root. No accounts.",
            13f, 0xFFCADBE9.toInt()
        ))
        signalPath = SignalPathView(this).apply {
            contentDescription = "Router, phone and Windows connection status"
        }
        hero.addView(signalPath)
        heroState = ui.text(this, "Checking upstream…", 15f, ui.MINT, true)
        hero.addView(heroState)
        heroSubtext = ui.text(this, "Wi-Fi-only relay is still experimental", 12f, 0xFFBFD2E0.toInt())
        hero.addView(ui.spacer(this, 5))
        hero.addView(heroSubtext)
        root.addView(hero)

        root.addView(ui.spacer(this, 16))
        val states = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun stateTile(label: String): Pair<LinearLayout, TextView> {
            val tile = ui.card(this, inset = 12)
            tile.addView(ui.text(this, label.uppercase(), 10f, ui.MUTED, true).apply { letterSpacing = .06f })
            tile.addView(ui.spacer(this, 6))
            val value = ui.text(this, "Checking", 12f, ui.TEXT, true)
            tile.addView(value)
            return tile to value
        }
        val tile1 = stateTile("UPSTREAM")
        val tile2 = stateTile("LOCAL LINK")
        val tile3 = stateTile("HTTPS")
        upstreamState = tile1.second
        hotspotState = tile2.second
        relayState = tile3.second
        listOf(tile1.first, tile2.first, tile3.first).forEachIndexed { index, tile ->
            states.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (index < 2) marginEnd = ui.dp(this@MainActivity, 7)
            })
        }
        root.addView(states)

        root.addView(ui.spacer(this, 22))
        val source = ui.card(this)
        source.addView(ui.sectionTitle(this, "01", "Check your source"))
        source.addView(ui.spacer(this, 14))
        sourceState = ui.text(this, "Reading current connection…", 15f, ui.CYAN, true)
        source.addView(sourceState)
        source.addView(ui.spacer(this, 5))
        source.addView(ui.text(this, "Internet must come from the phone's existing Wi-Fi. Mobile data is not a fallback.", 12f, ui.MUTED))
        root.addView(source)

        root.addView(ui.spacer(this, 14))
        val nativeMode = ui.card(this)
        nativeMode.addView(ui.sectionTitle(this, "★", "Password-only sharing"))
        nativeMode.addView(ui.spacer(this, 10))
        nativeMode.addView(ui.text(
            this,
            "For the experience you want, use Android's system hotspot IF your phone supports sharing its existing Wi-Fi. Set a permanent name and password in system settings; Windows then connects normally. This is not the local-only hotspot or HTTPS proxy.",
            13f, ui.TEXT
        ))
        nativeMode.addView(ui.spacer(this, 10))
        nativeMode.addView(ui.text(
            this,
            "Before testing: switch OFF mobile data. If enabling the system hotspot disconnects the router's Wi-Fi, this phone/firmware combination does not provide working Wi-Fi-to-Wi-Fi sharing through that mode.",
            12f, ui.WARNING
        ))
        nativeMode.addView(ui.spacer(this, 12))
        nativeMode.addView(ui.button(this, "Open Android hotspot settings", primary = true).apply {
            setOnClickListener {
                // A local-only hotspot and Android system tethering can conflict.
                // Release the current experimental hotspot before opening settings.
                if (sessionService?.isRunning == true) stopHotspot()
                try {
                    startActivity(Intent("android.settings.TETHER_SETTINGS"))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
            }
        }, LinearLayout.LayoutParams(-1, ui.dp(this, 54)))
        root.addView(nativeMode)

        root.addView(ui.spacer(this, 14))
        val link = ui.card(this)
        link.addView(ui.sectionTitle(this, "02", "Connect your laptop"))
        link.addView(ui.spacer(this, 13))
        localInfo = ui.text(this, "Start the local hotspot, then connect Windows 11.", 13f, ui.MUTED)
        link.addView(localInfo)
        link.addView(ui.spacer(this, 12))
        startButton = ui.button(this, "Start local link", primary = true).apply {
            setOnClickListener { startWithPermission() }
        }
        link.addView(startButton, LinearLayout.LayoutParams(-1, ui.dp(this, 54)))
        link.addView(ui.spacer(this, 9))
        stopButton = ui.button(this, "Stop local link", danger = true).apply {
            setOnClickListener { stopHotspot() }
        }
        link.addView(stopButton, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        link.addView(ui.spacer(this, 12))
        hotspotInfo = ui.text(this, "", 15f, ui.TEXT, true).apply {
            setTextIsSelectable(true)
            visibility = View.GONE
            background = ui.background(this@MainActivity, ui.SURFACE_HIGH, 15)
            setPadding(ui.dp(this@MainActivity, 14), ui.dp(this@MainActivity, 12),
                ui.dp(this@MainActivity, 14), ui.dp(this@MainActivity, 12))
        }
        link.addView(hotspotInfo)
        qrButton = ui.button(this, "Show Wi-Fi QR code").apply {
            visibility = View.GONE
            setOnClickListener {
                qrVisible = !qrVisible
                if (qrVisible) passwordVisible = false
                renderReport()
            }
        }
        link.addView(ui.spacer(this, 9))
        link.addView(qrButton, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))

        qrContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = ui.background(this@MainActivity, 0xFFFFFFFF.toInt(), 18)
            setPadding(ui.dp(this@MainActivity, 13), ui.dp(this@MainActivity, 13),
                ui.dp(this@MainActivity, 13), ui.dp(this@MainActivity, 13))
        }
        qrImage = ImageView(this).apply {
            contentDescription = "Private QR containing temporary hotspot credentials; scan from Windows Camera."
            adjustViewBounds = true
            val sz = ui.dp(this@MainActivity, 240)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
        }
        qrContainer.addView(qrImage)
        qrContainer.addView(ui.text(this, "SCAN WITH WINDOWS CAMERA", 10f, 0xFF33465A.toInt(), true).apply {
            gravity = Gravity.CENTER
        })
        link.addView(ui.spacer(this, 10))
        link.addView(qrContainer)

        passwordButton = ui.button(this, "Show Wi-Fi password").apply {
            visibility = View.GONE
            setOnClickListener {
                passwordVisible = !passwordVisible
                if (passwordVisible) qrVisible = false
                renderReport()
            }
        }
        link.addView(ui.spacer(this, 9))
        link.addView(passwordButton, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        link.addView(ui.spacer(this, 10))
        link.addView(ui.text(
            this,
            "Temporary Wi-Fi passwords change between sessions on Android 14. The QR avoids retyping. Credential screens are protected.",
            12f, ui.MUTED
        ))
        root.addView(link)

        root.addView(ui.spacer(this, 14))
        val identityCard = ui.card(this)
        identityCard.addView(ui.sectionTitle(this, "✦", "Network name & password"))
        identityCard.addView(ui.spacer(this, 12))
        val supported = LocalHotspotCustomization.isSupported()
        identityStatus = ui.text(this,
            if (supported) "Custom local hotspot is supported by this Android build. Save fixed credentials for future sessions."
            else "Public fixed-name/password hotspot configuration is unavailable on this device. QR pairing remains available.",
            13f, if (supported) ui.MINT else ui.WARNING
        )
        identityCard.addView(identityStatus)
        identityCard.addView(ui.spacer(this, 12))
        identityCard.addView(ui.label(this, "CUSTOM NETWORK NAME (SSID)"))
        customName = EditText(this).apply {
            hint = "My-WiFiBridge"
            setSingleLine(true)
            setTextColor(ui.TEXT)
            setHintTextColor(ui.MUTED)
            textSize = 14f
            isEnabled = supported
            background = ui.background(this@MainActivity, ui.SURFACE_HIGH, 14, ui.BORDER)
            setPadding(ui.dp(this@MainActivity, 14), 0, ui.dp(this@MainActivity, 14), 0)
        }
        identityCard.addView(ui.spacer(this, 7))
        identityCard.addView(customName, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        identityCard.addView(ui.spacer(this, 12))
        identityCard.addView(ui.label(this, "CUSTOM WI-FI PASSWORD"))
        customPassword = EditText(this).apply {
            hint = if (supported) "8–63 ASCII characters" else "Unsupported in this app on Android 14"
            setSingleLine(true)
            setTextColor(ui.TEXT)
            setHintTextColor(ui.MUTED)
            textSize = 14f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            isEnabled = supported
            background = ui.background(this@MainActivity, ui.SURFACE_HIGH, 14, ui.BORDER)
            setPadding(ui.dp(this@MainActivity, 14), 0, ui.dp(this@MainActivity, 14), 0)
        }
        identityCard.addView(ui.spacer(this, 7))
        identityCard.addView(customPassword, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        identityCard.addView(ui.spacer(this, 12))
        identityCard.addView(ui.button(this, "Save & use fixed network identity", primary = true).apply {
            isEnabled = supported
            setOnClickListener {
                val identity = HotspotIdentity(
                    customName.text.toString().trim(),
                    customPassword.text.toString()
                )
                val saved = identity.isValid() && identityStore.save(identity)
                identityStatus.text = if (saved)
                    "Fixed identity saved securely. Stop and restart the hotspot to apply it."
                else "Invalid name/password or secure storage unavailable. Use 1–32 SSID bytes and an 8–63 character ASCII password."
                if (saved) customPassword.text.clear()
            }
        }, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        identityCard.addView(ui.spacer(this, 9))
        identityCard.addView(ui.button(this, "Use Android-generated credentials").apply {
            isEnabled = supported
            setOnClickListener {
                identityStore.setSelected(false)
                identityStatus.text = "Android-generated identity selected for the next hotspot session."
            }
        }, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        if (supported) {
            identityCard.addView(ui.spacer(this, 9))
            identityCard.addView(ui.button(this, "Use previously saved identity").apply {
                setOnClickListener {
                    val saved = identityStore.load()
                    if (saved != null) {
                        identityStore.setSelected(true)
                        identityStatus.text = "Saved fixed identity selected. Restart the hotspot to apply it."
                    } else identityStatus.text = "No valid saved identity is available."
                }
            }, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
            identityCard.addView(ui.spacer(this, 9))
            identityCard.addView(ui.button(this, "Erase saved Wi-Fi identity", danger = true).apply {
                setOnClickListener {
                    identityStore.clear()
                    customName.text.clear()
                    customPassword.text.clear()
                    identityStatus.text = "Saved identity erased. Android-generated credentials will be used."
                }
            }, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        } else {
            identityCard.addView(ui.spacer(this, 9))
            identityCard.addView(ui.button(this, "Open system hotspot settings").apply {
                setOnClickListener {
                    try {
                        startActivity(Intent("android.settings.TETHER_SETTINGS"))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                    }
                }
            }, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
            identityCard.addView(ui.spacer(this, 9))
            identityCard.addView(ui.text(this,
                "The system hotspot may let you choose a permanent name/password, but it is a different sharing mode. On some phones enabling it disconnects the upstream Wi-Fi. WiFiBridge cannot silently modify it.",
                12f, ui.MUTED
            ))
        }
        root.addView(identityCard)

        root.addView(ui.spacer(this, 14))
        val proxy = ui.card(this)
        proxy.addView(ui.sectionTitle(this, "03", "Enable HTTPS access"))
        proxy.addView(ui.spacer(this, 12))
        relayInfo = ui.text(
            this,
            "Experimental proxy for browser HTTPS only — not system-wide tethering.",
            13f, ui.MUTED
        )
        proxy.addView(relayInfo)
        proxy.addView(ui.spacer(this, 16))
        proxy.addView(ui.label(this, "WINDOWS DEFAULT GATEWAY"))
        proxy.addView(ui.spacer(this, 8))
        gatewayEdit = EditText(this).apply {
            hint = "e.g. hotspot gateway IPv4"
            setHintTextColor(ui.MUTED)
            setTextColor(ui.TEXT)
            textSize = 15f
            isSingleLine = true
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            background = ui.background(this@MainActivity, ui.SURFACE_HIGH, 14, ui.BORDER)
            setPadding(ui.dp(this@MainActivity, 14), 0, ui.dp(this@MainActivity, 14), 0)
        }
        proxy.addView(gatewayEdit, LinearLayout.LayoutParams(-1, ui.dp(this, 54)))
        proxy.addView(ui.spacer(this, 8))
        gatewayHint = ui.text(this, "Start a hotspot to discover local gateway addresses.", 12f, ui.MUTED)
        proxy.addView(gatewayHint)
        proxy.addView(ui.spacer(this, 13))
        proxyStartButton = ui.button(this, "Start HTTPS proxy", primary = true).apply {
            setOnClickListener {
                val address = gatewayEdit.text.toString().trim()
                val result = sessionService?.startInternetProxy(address) ?: "SERVICE_UNAVAILABLE"
                permissionNote = if (result == "PROXY_LISTENING_WIFI_ONLY") "" else "Proxy setup: " + result
                renderReport()
            }
        }
        proxy.addView(proxyStartButton, LinearLayout.LayoutParams(-1, ui.dp(this, 54)))
        proxy.addView(ui.spacer(this, 9))
        proxyStopButton = ui.button(this, "Stop HTTPS proxy", danger = true).apply {
            setOnClickListener {
                sessionService?.stopInternetProxy()
                proxyCredentialsVisible = false
                renderReport()
            }
        }
        proxy.addView(proxyStopButton, LinearLayout.LayoutParams(-1, ui.dp(this, 52)))
        proxyStatusText = ui.text(this, "Proxy: not running", 12f, ui.MUTED)
        proxy.addView(ui.spacer(this, 12))
        proxy.addView(proxyStatusText)
        proxyCredentialButton = ui.button(this, "Reveal private proxy sign-in").apply {
            visibility = View.GONE
            setOnClickListener {
                proxyCredentialsVisible = !proxyCredentialsVisible
                renderReport()
            }
        }
        proxy.addView(ui.spacer(this, 10))
        proxy.addView(proxyCredentialButton, LinearLayout.LayoutParams(-1, ui.dp(this, 50)))
        proxyCredentialsText = ui.text(this, "", 14f, ui.TEXT).apply {
            visibility = View.GONE
            setTextIsSelectable(true)
            background = ui.background(this@MainActivity, ui.SURFACE_HIGH, 14)
            setPadding(ui.dp(this@MainActivity, 13), ui.dp(this@MainActivity, 12),
                ui.dp(this@MainActivity, 13), ui.dp(this@MainActivity, 12))
        }
        proxy.addView(ui.spacer(this, 8))
        proxy.addView(proxyCredentialsText)
        root.addView(proxy)

        root.addView(ui.spacer(this, 14))
        val windows = ui.card(this)
        windows.addView(ui.sectionTitle(this, "04", "Windows 11 setup"))
        windows.addView(ui.spacer(this, 15))
        windows.addView(ui.text(this, "NETWORK & INTERNET  /  PROXY", 11f, ui.CYAN, true).apply {
            letterSpacing = .05f
        })
        windows.addView(ui.spacer(this, 10))
        windows.addView(ui.text(
            this,
            "Settings → Network & internet → Proxy → Manual proxy setup",
            14f, ui.TEXT, true
        ))
        windows.addView(ui.spacer(this, 12))
        windows.addView(ui.line(this))
        windows.addView(ui.spacer(this, 11))
        windows.addView(ui.text(this, "Address  •  Phone hotspot gateway (from ipconfig)", 12f, ui.MUTED))
        windows.addView(ui.spacer(this, 8))
        windows.addView(ui.text(this, "Port  •  18888", 13f, ui.MINT, true))
        windows.addView(ui.spacer(this, 12))
        windows.addView(ui.text(
            this,
            "IMPORTANT: Windows 'Connected, no internet' does not prove the proxy failed. Enable the manual proxy, open https://example.com in Edge or Chrome and authenticate when prompted. Check 'Authenticated HTTPS tunnels' above. For precise testing in Windows Terminal: curl.exe -I --proxy http://GATEWAY:18888 --proxy-user wfb https://example.com (replace GATEWAY; curl prompts for your private password). Turn Windows proxy OFF when finished.",
            12f, ui.MUTED
        ))
        root.addView(windows)

        root.addView(ui.spacer(this, 14))
        val advanced = ui.card(this)
        advanced.addView(ui.sectionTitle(this, "↗", "Diagnostics & privacy"))
        advanced.addView(ui.spacer(this, 8))
        advanced.addView(ui.text(
            this,
            "Read-only capability checks. Reports exclude hotspot passwords, proxy secrets, client addresses and browsing activity.",
            12f, ui.MUTED
        ))
        advanced.addView(ui.spacer(this, 12))
        diagnosticsToggle = ui.button(this, "Show technical details").apply {
            setOnClickListener {
                diagnosticsExpanded = !diagnosticsExpanded
                updateDiagnosticsVisibility()
            }
        }
        advanced.addView(diagnosticsToggle, LinearLayout.LayoutParams(-1, ui.dp(this, 51)))
        diagnosticsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        diagnosticsPanel.addView(ui.spacer(this, 10))
        val refresh = ui.button(this, "Refresh diagnostics").apply {
            setOnClickListener { renderReport() }
        }
        diagnosticsPanel.addView(refresh, LinearLayout.LayoutParams(-1, ui.dp(this, 48)))
        diagnosticsPanel.addView(ui.spacer(this, 12))
        status = ui.text(this, report, 12f, ui.MUTED).apply {
            setTextIsSelectable(true)
        }
        diagnosticsPanel.addView(status)
        advanced.addView(diagnosticsPanel)
        advanced.addView(ui.spacer(this, 11))
        advanced.addView(ui.button(this, "Share redacted report").apply {
            setOnClickListener { shareReport() }
        }, LinearLayout.LayoutParams(-1, ui.dp(this, 51)))
        root.addView(advanced)

        root.addView(ui.spacer(this, 22))
        root.addView(ui.text(
            this,
            "WiFiBridge  •  OPEN SOURCE  •  NO ROOT  •  NO TRACKING",
            10f, ui.MUTED, true
        ).apply {
            gravity = Gravity.CENTER
            letterSpacing = .04f
        })

        val scroller = ScrollView(this).apply {
            setBackgroundColor(ui.BACKGROUND)
            isFillViewport = true
            clipToPadding = false
            addView(root)
        }
        setContentView(scroller)
    }

    private fun updateDiagnosticsVisibility() {
        diagnosticsPanel.visibility = if (diagnosticsExpanded) View.VISIBLE else View.GONE
        diagnosticsToggle.text =
            if (diagnosticsExpanded) "Hide technical details" else "Show technical details"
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
        if (::customPassword.isInitialized) customPassword.text.clear()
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
            val startIntent = Intent(this, HotspotSessionService::class.java)
                .setAction(HotspotSessionService.ACTION_START)
            if (LocalHotspotCustomization.isSupported() && identityStore.isSelected()) {
                identityStore.load()?.let { saved ->
                    startIntent.putExtra(HotspotSessionService.EXTRA_CUSTOM_IDENTITY, true)
                    startIntent.putExtra(HotspotSessionService.EXTRA_SSID, saved.ssid)
                    startIntent.putExtra(HotspotSessionService.EXTRA_PASSPHRASE, saved.passphrase)
                }
            }
            startForegroundService(startIntent)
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
        val service = sessionService
        val running = service?.isRunning == true
        val hotspotActive = running && hotspot.phase == HotspotPhase.ACTIVE
        val proxyLive = service?.proxyRunning == true
        val activeNetwork = try { monitor.snapshot() } catch (_: RuntimeException) { null }
        val wifiReady = activeNetwork?.validatedWifiVisible == true &&
            activeNetwork.vpnDetected == false && activeNetwork.defaultNetworkCellular != true

        upstreamState.text = if (wifiReady) "Verified" else "Not ready"
        upstreamState.setTextColor(if (wifiReady) BridgeUi.MINT else BridgeUi.WARNING)
        hotspotState.text = when {
            hotspotActive -> "Broadcasting"
            running -> "Starting…"
            else -> "Off"
        }
        hotspotState.setTextColor(if (hotspotActive) BridgeUi.MINT else BridgeUi.MUTED)
        relayState.text = if (proxyLive) "Active" else "Off"
        relayState.setTextColor(if (proxyLive) BridgeUi.MINT else BridgeUi.MUTED)
        sourceState.text = when {
            wifiReady -> "● Upstream Wi-Fi validated"
            activeNetwork?.vpnDetected == true -> "VPN detected — sharing blocked"
            activeNetwork?.validatedWifiVisible == true -> "Wi-Fi visible; check default route"
            else -> "Wi-Fi internet not validated"
        }
        sourceState.setTextColor(if (wifiReady) BridgeUi.MINT else BridgeUi.WARNING)

        heroState.text = when {
            proxyLive -> "● HTTPS proxy active"
            hotspotActive -> "● Local hotspot broadcasting"
            running -> "● Preparing local hotspot"
            wifiReady -> "● Wi-Fi source ready"
            else -> "● Connect to Wi-Fi to begin"
        }
        heroSubtext.text = when {
            proxyLive -> "Browser HTTPS forwarding is experimental; not native tethering."
            hotspotActive -> "Pair Windows, then configure the HTTPS proxy."
            wifiReady -> "Your router connection is ready for a local-link test."
            else -> "No cellular fallback. A validated Wi-Fi source is required."
        }
        signalPath.localActive = hotspotActive
        signalPath.proxyActive = proxyLive
        localInfo.text = when {
            hotspotActive -> "Local network ready. Connect Windows 11 using QR or password."
            running -> "Asking Android to start the temporary hotspot…"
            else -> "Start a local hotspot, then connect Windows 11."
        }
        relayInfo.text = if (proxyLive)
            "Proxy listener active. Configure Windows manual proxy to route HTTPS traffic."
        else "Experimental HTTPS CONNECT relay. Start a hotspot and join Windows first."
        startButton.isEnabled = !running && wifiReady
        stopButton.isEnabled = running
        val details = service?.details
        if (details != activeSessionCredentials) {
            activeSessionCredentials = details
            renderedQrCredentials = null
            qrVisible = false
            passwordVisible = false
            qrImage.setImageDrawable(null)
        }
        hotspotInfo.visibility = if (details != null) View.VISIBLE else View.GONE
        hotspotInfo.text = if (details == null) "" else
            "NETWORK  /  " + details.ssid +
            if (passwordVisible) "\nPASSWORD  /  " + details.passphrase else ""
        qrButton.visibility = if (details != null) View.VISIBLE else View.GONE
        passwordButton.visibility = if (details != null) View.VISIBLE else View.GONE
        qrButton.text = if (qrVisible) "Hide Wi-Fi QR code" else "Show Wi-Fi QR code"
        passwordButton.text = if (passwordVisible) "Hide Wi-Fi password" else "Show Wi-Fi password"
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
        qrContainer.visibility = if (details != null && qrVisible) View.VISIBLE else View.GONE
        if (!qrVisible) {
            qrImage.setImageDrawable(null)
            renderedQrCredentials = null
        }
        // Proxy sign-in is separate from the transient Wi-Fi hotspot password.
        proxyStartButton.isEnabled = hotspotActive && details != null && !proxyLive && wifiReady
        proxyStopButton.isEnabled = proxyLive
        proxyCredentialButton.visibility = if (proxyLive) View.VISIBLE else View.GONE
        proxyCredentialButton.text = if (proxyCredentialsVisible) "Hide Proxy Sign-In" else "Reveal Proxy Sign-In (private)"
        val clients = service?.proxyClientConnections ?: 0
        val challenges = service?.proxyAuthChallenges ?: 0
        val tunnels = service?.proxyAcceptedTunnels ?: 0
        val bytes = service?.proxyBytesRelayed ?: 0L
        proxyStatusText.text = "Proxy: " + (service?.proxyStatus ?: "NOT_RUNNING") +
            if (proxyLive) "\nListening: " + (service?.proxyListeningIp ?: "?") + ":18888" +
                "\nWindows proxy connections received: " + clients +
                "\nProxy authentication challenges: " + challenges +
                "\nAuthenticated HTTPS tunnels: " + tunnels +
                "\nTCP payload relayed: " + bytes + " bytes" +
                if (tunnels == 0) "\nNo Windows HTTPS connections detected. Enable the Windows manual proxy." else
                    "\nProxy traffic detected. Confirm the HTTPS page actually loads in Windows."
            else "\nWindows can show 'No internet' until proxy-aware browser access is configured."
        // These are candidate AP-side private IPs, not for export/logging.
        val addresses = if (hotspotActive && details != null) service?.availableLocalIpAddresses().orEmpty() else emptyList()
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
