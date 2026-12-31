package com.example.odumonitor.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object WidgetUpdateManager {
    private const val WORK_NAME = "OduWidgetSyncWork"
    private const val IMMEDIATE_WORK_NAME = "OduWidgetImmediateSyncWork"

    fun scheduleWidgetUpdates(
        context: Context,
        intervalMinutes: Int,
        replaceExisting: Boolean = true,
        triggerImmediate: Boolean = true
    ) {
        val workManager = WorkManager.getInstance(context)
        if (intervalMinutes <= 0) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        // WorkManager minimum periodic interval is 15 minutes
        val safeInterval = intervalMinutes.coerceAtLeast(15)
        val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<OduSyncWorker>(
            safeInterval.toLong(),
            TimeUnit.MINUTES
        ).setConstraints(networkConstraints).build()

        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            policy,
            request
        )

        if (triggerImmediate) {
            // Trigger immediate sync so widget updates immediately without waiting for interval
            triggerImmediateSync(context)
        }
    }

    fun cancelPeriodicUpdates(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun triggerImmediateSync(context: Context) {
        val workManager = WorkManager.getInstance(context)
        val immediateRequest = OneTimeWorkRequestBuilder<OduSyncWorker>().build()
        workManager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            immediateRequest
        )
    }
}
