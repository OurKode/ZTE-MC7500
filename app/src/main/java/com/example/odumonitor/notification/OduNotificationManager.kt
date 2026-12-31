package com.example.odumonitor.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.odumonitor.MainActivity
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.util.LocaleHelper
import java.util.Locale

class OduNotificationManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val foregroundPendingIntent: PendingIntent by lazy { openAppIntent(0) }

    private fun lctx(): Context = LocaleHelper.wrap(context)

    companion object {
        const val CHANNEL_ID_MONITOR = "odu_monitor_service_channel"
        const val CHANNEL_ID_ALERTS = "odu_alerts_channel"

        const val NOTIFICATION_ID_FOREGROUND = 1001
        const val NOTIFICATION_ID_BAND_ALERT = 1002
        const val NOTIFICATION_ID_WAN_ALERT = 1003
        const val NOTIFICATION_ID_OFFLINE_ALERT = 1004

        private const val COLOR_PRIMARY = 0xFF0284C7.toInt()
        private const val COLOR_GOOD = 0xFF16A34A.toInt()
        private const val COLOR_POOR = 0xFFDC2626.toInt()

        fun formatSpeed(bytesPerSec: Long): String {
            if (bytesPerSec <= 0) return "0 Mbps"
            val bitsPerSec = bytesPerSec * 8.0
            return when {
                bitsPerSec >= 1_000_000_000.0 -> String.format(Locale.US, "%.2f Gbps", bitsPerSec / 1_000_000_000.0)
                bitsPerSec >= 1_000_000.0 -> String.format(Locale.US, "%.1f Mbps", bitsPerSec / 1_000_000.0)
                bitsPerSec >= 1_000.0 -> String.format(Locale.US, "%.1f Kbps", bitsPerSec / 1_000.0)
                else -> String.format(Locale.US, "%.0f bps", bitsPerSec)
            }
        }

        private fun normalizeBand(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed == "-") return null
            return when {
                trimmed.startsWith("LTE BAND ", ignoreCase = true) ->
                    "B" + trimmed.substringAfter("LTE BAND ", "").trim()
                trimmed.startsWith("BAND ", ignoreCase = true) ->
                    "B" + trimmed.substringAfter("BAND ", "").trim()
                else -> trimmed
            }
        }

        private fun formatBandSummary(state: OduSignalState): String? {
            val parts = listOfNotNull(
                normalizeBand(state.nrBand),
                normalizeBand(state.lteBand)
            )
            return if (parts.isEmpty()) null else parts.joinToString(" + ")
        }
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val resCtx = lctx()
            val monitorChannel = NotificationChannel(
                CHANNEL_ID_MONITOR,
                resCtx.getString(R.string.notif_channel_monitor_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = resCtx.getString(R.string.notif_channel_monitor_desc)
                setShowBadge(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ID_ALERTS,
                resCtx.getString(R.string.notif_channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = resCtx.getString(R.string.notif_channel_alerts_desc)
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(monitorChannel)
            notificationManager.createNotificationChannel(alertsChannel)
        }
    }

    private fun openAppIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Lightweight key matching all displayed fields of [buildForegroundNotification]. */
    fun foregroundNotificationKey(state: OduSignalState): String {
        if (!state.isConnected) return "offline"
        val bandSummary = formatBandSummary(state).orEmpty()
        val speedPart = if (state.trafficAvailable) {
            "${formatSpeed(state.downloadSpeedBps)}|${formatSpeed(state.uploadSpeedBps)}"
        } else {
            ""
        }
        return "${state.provider}|${state.connectionType}|$bandSummary|$speedPart|" +
            "${state.nrRsrp}|${state.nrSinr.toInt()}|${state.lteRsrp}|${state.lteSinr.toInt()}|${state.wanIp.orEmpty()}"
    }

    fun buildForegroundNotification(state: OduSignalState): Notification {
        val resCtx = lctx()
        val bandSummary = if (state.isConnected) formatBandSummary(state) else null

        val title = if (state.isConnected) {
            resCtx.getString(R.string.notif_online_title, state.provider, state.connectionType)
        } else {
            resCtx.getString(R.string.notif_offline_title)
        }

        val primaryRsrp = when {
            state.nrRsrp != 0 -> "${state.nrRsrp} dBm"
            state.lteRsrp != 0 -> "${state.lteRsrp} dBm"
            else -> null
        }

        val collapsedText = if (state.isConnected) {
            when {
                state.trafficAvailable -> {
                    val speed = "↓ ${formatSpeed(state.downloadSpeedBps)} · ↑ ${formatSpeed(state.uploadSpeedBps)}"
                    if (primaryRsrp != null) "$speed · $primaryRsrp" else speed
                }
                state.nrRsrp != 0 -> "5G ${state.nrRsrp} dBm · SINR ${state.nrSinr.toInt()} dB"
                state.lteRsrp != 0 -> "4G ${state.lteRsrp} dBm · SINR ${state.lteSinr.toInt()} dB"
                else -> bandSummary ?: resCtx.getString(R.string.status_online)
            }
        } else {
            resCtx.getString(R.string.notif_connecting)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_MONITOR)
            .setContentTitle(title)
            .setContentText(collapsedText)
            .setSmallIcon(R.drawable.ic_stat_signal)
            .setColor(if (state.isConnected) COLOR_PRIMARY else COLOR_POOR)
            .setContentIntent(foregroundPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        if (!bandSummary.isNullOrBlank()) {
            builder.setSubText(bandSummary)
        }

        if (state.isConnected) {
            val detailLines = mutableListOf<String>()
            if (state.trafficAvailable) {
                detailLines.add("↓ ${formatSpeed(state.downloadSpeedBps)} · ↑ ${formatSpeed(state.uploadSpeedBps)}")
            }
            if (state.nrRsrp != 0) {
                detailLines.add("5G ${state.nrRsrp} dBm · SINR ${state.nrSinr.toInt()} dB")
            }
            if (state.lteRsrp != 0) {
                detailLines.add("4G ${state.lteRsrp} dBm · SINR ${state.lteSinr.toInt()} dB")
            }
            if (!state.wanIp.isNullOrBlank()) {
                detailLines.add("WAN ${state.wanIp}")
            }
            if (detailLines.size > 1) {
                builder.setStyle(
                    NotificationCompat.BigTextStyle().bigText(detailLines.joinToString("\n"))
                )
            }
        }

        return builder.build()
    }

    fun sendBandChangeAlert(oldBand: String, newBand: String, is5g: Boolean) {
        val resCtx = lctx()
        val tech = if (is5g) "5G NR" else "4G LTE"
        val cleanNew = normalizeBand(newBand) ?: newBand
        val cleanOld = normalizeBand(oldBand) ?: oldBand
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(resCtx.getString(R.string.notif_band_changed_title, tech, cleanNew))
            .setContentText(resCtx.getString(R.string.notif_band_changed_body, cleanOld))
            .setSmallIcon(R.drawable.ic_stat_signal)
            .setColor(COLOR_PRIMARY)
            .setContentIntent(openAppIntent(NOTIFICATION_ID_BAND_ALERT))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        notificationManager.notify(NOTIFICATION_ID_BAND_ALERT, notification)
    }

    fun sendWanIpChangeAlert(oldIp: String, newIp: String) {
        val resCtx = lctx()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(resCtx.getString(R.string.notif_wan_changed_title))
            .setContentText(resCtx.getString(R.string.notif_wan_changed_body, newIp, oldIp))
            .setSmallIcon(R.drawable.ic_stat_signal)
            .setColor(COLOR_PRIMARY)
            .setContentIntent(openAppIntent(NOTIFICATION_ID_WAN_ALERT))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        notificationManager.notify(NOTIFICATION_ID_WAN_ALERT, notification)
    }

    fun sendOduOfflineAlert(reason: String) {
        val resCtx = lctx()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(resCtx.getString(R.string.notif_lost_title))
            .setContentText(resCtx.getString(R.string.notif_lost_body, reason))
            .setSmallIcon(R.drawable.ic_stat_signal)
            .setColor(COLOR_POOR)
            .setContentIntent(openAppIntent(NOTIFICATION_ID_OFFLINE_ALERT))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        notificationManager.notify(NOTIFICATION_ID_OFFLINE_ALERT, notification)
    }

    fun sendOduOnlineAlert(provider: String, type: String) {
        val resCtx = lctx()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(resCtx.getString(R.string.notif_back_online_title, provider, type))
            .setContentText(resCtx.getString(R.string.notif_back_online_body))
            .setSmallIcon(R.drawable.ic_stat_signal)
            .setColor(COLOR_GOOD)
            .setContentIntent(openAppIntent(NOTIFICATION_ID_OFFLINE_ALERT))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        notificationManager.notify(NOTIFICATION_ID_OFFLINE_ALERT, notification)
    }
}
