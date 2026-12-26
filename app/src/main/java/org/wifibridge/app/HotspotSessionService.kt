package org.wifibridge.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import org.wifibridge.connectivity.HotspotConnectionDetails
import org.wifibridge.connectivity.LocalHotspotExperiment
import org.wifibridge.connectivity.WifiUpstreamMonitor
import org.wifibridge.connectivity.WifiConnectProxyServer
import org.wifibridge.connectivity.LocalProxyInterfaces
import org.wifibridge.connectivity.LocalProxyInterface
import org.wifibridge.transport.SessionCredentials
import org.wifibridge.model.HotspotIdentity
import org.wifibridge.model.HotspotPhase
import org.wifibridge.model.LocalHotspotReport

/**
 * Opt-in, started connectedDevice foreground service.
 *
 * Owns the LocalOnlyHotspot reservation independently of the Activity; Home and
 * screen-off no longer trigger MainActivity.onStop() cleanup. No proxy, NAT,
 * packet forwarding, persistence, logging, cloud or boot receiver exists.
 */
class HotspotSessionService : Service() {
    inner class LocalBinder : Binder() {
        fun service(): HotspotSessionService = this@HotspotSessionService
    }

    private val binder = LocalBinder()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var wifiMonitor: WifiUpstreamMonitor
    private lateinit var experiment: LocalHotspotExperiment
    private var internetProxy: WifiConnectProxyServer? = null
    private var proxyStatusCode: String = "PROXY_NOT_STARTED"
    private var sessionStarted = false
    private var shuttingDown = false
    private var foreground = false

    /** Only the actively bound Activity may register a listener. */
    var onStateChanged: (() -> Unit)? = null

    val isRunning: Boolean get() = sessionStarted && !shuttingDown
    val report: LocalHotspotReport get() = experiment.report
    val details: HotspotConnectionDetails? get() = if (isRunning) experiment.details else null
    val proxyRunning: Boolean get() = internetProxy?.isRunning == true
    val proxyCredentials: SessionCredentials? get() = if (proxyRunning) internetProxy?.credentials else null
    val proxyListeningIp: String? get() = if (proxyRunning) internetProxy?.listenAddress else null
    val proxyStatus: String get() = proxyStatusCode
    val proxyPort: Int get() = WifiConnectProxyServer.PORT
    val proxyClientConnections: Int get() = internetProxy?.clientConnections ?: 0
    val proxyAuthChallenges: Int get() = internetProxy?.rejectedAuthAttempts ?: 0
    val proxyAcceptedTunnels: Int get() = internetProxy?.establishedTunnels ?: 0
    val proxyBytesRelayed: Long get() = internetProxy?.relayedBytes ?: 0

    /** Private interface IPs are shown only in the screen; never exported. */
    fun availableLocalIpAddresses(): List<String> {
        if (!isRunning || experiment.report.phase != HotspotPhase.ACTIVE) return emptyList()
        return LocalProxyInterfaces.candidates(applicationContext, wifiMonitor).map { it.displayIp }
    }

    /**
     * Called ONLY from the visible Activity after user joined Windows to
     * the local hotspot and selected its gateway IP. No wildcard listener.
     */
    fun startInternetProxy(selectedIp: String): String {
        if (!isRunning || experiment.report.phase != HotspotPhase.ACTIVE) {
            return "HOTSPOT_NOT_ACTIVE"
        }
        if (proxyRunning) return "PROXY_ALREADY_RUNNING"
        val observed = wifiMonitor.snapshot()
        if (!observed.validatedWifiVisible || observed.vpnDetected ||
            observed.defaultNetworkCellular == true || observed.defaultNetworkValidated == false ||
            observed.defaultNetworkPresent == false) {
            proxyStatusCode = "WIFI_UPSTREAM_UNSAFE"
            onStateChanged?.invoke()
            return proxyStatusCode
        }
        // The selected IP must currently be assigned to a non-upstream local
        // interface, with an admissible private subnet prefix.
        val candidate: LocalProxyInterface = LocalProxyInterfaces
            .candidates(applicationContext, wifiMonitor)
            .firstOrNull { it.displayIp == selectedIp }
            ?: run {
                proxyStatusCode = "HOTSPOT_GATEWAY_IP_NOT_FOUND"
                onStateChanged?.invoke()
                return proxyStatusCode
            }
        val newProxy = try {
            WifiConnectProxyServer(wifiMonitor, candidate) {
                main.post { onStateChanged?.invoke() }
            }
        } catch (_: Exception) {
            proxyStatusCode = "NO_VALIDATED_WIFI_FOR_PROXY"
            onStateChanged?.invoke()
            return proxyStatusCode
        }
        return try {
            newProxy.start()
            internetProxy = newProxy
            proxyStatusCode = "PROXY_LISTENING_WIFI_ONLY"
            onStateChanged?.invoke()
            notificationManager().notify(
                NOTIFICATION_ID,
                notification("HTTPS proxy active • Stop to end sharing")
            )
            proxyStatusCode
        } catch (_: Exception) {
            newProxy.stop()
            proxyStatusCode = "PROXY_BIND_FAILED"
            onStateChanged?.invoke()
            proxyStatusCode
        }
    }

