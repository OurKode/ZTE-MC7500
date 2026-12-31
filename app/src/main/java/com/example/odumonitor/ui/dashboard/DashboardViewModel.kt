package com.example.odumonitor.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorLayoutSnapshot
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.MonitorPresets
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.UiPreferences
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.local.applyMonitorPreset
import com.example.odumonitor.data.local.commitStructuralMonitorEdit
import com.example.odumonitor.data.local.needsTimeSeriesHistory
import com.example.odumonitor.data.local.normalizeMonitorCardOrder
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.data.update.AppUpdateService
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.service.OduMonitorService
import com.example.odumonitor.worker.WidgetUpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DashboardUiState(
    val signalState: OduSignalState = OduSignalState(
        isConnected = false,
        connectionType = "Disconnected",
        provider = "ODU offline",
        errorMessage = "Checking connection to the ODU..."
    ),
    val signalHistory: List<OduSignalState> = emptyList(),
    val pollingIntervalMs: Long = 3000L,
    val chartTimeRange: ChartTimeRange = ChartTimeRange.FIVE_MINUTES,
    val selected5gMetric: String = "SINR",
    val selected4gMetric: String = "SINR",
    val selectedTab: Int = 0,
    val collapsedCards: Set<String> = emptySet(),
    val cardOrder: List<String> = MonitorCard.defaultOrder,
    val hiddenCards: Set<String> = emptySet(),
    val hiddenGatewayMetrics: Set<String> = emptySet(),
    val activeMonitorPreset: MonitorPreset = MonitorPreset.DAILY,
    val customMonitorSnapshot: MonitorLayoutSnapshot? = null,
    val nrChartStyle: SignalChartStyle = SignalChartStyle.LINE,
    val lteChartStyle: SignalChartStyle = SignalChartStyle.LINE,
    val trafficChartStyle: TrafficChartStyle = TrafficChartStyle.LINE,
    val historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
    val saveHistoryToStorage: Boolean = true,
    val storageStats: StorageStats = StorageStats(),
    val isRefreshing: Boolean = true,
    val appearanceConfig: AppearanceConfig = AppearanceConfig(),
    val widgetConfig: WidgetConfig = WidgetConfig(),
    val routerCredentials: RouterCredentials = RouterCredentials(),
    val notificationConfig: NotificationConfig = NotificationConfig(),
    val loginStatusMessage: String? = null,
    val loginStatusSuccess: Boolean? = null,
    val isTestingLogin: Boolean = false,
    val isExecutingRadioCommand: Boolean = false,
    val radioCommandMessage: String? = null,
    val radioCommandSucceeded: Boolean? = null,
    val radioSuccessDialogMessage: String? = null,
    val appUpdateState: AppUpdateState = AppUpdateState.Idle,
    val isUpdateBannerDismissed: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val supportedBands: com.example.odumonitor.data.remote.RouterBandCapabilities = com.example.odumonitor.data.remote.RouterBandCapabilities()
)

