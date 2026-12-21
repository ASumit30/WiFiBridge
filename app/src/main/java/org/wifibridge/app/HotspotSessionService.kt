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
    private var sessionStarted = false
    private var shuttingDown = false
    private var foreground = false

    /** Only the actively bound Activity may register a listener. */
    var onStateChanged: (() -> Unit)? = null

    val isRunning: Boolean get() = sessionStarted && !shuttingDown
    val report: LocalHotspotReport get() = experiment.report
    val details: HotspotConnectionDetails? get() = if (isRunning) experiment.details else null

    private val watchdog = object : Runnable {
        override fun run() {
            if (!sessionStarted || shuttingDown) return
            experiment.refreshObservation()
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
                if (!sessionStarted && !shuttingDown) startRequestedSession()
            }
            else -> {
                // Never restore sharing implicitly after an OS process restart.
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRequestedSession() {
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
            experiment.start()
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

    private fun onExperimentChanged() {
        lastResult = experiment.report
        onStateChanged?.invoke()
        if (!sessionStarted || shuttingDown) return
        when (experiment.report.phase) {
            HotspotPhase.ACTIVE -> {
                if (foreground) {
                    notificationManager().notify(
                        NOTIFICATION_ID,
                        notification("Local connection active • Internet forwarding off")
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
        const val ACTION_STOP = "org.wifibridge.app.STOP_LOCAL_HOTSPOT"
        private const val CHANNEL_ID = "wifibridge_local_link"
        private const val NOTIFICATION_ID = 402

        /** In-memory only; excludes hotspot credentials. */
        @Volatile var lastResult: LocalHotspotReport = LocalHotspotReport()
            private set
    }
}
