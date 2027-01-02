package com.example.odumonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.odumonitor.di.AppContainer

/** Restarts the foreground poller after reboot or package replacement. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        if (!AppContainer.get(context).widgetPreferences.getNotificationConfig().isServiceEnabled) return
        try {
            OduMonitorService.startService(context)
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to restart monitor service on boot", e)
        } catch (e: IllegalStateException) {
            // Covers ForegroundServiceStartNotAllowedException on API 31+.
            Log.w(TAG, "Unable to restart monitor service on boot", e)
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
