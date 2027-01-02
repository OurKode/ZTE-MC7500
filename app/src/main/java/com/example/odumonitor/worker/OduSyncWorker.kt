package com.example.odumonitor.worker

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.widget.OduCompactWidget
import com.example.odumonitor.widget.OduDetailedWidget

class OduSyncWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val manager = GlanceAppWidgetManager(appContext)
            val hasCompact = manager.getGlanceIds(OduCompactWidget::class.java).isNotEmpty()
            val hasDetailed = manager.getGlanceIds(OduDetailedWidget::class.java).isNotEmpty()
            if (!hasCompact && !hasDetailed) {
                return Result.success()
            }

            val fresh = OduTelemetryHub.refreshNow(appContext, forceSlowRefresh = false)
            OduTelemetryHub.publishWidgetSignal(fresh)

            if (hasCompact) {
                OduCompactWidget().updateAll(appContext)
            }
            if (hasDetailed) {
                OduDetailedWidget().updateAll(appContext)
            }

            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Do not aggressively retry when away from the router LAN.
            Result.success()
        }
    }
}
