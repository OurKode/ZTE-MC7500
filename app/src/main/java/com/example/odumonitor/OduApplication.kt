package com.example.odumonitor

import android.app.Application
import android.content.ComponentCallbacks2
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.notification.OduNotificationManager
import com.example.odumonitor.service.OduMonitorService
import com.example.odumonitor.worker.WidgetUpdateManager

class OduApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = AppContainer.get(this).widgetPreferences

        OduNotificationManager(this)

        val notifConfig = prefs.getNotificationConfig()
        val widgetConfig = prefs.getWidgetConfig()
        if (notifConfig.isServiceEnabled) {
            WidgetUpdateManager.cancelPeriodicUpdates(this)
            try {
                OduMonitorService.startService(this)
            } catch (e: SecurityException) {
                Log.w(TAG, "Unable to start monitor service", e)
            } catch (e: IllegalStateException) {
                // Covers ForegroundServiceStartNotAllowedException on API 31+.
                Log.w(TAG, "Unable to start monitor service", e)
            }
        } else {
            WidgetUpdateManager.scheduleWidgetUpdates(
                this,
                widgetConfig.updateIntervalMinutes,
                replaceExisting = false,
                triggerImmediate = false
            )
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            SQLiteDatabase.releaseMemory()
        }
    }

    private companion object {
        const val TAG = "OduApplication"
    }
}
