package com.example.odumonitor

import android.app.Application
import android.content.ComponentCallbacks2
import android.database.sqlite.SQLiteDatabase
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.notification.OduNotificationManager
import com.example.odumonitor.service.OduMonitorService
import com.example.odumonitor.worker.WidgetUpdateManager

class OduApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = AppContainer.get(this).widgetPreferences

        // Initialize notification channels
        OduNotificationManager(this)

        val notifConfig = prefs.getNotificationConfig()
        val widgetConfig = prefs.getWidgetConfig()
        if (notifConfig.isServiceEnabled) {
            // OduMonitorService already polls and refreshes placed Glance widgets;
            // cancel redundant periodic WorkManager work to avoid idle worker threads.
            WidgetUpdateManager.cancelPeriodicUpdates(this)
            runCatching {
                OduMonitorService.startService(this)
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
}
