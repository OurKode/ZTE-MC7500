package com.example.odumonitor.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.widget.OduCompactWidget
import com.example.odumonitor.widget.OduDetailedWidget

class OduSyncWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val repository = OduRepository(appContext)
            val fresh = repository.fetchCurrentSignalOnce()
            OduTelemetryHub.publishSignal(fresh)
            
            // Trigger Glance widget redraw
            OduCompactWidget().updateAll(appContext)
            OduDetailedWidget().updateAll(appContext)
            
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Do not aggressively retry when away from the router LAN.
            Result.success()
        }
    }
}