class DashboardViewModel(
    private val context: Context,
    private val repository: OduRepository = AppContainer.get(context).repository,
    private val widgetPrefs: WidgetPreferences = AppContainer.get(context).widgetPreferences
) : ViewModel() {

    private val initialUiPrefs = widgetPrefs.getUiPreferences()
    private val initialSaveHistoryToStorage = repository.isHistoryStorageEnabled()
    private val updateService = AppUpdateService()

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            pollingIntervalMs = initialUiPrefs.pollingIntervalMs,
            chartTimeRange = ChartTimeRange.clampForStorageMode(
                initialUiPrefs.chartTimeRange,
                initialSaveHistoryToStorage
            ),
            selected5gMetric = initialUiPrefs.selected5gMetric,
            selected4gMetric = initialUiPrefs.selected4gMetric,
            selectedTab = initialUiPrefs.lastSelectedTab,
            collapsedCards = initialUiPrefs.collapsedCards,
            cardOrder = normalizeMonitorCardOrder(initialUiPrefs.cardOrder),
            hiddenCards = initialUiPrefs.hiddenCards,
            hiddenGatewayMetrics = initialUiPrefs.hiddenGatewayMetrics,
            activeMonitorPreset = initialUiPrefs.activeMonitorPreset,
            customMonitorSnapshot = initialUiPrefs.customSnapshot,
            nrChartStyle = initialUiPrefs.nrChartStyle,
            lteChartStyle = initialUiPrefs.lteChartStyle,
            trafficChartStyle = initialUiPrefs.trafficChartStyle,
            historyRetention = repository.getHistoryRetention(),
            saveHistoryToStorage = initialSaveHistoryToStorage,
            appearanceConfig = widgetPrefs.getAppearanceConfig(),
            widgetConfig = widgetPrefs.getWidgetConfig(),
            routerCredentials = widgetPrefs.getRouterCredentials(),
            notificationConfig = widgetPrefs.getNotificationConfig()
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var rangeLoadJob: Job? = null
    private var refreshJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var isUiStarted: Boolean = false
    private var lastRadioActionFinishedAtMs: Long = 0L

    private companion object {
        const val OTA_AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        const val BAND_CAPS_RETRY_COOLDOWN_MS = 5L * 60L * 1000L
        const val RADIO_ACTION_COOLDOWN_MS = 2_000L
    }

    /**
     * Attaches the UI poller while the app is visible. Background ODU logging continues
     * independently via [OduMonitorService] keeping `OduTelemetryHub.serviceActive = true`.
     */
    fun onUiStarted() {
        if (isUiStarted) return
        isUiStarted = true
        OduTelemetryHub.acquireUi(context, _uiState.value.pollingIntervalMs)
        startPolling()
    }

    /**
     * Releases the UI poller and chart history list when backgrounded so the hub can
     * enter screen-off cadence / offline backoff and stop waking the UI collector.
     */
    fun onUiStopped() {
        if (!isUiStarted) return
        isUiStarted = false
        pollingJob?.cancel()
        pollingJob = null
        rangeLoadJob?.cancel()
        rangeLoadJob = null
        OduTelemetryHub.releaseUi()
        _uiState.update { state ->
            if (state.signalHistory.isNotEmpty()) state.copy(signalHistory = emptyList()) else state
        }
    }

    fun startPolling() {
        pollingJob?.cancel()
        OduTelemetryHub.setUiInterval(_uiState.value.pollingIntervalMs)
        pollingJob = viewModelScope.launch {
            OduTelemetryHub.latestSignal.filterNotNull().collect { newState ->
                if (newState.isConnected && !_uiState.value.supportedBands.isPopulated) {
                    ensureSupportedBandsLoaded()
                }
                val currentState = _uiState.value
                val activeRange = currentState.chartTimeRange
                val requiresHistory = currentState.needsHistoryForSignal(newState)
                val updatedHistory = if (requiresHistory) {
                    loadHistoryForActiveRange(activeRange, newState)
                } else {
                    emptyList()
                }
                _uiState.update { state ->
                    if (state.chartTimeRange == activeRange) {
                        state.copy(
                            signalState = newState,
                            signalHistory = if (state.needsHistoryForSignal(newState)) updatedHistory else emptyList(),
                            isRefreshing = false
                        )
                    } else {
                        state.copy(
                            signalState = newState,
                            isRefreshing = false
                        )
                    }
                }
            }
        }
    }

    init {
        refreshStorageStats()
        val elapsedSinceLastCheck = System.currentTimeMillis() - widgetPrefs.getLastOtaCheckMs()
        if (elapsedSinceLastCheck >= OTA_AUTO_CHECK_INTERVAL_MS) {
            checkForAppUpdate(silent = true)
        }
    }

    override fun onCleared() {
        onUiStopped()
        super.onCleared()
    }

    private fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = repository.getStorageStats()
            _uiState.update { it.copy(storageStats = stats) }
        }
    }

    private fun localizedContext(): Context = com.example.odumonitor.util.LocaleHelper.wrap(context)

    private fun persistCurrentUiPreferences(state: DashboardUiState = _uiState.value) {
        widgetPrefs.saveUiPreferences(
            UiPreferences(
                pollingIntervalMs = state.pollingIntervalMs,
                chartTimeRange = state.chartTimeRange,
                selected5gMetric = state.selected5gMetric,
                selected4gMetric = state.selected4gMetric,
                lastSelectedTab = state.selectedTab,
                collapsedCards = state.collapsedCards,
                cardOrder = state.cardOrder,
                hiddenCards = state.hiddenCards,
                hiddenGatewayMetrics = state.hiddenGatewayMetrics,
                activeMonitorPreset = state.activeMonitorPreset,
                customSnapshot = state.customMonitorSnapshot,
                nrChartStyle = state.nrChartStyle,
                lteChartStyle = state.lteChartStyle,
                trafficChartStyle = state.trafficChartStyle
            )
        )
    }

    private fun DashboardUiState.toLayoutSnapshot(): MonitorLayoutSnapshot = MonitorLayoutSnapshot(
        cardOrder = cardOrder,
        hiddenCards = hiddenCards,
        collapsedCards = collapsedCards,
        hiddenGatewayMetrics = hiddenGatewayMetrics,
        nrChartStyle = nrChartStyle,
        lteChartStyle = lteChartStyle,
        trafficChartStyle = trafficChartStyle
    )

    private fun DashboardUiState.needsHistoryForSignal(signal: OduSignalState = signalState): Boolean =
        selectedTab == com.example.odumonitor.ui.common.DashboardNavTab.MONITOR.ordinal &&
            needsTimeSeriesHistory(
                hiddenCards = hiddenCards,
                collapsedCards = collapsedCards,
                isGuestMode = signal.isConnected && !signal.isRouterLoggedIn,
                nrChartStyle = nrChartStyle,
                lteChartStyle = lteChartStyle,
                trafficChartStyle = trafficChartStyle
            )

    private fun DashboardUiState.withLayout(
        layout: MonitorLayoutSnapshot,
        preset: MonitorPreset = activeMonitorPreset,
        snapshot: MonitorLayoutSnapshot? = customMonitorSnapshot
    ): DashboardUiState = copy(
        cardOrder = layout.cardOrder,
        hiddenCards = layout.hiddenCards,
        collapsedCards = layout.collapsedCards,
        hiddenGatewayMetrics = layout.hiddenGatewayMetrics,
        activeMonitorPreset = preset,
        customMonitorSnapshot = snapshot,
        nrChartStyle = layout.nrChartStyle,
        lteChartStyle = layout.lteChartStyle,
        trafficChartStyle = layout.trafficChartStyle
    )

    private fun syncHistoryForStateChange(previousNeedsHistory: Boolean, nextState: DashboardUiState) {
        val nextNeedsHistory = nextState.needsHistoryForSignal()
        if (!nextNeedsHistory) {
            rangeLoadJob?.cancel()
            _uiState.update { state ->
                if (!state.needsHistoryForSignal() && state.signalHistory.isNotEmpty()) {
                    state.copy(signalHistory = emptyList())
                } else {
                    state
                }
            }
            return
        }
        if (!previousNeedsHistory && nextState.signalState.isConnected) {
            rangeLoadJob?.cancel()
            val targetRange = nextState.chartTimeRange
            rangeLoadJob = viewModelScope.launch {
                val updatedHistory = loadHistoryForActiveRange(targetRange, nextState.signalState)
                _uiState.update { state ->
                    if (state.chartTimeRange == targetRange && state.needsHistoryForSignal()) {
                        state.copy(signalHistory = updatedHistory)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun loadHistoryForActiveRange(
        range: ChartTimeRange,
        latestState: OduSignalState
    ): List<OduSignalState> = withContext(Dispatchers.IO) {
        if (!latestState.isConnected) return@withContext emptyList()
        val dbHistory = repository.getHistoryForRange(range, maxPoints = 60)
        if (dbHistory.isNotEmpty()) {
            dbHistory
        } else {
            listOf(latestState)
        }
    }

    private var bandCapsJob: Job? = null
    private var bandCapsCheckedHost: String? = null
    private var bandCapsRetryAfterMs: Long = 0L

    private fun ensureSupportedBandsLoaded(forceRefresh: Boolean = false) {
        val currentHost = _uiState.value.routerCredentials.host.trim()
        if (!forceRefresh) {
            if (bandCapsJob?.isActive == true ||
                bandCapsCheckedHost == currentHost ||
                System.currentTimeMillis() < bandCapsRetryAfterMs
            ) {
                return
            }
        } else {
            bandCapsJob?.cancel()
            bandCapsCheckedHost = null
            bandCapsRetryAfterMs = 0L
        }
        bandCapsJob = viewModelScope.launch {
            val caps = repository.fetchSupportedBands(forceRefresh)
            if (_uiState.value.routerCredentials.host.trim() != currentHost) {
                return@launch
            }
            if (caps != null) {
                bandCapsCheckedHost = currentHost
                bandCapsRetryAfterMs = 0L
                if (caps.isPopulated) {
                    _uiState.update { it.copy(supportedBands = caps) }
                }
            } else {
                bandCapsRetryAfterMs = System.currentTimeMillis() + BAND_CAPS_RETRY_COOLDOWN_MS
            }
        }
    }

    fun setPollingInterval(intervalMs: Long) {
        val nextState = _uiState.updateAndGet { it.copy(pollingIntervalMs = intervalMs) }
        persistCurrentUiPreferences(nextState)
        OduTelemetryHub.setUiInterval(intervalMs)
    }

    fun setChartTimeRange(range: ChartTimeRange) {
        rangeLoadJob?.cancel()
        val effectiveRange = ChartTimeRange.clampForStorageMode(range, _uiState.value.saveHistoryToStorage)
        val nextState = _uiState.updateAndGet { it.copy(chartTimeRange = effectiveRange) }
        persistCurrentUiPreferences(nextState)
        rangeLoadJob = viewModelScope.launch {
            val currentState = _uiState.value
            if (!currentState.needsHistoryForSignal()) {
                _uiState.update { state ->
                    if (state.chartTimeRange == effectiveRange) state.copy(signalHistory = emptyList()) else state
                }
                return@launch
            }
            val updatedHistory = loadHistoryForActiveRange(effectiveRange, currentState.signalState)
            _uiState.update { state ->
                if (state.chartTimeRange == effectiveRange && state.needsHistoryForSignal()) {
                    state.copy(signalHistory = updatedHistory)
                } else {
                    state
                }
            }
        }
    }

    fun setSelected5gMetric(metric: String) {
        val nextState = _uiState.updateAndGet { it.copy(selected5gMetric = metric) }
        persistCurrentUiPreferences(nextState)
    }

    fun setSelected4gMetric(metric: String) {
        val nextState = _uiState.updateAndGet { it.copy(selected4gMetric = metric) }
        persistCurrentUiPreferences(nextState)
    }

    fun setSelectedTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, com.example.odumonitor.ui.common.DashboardNavTab.entries.lastIndex)
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { it.copy(selectedTab = clamped) }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
        if (clamped == com.example.odumonitor.ui.common.DashboardNavTab.SETTINGS.ordinal) {
            refreshStorageStats()
        }
    }

    fun toggleCardCollapsed(cardId: String) {
        if (cardId !in MonitorCard.all) return
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            val updated = if (cardId in state.collapsedCards) {
                state.collapsedCards - cardId
            } else {
                state.collapsedCards + cardId
            }
            // Collapsing/expanding is temporary peeking, so it does not demote a preset to CUSTOM.
            state.copy(collapsedCards = updated)
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun toggleCardHidden(cardId: String) {
        if (cardId !in MonitorCard.defaultOrder) return
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            val updatedHidden = if (cardId in state.hiddenCards) {
                state.hiddenCards - cardId
            } else {
                state.hiddenCards + cardId
            }
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(hiddenCards = updatedHidden)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun toggleGatewayMetricHidden(metricId: String) {
        if (metricId !in com.example.odumonitor.ui.dashboard.GatewayMetricId.all) return
        val nextState = _uiState.updateAndGet { state ->
            val updatedMetrics = if (metricId in state.hiddenGatewayMetrics) {
                state.hiddenGatewayMetrics - metricId
            } else {
                state.hiddenGatewayMetrics + metricId
            }
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(hiddenGatewayMetrics = updatedMetrics)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        persistCurrentUiPreferences(nextState)
    }

    fun applyPreset(preset: MonitorPreset) {
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        var changed = false
        val nextState = _uiState.updateAndGet { state ->
            val result = applyMonitorPreset(
                currentPreset = state.activeMonitorPreset,
                currentLayout = state.toLayoutSnapshot(),
                currentCustomSnapshot = state.customMonitorSnapshot,
                targetPreset = preset
            )
            val next = state.withLayout(result.layout, result.activePreset, result.customSnapshot)
            changed = next != state
            next
        }
        if (changed) {
            persistCurrentUiPreferences(nextState)
            syncHistoryForStateChange(prevNeeds, nextState)
        }
    }

    fun setNrChartStyle(style: SignalChartStyle) {
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(nrChartStyle = style)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun setLteChartStyle(style: SignalChartStyle) {
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(lteChartStyle = style)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun setTrafficChartStyle(style: TrafficChartStyle) {
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(trafficChartStyle = style)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun resetMonitorLayout() {
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { state ->
            state.withLayout(
                layout = MonitorPresets.DAILY,
                preset = MonitorPreset.DAILY,
                snapshot = null
            )
        }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
    }

    fun reorderCard(fromId: String, toId: String) {
        var changed = false
        val nextState = _uiState.updateAndGet { state ->
            changed = false
            val current = state.cardOrder.toMutableList()
            val from = current.indexOf(fromId)
            val to = current.indexOf(toId)
            if (from < 0 || to < 0 || from == to) return@updateAndGet state
            val moved = current.removeAt(from)
            current.add(to, moved)
            changed = true
            val result = commitStructuralMonitorEdit(
                state.toLayoutSnapshot().copy(cardOrder = current)
            )
            state.withLayout(result.layout, result.activePreset, result.customSnapshot)
        }
        if (changed) {
            persistCurrentUiPreferences(nextState)
        }
    }

    fun updateHistoryRetention(retention: HistoryRetention) {
        _uiState.update { it.copy(historyRetention = retention) }
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveHistoryRetention(retention)
            val stats = repository.getStorageStats()
            _uiState.update { it.copy(storageStats = stats) }
        }
    }

    fun setSaveHistoryToStorage(enabled: Boolean) {
        val nextState = _uiState.updateAndGet { state ->
            state.copy(
                saveHistoryToStorage = enabled,
                chartTimeRange = ChartTimeRange.clampForStorageMode(state.chartTimeRange, enabled)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveHistoryStorageEnabled(enabled)
            val updatedHistory = if (nextState.needsHistoryForSignal()) {
                loadHistoryForActiveRange(nextState.chartTimeRange, nextState.signalState)
            } else {
                emptyList()
            }
            val stats = repository.getStorageStats()
            _uiState.update { state ->
                state.copy(
                    storageStats = stats,
                    signalHistory = if (state.needsHistoryForSignal()) updatedHistory else emptyList()
                )
            }
        }
    }

    fun clearSignalHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllHistory()
            val stats = repository.getStorageStats()
            _uiState.update {
                it.copy(
                    signalHistory = emptyList(),
                    storageStats = stats
                )
            }
        }
    }

    fun refreshImmediately() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                // OduTelemetryHub.refreshNow publishes into latestSignal, which the single
                // collector in startPolling() consumes to load history and update uiState once.
                OduTelemetryHub.refreshNow(context, forceSlowRefresh = true)
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun updateWidgetConfig(config: WidgetConfig) {
        widgetPrefs.saveWidgetConfig(config)
        _uiState.update { it.copy(widgetConfig = config) }
        val serviceEnabled = _uiState.value.notificationConfig.isServiceEnabled
        if (serviceEnabled) {
            WidgetUpdateManager.cancelPeriodicUpdates(context)
            if (config.updateIntervalMinutes <= 0) {
                WidgetUpdateManager.triggerImmediateSync(context)
            }
        } else {
            WidgetUpdateManager.scheduleWidgetUpdates(context, config.updateIntervalMinutes)
            if (config.updateIntervalMinutes <= 0) {
                WidgetUpdateManager.triggerImmediateSync(context)
            }
        }
    }

    fun updateAppearanceConfig(config: AppearanceConfig) {
        val prev = _uiState.value.appearanceConfig
        val widgetThemeChanged = config.skin != prev.skin || config.accentPalette != prev.accentPalette
        widgetPrefs.saveAppearanceConfig(config)
        _uiState.update { it.copy(appearanceConfig = config) }
        // Glance widgets only read appearance.skin and appearance.accentPalette.
        if (widgetThemeChanged) {
            WidgetUpdateManager.triggerImmediateSync(context)
        }
    }

    fun updateRouterCredentials(creds: RouterCredentials) {
        widgetPrefs.saveRouterCredentials(creds)
        _uiState.update {
            it.copy(
                routerCredentials = creds,
                supportedBands = com.example.odumonitor.data.remote.RouterBandCapabilities()
            )
        }
        viewModelScope.launch {
            repository.resetAuthSession()
            ensureSupportedBandsLoaded(forceRefresh = true)
            refreshImmediately()
        }
    }

    fun testRouterLogin(creds: RouterCredentials) {
        val effectiveCreds = creds.copy(isLoginEnabled = true)
        var alreadyTesting = false
        _uiState.update { state ->
            if (state.isTestingLogin) {
                alreadyTesting = true
                state
            } else {
                alreadyTesting = false
                state.copy(
                    routerCredentials = effectiveCreds,
                    isTestingLogin = true,
                    loginStatusMessage = null
                )
            }
        }
        if (alreadyTesting) return
        widgetPrefs.saveRouterCredentials(effectiveCreds)
        viewModelScope.launch {
            repository.resetAuthSession()
            val res = repository.testLogin(effectiveCreds)
            val lctx = localizedContext()
            val msg = if (res.isSuccess) {
                lctx.getString(R.string.vm_login_success, "${res.getOrNull()?.take(8)}")
            } else {
                val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                    lctx,
                    res.exceptionOrNull()
                )
                lctx.getString(R.string.vm_login_failed, friendlyErr)
            }
            if (res.isSuccess) {
                val newState = repository.fetchCurrentSignalOnce()
                val currentState = _uiState.value
                val activeRange = currentState.chartTimeRange
                val updatedHistory = if (currentState.needsHistoryForSignal(newState)) {
                    loadHistoryForActiveRange(activeRange, newState)
                } else {
                    emptyList()
                }
                _uiState.update { state ->
                    if (state.chartTimeRange == activeRange) {
                        state.copy(
                            signalState = newState,
                            signalHistory = if (state.needsHistoryForSignal(newState)) updatedHistory else emptyList(),
                            isRefreshing = false,
                            isTestingLogin = false,
                            loginStatusMessage = msg,
                            loginStatusSuccess = true
                        )
                    } else {
                        state.copy(
                            signalState = newState,
                            isRefreshing = false,
                            isTestingLogin = false,
                            loginStatusMessage = msg,
                            loginStatusSuccess = true
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        isTestingLogin = false,
                        loginStatusMessage = msg,
                        loginStatusSuccess = false
                    )
                }
            }
        }
    }

    fun forgetPinnedCertificate() {
        repository.forgetPinnedCertificates()
        _uiState.update {
            it.copy(
                loginStatusMessage = localizedContext().getString(R.string.vm_certificate_pin_forgotten),
                loginStatusSuccess = true
            )
        }
        refreshImmediately()
    }

    fun updateNotificationConfig(config: NotificationConfig) {
        widgetPrefs.saveNotificationConfig(config)
        _uiState.update { it.copy(notificationConfig = config) }
        if (config.isServiceEnabled) {
            WidgetUpdateManager.cancelPeriodicUpdates(context)
            OduMonitorService.startService(context)
        } else {
            OduMonitorService.stopService(context)
            WidgetUpdateManager.scheduleWidgetUpdates(
                context,
                _uiState.value.widgetConfig.updateIntervalMinutes,
                triggerImmediate = false
            )
        }
    }

    private fun executeRadioAction(actionName: String, block: suspend () -> Result<Boolean>) {
        if (_uiState.value.isExecutingRadioCommand) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastRadioActionFinishedAtMs > 0L && now - lastRadioActionFinishedAtMs < RADIO_ACTION_COOLDOWN_MS) {
            return
        }
        viewModelScope.launch {
            val lctx = localizedContext()
            _uiState.update {
                it.copy(
                    isExecutingRadioCommand = true,
                    radioCommandMessage = lctx.getString(R.string.vm_applying, actionName),
                    radioCommandSucceeded = null
                )
            }
            val res = block()
            lastRadioActionFinishedAtMs = android.os.SystemClock.elapsedRealtime()
            val msg = if (res.isSuccess) {
                lctx.getString(R.string.vm_applied, actionName)
            } else {
                val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                    lctx,
                    res.exceptionOrNull()
                )
                lctx.getString(R.string.vm_apply_failed, actionName, friendlyErr)
            }
            _uiState.update {
                it.copy(
                    isExecutingRadioCommand = false,
                    radioCommandMessage = msg,
                    radioCommandSucceeded = res.isSuccess,
                    radioSuccessDialogMessage = if (res.isSuccess) msg else it.radioSuccessDialogMessage
                )
            }
            if (res.isSuccess) {
                kotlinx.coroutines.delay(1200)
                refreshImmediately()
            }
        }
    }

    fun setNetworkSelect(mode: String) {
        val label = com.example.odumonitor.util.FrequencyConverter.formatBearerModeName(mode)
        executeRadioAction(localizedContext().getString(R.string.vm_action_network_mode, label)) {
            repository.setNetworkSelect(mode)
        }
    }

    fun set4gBandLock(bandsStr: String, label: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_4g_band, label)) {
            repository.set4gBandLock(bandsStr)
        }
    }

    fun set5gBandLock(bandsStr: String, label: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_5g_band, label)) {
            repository.set5gBandLock(bandsStr)
        }
    }

    fun lock4gCell(pci: Int, earfcn: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_4g_cell, pci, earfcn)) {
            repository.lock4gCell(pci, earfcn)
        }
    }

    fun unlock4gCell() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_unlock_4g_cell)) {
            repository.unlock4gCell()
        }
    }

    fun lock5gCell(pci: Int, earfcnOrArfcn: Int, bandNumber: Int) {
        executeRadioAction(
            localizedContext().getString(R.string.vm_action_lock_5g_cell, pci, earfcnOrArfcn, bandNumber)
        ) {
            repository.lock5gCell(pci, earfcnOrArfcn, bandNumber)
        }
    }

    fun unlock5gCell() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_unlock_5g_cell)) {
            repository.unlock5gCell()
        }
    }

    fun resetAllLocks() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reset_all_locks)) {
            repository.resetAllLocks()
        }
    }

    fun setAntennaMode(mode: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_antenna_mode, mode)) {
            repository.setAntennaMode(mode)
        }
    }

    fun setWwanEnabled(enabled: Boolean) {
        val labelRes = if (enabled) R.string.vm_action_wwan_connect else R.string.vm_action_wwan_disconnect
        executeRadioAction(localizedContext().getString(labelRes)) {
            repository.setWwanEnabled(enabled)
        }
    }

    fun reconnectDataSession() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_wwan_reconnect)) {
            repository.reconnectDataSession()
        }
    }

    fun rebootDevice() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reboot)) {
            repository.rebootDevice()
        }
    }

    fun powerOffDevice() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_poweroff)) {
            repository.powerOffDevice()
        }
    }

    fun setWatchdog(enabled: Boolean, url: String, pingTimes: Int, timeGapSec: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_watchdog)) {
            repository.setWatchdog(enabled, url, pingTimes, timeGapSec)
        }
    }

    fun setRebootSchedule(enabled: Boolean, mode: String, dow: String?, hour: Int, minute: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reboot_schedule)) {
            repository.setRebootSchedule(enabled, mode, dow, hour, minute)
        }
    }

    fun setPowerOnOffSchedule(
        enabled: Boolean,
        powerOnHour: Int,
        powerOnMin: Int,
        powerOffHour: Int,
        powerOffMin: Int
    ) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_power_schedule)) {
            repository.setPowerOnOffSchedule(enabled, powerOnHour, powerOnMin, powerOffHour, powerOffMin)
        }
    }

    fun clearRadioCommandMessage() {
        _uiState.update {
            it.copy(
                radioCommandMessage = null,
                radioCommandSucceeded = null
            )
        }
    }

    fun clearRadioSuccessDialog() {
        _uiState.update { it.copy(radioSuccessDialogMessage = null) }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (updateCheckJob?.isActive == true || updateDownloadJob?.isActive == true) return
        if (!silent) {
            _uiState.update {
                it.copy(
                    appUpdateState = AppUpdateState.Checking,
                    isUpdateBannerDismissed = false
                )
            }
        }
        updateCheckJob = viewModelScope.launch {
            val result = updateService.checkForUpdate(BuildConfig.VERSION_NAME)
            result.onSuccess { info ->
                widgetPrefs.saveLastOtaCheckMs(System.currentTimeMillis())
                _uiState.update { state ->
                    state.copy(
                        appUpdateState = if (info != null) {
                            AppUpdateState.Available(info)
                        } else if (!silent) {
                            AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                        } else {
                            AppUpdateState.Idle
                        },
                        isUpdateBannerDismissed = if (info != null) false else state.isUpdateBannerDismissed,
                        showUpdateDialog = info != null && !silent
                    )
                }
            }.onFailure { err ->
                if (!silent) {
                    _uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Error(
                                err.message ?: context.getString(R.string.ota_error_generic)
                            )
                        )
                    }
                }
            }
        }
    }

    fun downloadAppUpdate() {
        val currentState = _uiState.value.appUpdateState
        val info = when (currentState) {
            is AppUpdateState.Available -> currentState.info
            is AppUpdateState.Error -> currentState.info
            else -> null
        } ?: return
        if (updateDownloadJob?.isActive == true) return

        _uiState.update {
            it.copy(
                showUpdateDialog = false,
                appUpdateState = AppUpdateState.Downloading(
                    info = info,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = info.assetSizeBytes
                )
            )
        }
        val updatesDir = File(context.cacheDir, "updates")
        updateDownloadJob = viewModelScope.launch {
            try {
                val result = updateService.downloadApk(
                    info = info,
                    targetDir = updatesDir
                ) { downloaded, total, percent ->
                    _uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Downloading(
                                info = info,
                                progressPercent = percent,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        )
                    }
                }
                result.onSuccess { apkFile ->
                    _uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.ReadyToInstall(info, apkFile.absolutePath)
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Error(
                                message = err.message ?: context.getString(R.string.ota_download_failed),
                                info = info
                            )
                        )
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(appUpdateState = AppUpdateState.Available(info))
                }
            }
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(isUpdateBannerDismissed = true) }
    }

    fun openUpdateDialog() {
        _uiState.update { state ->
            if (state.appUpdateState is AppUpdateState.Available) {
                state.copy(showUpdateDialog = true)
            } else {
                state
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun reportUpdateError(message: String) {
        _uiState.update { state ->
            val info = when (val update = state.appUpdateState) {
                is AppUpdateState.ReadyToInstall -> update.info
                is AppUpdateState.Available -> update.info
                is AppUpdateState.Error -> update.info
                else -> null
            }
            state.copy(appUpdateState = AppUpdateState.Error(message, info))
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(context) as T
        }
    }
}