    fun stopInternetProxy() {
        internetProxy?.stop()
        internetProxy = null
        proxyStatusCode = "PROXY_STOPPED_BY_USER"
        onStateChanged?.invoke()
        if (foreground) notificationManager().notify(
            NOTIFICATION_ID,
            notification("Local Wi-Fi active • HTTPS proxy off")
        )
    }


    private val watchdog = object : Runnable {
        override fun run() {
            if (!sessionStarted || shuttingDown) return
            experiment.refreshObservation()
            if (proxyRunning && internetProxy?.upstreamStillValid() != true) {
                stopProxyOnNetworkLoss()
            }
            if (sessionStarted && !shuttingDown) {
                main.postDelayed(this, 2500L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wifiMonitor = WifiUpstreamMonitor(applicationContext) {
            // Connectivity callbacks can arrive off-main; never query the
            // network synchronously inside the platform callback itself.
            main.post {
                if (sessionStarted && !shuttingDown) {
                    experiment.refreshObservation()
                    if (proxyRunning && internetProxy?.upstreamStillValid() != true) {
                        stopProxyOnNetworkLoss()
                    }
                    onStateChanged?.invoke()
                }
            }
        }
        experiment = LocalHotspotExperiment(
            applicationContext,
            { wifiMonitor.snapshot() },
            { onExperimentChanged() }
        )
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finish("USER_STOPPED")
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (!sessionStarted && !shuttingDown) startRequestedSession(intent)
            }
            else -> {
                // Never restore sharing implicitly after an OS process restart.
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRequestedSession(intent: Intent) {
        sessionStarted = true
        try {
            createNotificationChannel()
            val notification = notification("Starting local-only Wi-Fi link")
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foreground = true
            wifiMonitor.start()
            // Custom credentials are accepted only for Android 16+ using the public API.
            val custom = if (android.os.Build.VERSION.SDK_INT >= 36 &&
                intent.getBooleanExtra(EXTRA_CUSTOM_IDENTITY, false)) {
                HotspotIdentity(
                    intent.getStringExtra(EXTRA_SSID).orEmpty(),
                    intent.getStringExtra(EXTRA_PASSPHRASE).orEmpty()
                )
            } else null
            experiment.start(custom)
            main.removeCallbacks(watchdog)
            main.postDelayed(watchdog, 2500L)
            onStateChanged?.invoke()
        } catch (_: RuntimeException) {
            lastResult = LocalHotspotReport(
                phase = HotspotPhase.FAILED,
                reasonCode = "FOREGROUND_SERVICE_START_FAILED"
            )
            finish("SERVICE_START_FAILED")
        }
    }

    private fun stopProxyOnNetworkLoss() {
        internetProxy?.stop()
        internetProxy = null
        proxyStatusCode = "PROXY_STOPPED_UPSTREAM_LOST"
        onStateChanged?.invoke()
    }

    private fun onExperimentChanged() {
        lastResult = experiment.report
        onStateChanged?.invoke()
        if (!sessionStarted || shuttingDown) return
        when (experiment.report.phase) {
            HotspotPhase.ACTIVE -> {
                if (foreground) {
                    notificationManager().notify(
                        NOTIFICATION_ID,
                        notification(if (proxyRunning) "HTTPS proxy active • Stop to disconnect" else "Local Wi-Fi active • Internet forwarding off")
                    )
                }
            }
            HotspotPhase.FAILED, HotspotPhase.STOPPED -> finish("SESSION_FINISHED")
            else -> Unit
        }
    }

    private fun finish(reasonCode: String) {
        if (shuttingDown) return
        shuttingDown = true
        sessionStarted = false
        main.removeCallbacks(watchdog)
        internetProxy?.stop()
        internetProxy = null
        proxyStatusCode = "PROXY_STOPPED_WITH_HOTSPOT"
        if (::experiment.isInitialized) {
            experiment.stop(reasonCode)
            lastResult = experiment.report
        }
        if (::wifiMonitor.isInitialized) wifiMonitor.stop()
        if (foreground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foreground = false
        }
        onStateChanged?.invoke()
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swipe-away means the user has dismissed the application: clean up.
        finish("APP_TASK_REMOVED")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        finish("SERVICE_DESTROYED")
        onStateChanged = null
        super.onDestroy()
    }

    private fun notificationManager() =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createNotificationChannel() {
        notificationManager().createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "WiFiBridge local connection",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Active local Wi-Fi experiment; no Internet forwarding" }
        )
    }

    private fun notification(message: String): Notification {
        val stopIntent = Intent(this, HotspotSessionService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 11, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 12, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("WiFiBridge local hotspot")
            .setContentText(message)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    companion object {
        const val ACTION_START = "org.wifibridge.app.START_LOCAL_HOTSPOT"
        const val EXTRA_CUSTOM_IDENTITY = "org.wifibridge.app.extra.CUSTOM_IDENTITY"
        const val EXTRA_SSID = "org.wifibridge.app.extra.SSID"
        const val EXTRA_PASSPHRASE = "org.wifibridge.app.extra.PASSPHRASE"
        const val ACTION_STOP = "org.wifibridge.app.STOP_LOCAL_HOTSPOT"
        private const val CHANNEL_ID = "wifibridge_local_link"
        private const val NOTIFICATION_ID = 402

        /** In-memory only; excludes hotspot credentials. */
        @Volatile var lastResult: LocalHotspotReport = LocalHotspotReport()
            private set
    }
}
