package com.example.odumonitor.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.example.odumonitor.R
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.notification.OduNotificationManager
import com.example.odumonitor.util.runCatchingCancellable
import com.example.odumonitor.widget.OduCompactWidget
import com.example.odumonitor.widget.OduDetailedWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class OduMonitorService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var widgetPrefs: WidgetPreferences
    private lateinit var notificationManager: OduNotificationManager

    private var previousState: OduSignalState? = null
    private var lastNotificationKey: String? = null
    private var lastWidgetUpdateMs: Long = 0L
    private var consecutiveOfflineCount: Int = 0
    private var offlineAlertSent: Boolean = false

    companion object {
        private const val TAG = "OduMonitorService"
        private const val ACTION_START = "ACTION_START"
        private const val ACTION_STOP = "ACTION_STOP"
        private const val WIDGET_UPDATE_MIN_INTERVAL_MS = 30_000L
        private const val OFFLINE_CONFIRM_THRESHOLD = 3

        fun startService(context: Context) {
            val intent = Intent(context, OduMonitorService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, OduMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        widgetPrefs = AppContainer.get(applicationContext).widgetPreferences
        notificationManager = OduNotificationManager(applicationContext)

        val cached = OduTelemetryHub.latestSignal.value ?: OduSignalState(
            isConnected = false,
            connectionType = getString(R.string.service_connecting),
            provider = "ZTE MC7500"
        )
        previousState = cached

        val initialNotif = notificationManager.buildForegroundNotification(cached)
        lastNotificationKey = notificationManager.foregroundNotificationKey(cached)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    OduNotificationManager.NOTIFICATION_ID_FOREGROUND,
                    initialNotif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(OduNotificationManager.NOTIFICATION_ID_FOREGROUND, initialNotif)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to enter foreground", e)
            stopSelf()
            return
        } catch (e: IllegalStateException) {
            // Covers ForegroundServiceStartNotAllowedException on API 31+.
            Log.w(TAG, "Unable to enter foreground", e)
            stopSelf()
            return
        }

        startTelemetryMonitoring()
    }

    private fun startTelemetryMonitoring() {
        OduTelemetryHub.setServiceActive(applicationContext, true)
        serviceScope.launch {
            OduTelemetryHub.latestSignal.filterNotNull().collect { newState ->
                handleStateChange(newState)
            }
        }
    }

    private suspend fun handleStateChange(newState: OduSignalState) {
        val config = widgetPrefs.getNotificationConfig()
        val prev = previousState

        if (prev != null) {
            // Debounce offline alerts to ignore transient single-poll drops.
            if (!newState.isConnected) {
                consecutiveOfflineCount++
                if (config.notifyOduOffline &&
                    !offlineAlertSent &&
                    consecutiveOfflineCount >= OFFLINE_CONFIRM_THRESHOLD
                ) {
                    offlineAlertSent = true
                    notificationManager.sendOduOfflineAlert(
                        newState.errorMessage ?: getString(R.string.service_connection_lost)
                    )
                }
            } else {
                consecutiveOfflineCount = 0
                if (offlineAlertSent) {
                    offlineAlertSent = false
                    if (config.notifyOduOffline) {
                        notificationManager.sendOduOnlineAlert(newState.provider, newState.connectionType)
                    }
                }
            }

            if (newState.isConnected && config.notifyBandChange) {
                if (prev.nrBand != "-" && newState.nrBand != "-" && prev.nrBand != newState.nrBand) {
                    notificationManager.sendBandChangeAlert(prev.nrBand, newState.nrBand, is5g = true)
                }
                if (prev.lteBand != "-" && newState.lteBand != "-" && prev.lteBand != newState.lteBand) {
                    notificationManager.sendBandChangeAlert(prev.lteBand, newState.lteBand, is5g = false)
                }
            }

            if (newState.isConnected && config.notifyWanIpChange) {
                val oldIp = prev.wanIp
                val newIp = newState.wanIp
                if (!oldIp.isNullOrBlank() && !newIp.isNullOrBlank() && oldIp != newIp) {
                    notificationManager.sendWanIpChangeAlert(oldIp, newIp)
                }
            }
        }

        previousState = newState

        val notifKey = notificationManager.foregroundNotificationKey(newState)
        if (notifKey != lastNotificationKey) {
            lastNotificationKey = notifKey
            val updatedNotif = notificationManager.buildForegroundNotification(newState)
            val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notifManager.notify(OduNotificationManager.NOTIFICATION_ID_FOREGROUND, updatedNotif)
        }

        // Sync with Glance widgets on meaningful changes or every 30s, skipping any
        // widget type that is not actually placed on the homescreen.
        val autoWidgetSyncEnabled = widgetPrefs.getWidgetConfig().updateIntervalMinutes > 0
        if (autoWidgetSyncEnabled) {
            val now = System.currentTimeMillis()
            val meaningfulChange = prev == null ||
                prev.isConnected != newState.isConnected ||
                prev.nrBand != newState.nrBand ||
                prev.lteBand != newState.lteBand ||
                prev.wanIp != newState.wanIp
            if (meaningfulChange || now - lastWidgetUpdateMs >= WIDGET_UPDATE_MIN_INTERVAL_MS) {
                lastWidgetUpdateMs = now
                runCatchingCancellable {
                    val manager = GlanceAppWidgetManager(applicationContext)
                    val hasCompact = manager.getGlanceIds(OduCompactWidget::class.java).isNotEmpty()
                    val hasDetailed = manager.getGlanceIds(OduDetailedWidget::class.java).isNotEmpty()
                    if (hasCompact || hasDetailed) {
                        OduTelemetryHub.publishWidgetSignal(newState)
                        if (hasCompact) {
                            OduCompactWidget().updateAll(applicationContext)
                        }
                        if (hasDetailed) {
                            OduDetailedWidget().updateAll(applicationContext)
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        OduTelemetryHub.setServiceActive(applicationContext, false)
        super.onDestroy()
        serviceScope.cancel()
    }
}
