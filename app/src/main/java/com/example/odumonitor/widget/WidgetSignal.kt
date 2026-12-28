package com.example.odumonitor.widget

import android.content.Context
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.data.repository.OduTelemetryHub

/**
 * One telemetry read for a widget, contained.
 *
 * A widget that throws shows the launcher's error layout, so nothing is allowed to
 * escape from here. The repository already reports an unreachable ODU as offline
 * state; this catch covers the rest (database, keystore, a mapping bug).
 *
 * Reads the in-memory [OduTelemetryHub.latestSignal] cache rather than SQLite
 * history because `signal_history` does not persist auth status, quota, WAN IP,
 * CPU temp, or packet counters. Returning a partial DB row made logged-in widgets
 * render as GUEST.
 */
private const val WIDGET_CACHE_FRESH_MS = 10_000L

internal suspend fun loadWidgetSignal(
    context: Context,
    forceNetwork: Boolean = false
): OduSignalState = runCatching {
    if (!forceNetwork) {
        val cached = OduTelemetryHub.latestSignal.value
        if (cached != null && System.currentTimeMillis() - cached.lastUpdated <= WIDGET_CACHE_FRESH_MS) {
            return@runCatching cached
        }
    }
    val repository = OduRepository(context.applicationContext)
    val fresh = repository.fetchCurrentSignalOnce()
    OduTelemetryHub.publishSignal(fresh)
    fresh
}.getOrElse { error ->
    OduSignalState(
        isConnected = false,
        connectionType = context.getString(R.string.repo_disconnected),
        provider = context.getString(R.string.repo_offline_provider),
        errorMessage = error.message,
        lastUpdated = System.currentTimeMillis()
    )
}
