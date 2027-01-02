package com.example.odumonitor.data.repository

import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

/** Single process-wide poller shared by the foreground service and dashboard UI. */
object OduTelemetryHub {

    private const val TAG = "OduTelemetryHub"
    private val hubScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val uiPollerCount = AtomicInteger(0)
    private val fetchMutex = Mutex()

    @Volatile
    private var serviceActive: Boolean = false

    @Volatile
    private var uiIntervalMs: Long = 3_000L

    @Volatile
    private var repository: OduRepository? = null

    @Volatile
    private var appContext: Context? = null

    private var pollingJob: Job? = null
    private val lock = Any()

    private val _latestSignal = MutableStateFlow<OduSignalState?>(null)
    val latestSignal: StateFlow<OduSignalState?> = _latestSignal.asStateFlow()

    // Throttled separately so Glance widgets do not re-render on every 3s UI poll.
    private val _widgetSignal = MutableStateFlow<OduSignalState?>(null)
    val widgetSignal: StateFlow<OduSignalState?> = _widgetSignal.asStateFlow()

    private fun ensureRepository(context: Context): OduRepository {
        val ctx = context.applicationContext
        appContext = ctx
        return repository ?: synchronized(lock) {
            repository ?: AppContainer.get(ctx).repository.also { repository = it }
        }
    }

    fun acquireUi(context: Context, intervalMs: Long) {
        ensureRepository(context)
        uiIntervalMs = intervalMs.coerceIn(1_000L, 60_000L)
        uiPollerCount.incrementAndGet()
        ensureLoopState()
    }

    fun setUiInterval(intervalMs: Long) {
        uiIntervalMs = intervalMs.coerceIn(1_000L, 60_000L)
    }

    fun releaseUi() {
        val next = uiPollerCount.decrementAndGet()
        if (next < 0) uiPollerCount.set(0)
        ensureLoopState()
    }

    fun setServiceActive(context: Context, active: Boolean) {
        ensureRepository(context)
        serviceActive = active
        ensureLoopState()
    }

    suspend fun refreshNow(context: Context, forceSlowRefresh: Boolean = true): OduSignalState {
        val repo = ensureRepository(context)
        return fetchMutex.withLock {
            val fresh = repo.fetchCurrentSignalOnce(forceSlowRefresh = forceSlowRefresh)
            _latestSignal.value = fresh
            fresh
        }
    }

    fun publishSignal(state: OduSignalState) {
        _latestSignal.value = state
    }

    fun publishWidgetSignal(state: OduSignalState) {
        _widgetSignal.value = state
    }

    suspend fun resetAuthSession(context: Context) {
        ensureRepository(context).resetAuthSession()
    }

    private fun ensureLoopState() {
        synchronized(lock) {
            val shouldRun = uiPollerCount.get() > 0 || serviceActive
            if (shouldRun && pollingJob?.isActive != true) {
                val repo = repository ?: return
                val powerManager = appContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pollingJob = hubScope.launch {
                    var consecutiveOfflinePolls = 0
                    while (isActive && (uiPollerCount.get() > 0 || serviceActive)) {
                        val state = try {
                            fetchMutex.withLock {
                                val fetched = repo.fetchCurrentSignalOnce()
                                _latestSignal.value = fetched
                                fetched
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (appContext != null) {
                                runCatching { Log.e(TAG, "Unexpected telemetry poll error", e) }
                            }
                            delay(5_000L)
                            continue
                        }

                        val delayMs = if (uiPollerCount.get() > 0) {
                            consecutiveOfflinePolls = 0
                            uiIntervalMs
                        } else if (state.isConnected) {
                            consecutiveOfflinePolls = 0
                            val screenOn = powerManager?.isInteractive ?: true
                            if (screenOn) 3_000L else 15_000L
                        } else {
                            consecutiveOfflinePolls++
                            when (consecutiveOfflinePolls) {
                                1 -> 3_000L
                                2 -> 10_000L
                                3 -> 20_000L
                                else -> 30_000L
                            }
                        }
                        delay(delayMs)
                    }
                }
            } else if (!shouldRun) {
                pollingJob?.cancel()
                pollingJob = null
            }
        }
    }
}
