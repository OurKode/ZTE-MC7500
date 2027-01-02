package com.example.odumonitor.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.MonitorPresets
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.UiPreferences
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.local.applyMonitorPreset
import com.example.odumonitor.data.local.commitStructuralMonitorEdit
import com.example.odumonitor.data.local.normalizeMonitorCardOrder
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.ErrorMessageMapper
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.service.OduMonitorService
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.util.LocaleHelper
import com.example.odumonitor.worker.WidgetUpdateManager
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

class DashboardViewModel(
    private val context: Context,
    private val repository: OduRepository = AppContainer.get(context).repository,
    private val widgetPrefs: WidgetPreferences = AppContainer.get(context).widgetPreferences
) : ViewModel() {

    private val initialUiPrefs = widgetPrefs.getUiPreferences()
    private val initialSaveHistoryToStorage = repository.isHistoryStorageEnabled()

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

    private val updateController = AppUpdateController(
        context = context,
        scope = viewModelScope,
        uiState = _uiState,
        widgetPrefs = widgetPrefs
    )
    private val radioController = DashboardRadioController(
        scope = viewModelScope,
        uiState = _uiState,
        repository = repository,
        localizedContext = ::localizedContext,
        onRefreshImmediately = ::refreshImmediately
    )

    private var pollingJob: Job? = null
    private var rangeLoadJob: Job? = null
    private var refreshJob: Job? = null
    private var bandCapsJob: Job? = null
    private var bandCapsCheckedHost: String? = null
    private var bandCapsRetryAfterMs: Long = 0L
    private var isUiStarted: Boolean = false

    private companion object {
        const val BAND_CAPS_RETRY_COOLDOWN_MS = 5L * 60L * 1000L
    }

    /**
     * Attaches the UI poller while visible; background logging continues independently
     * via [OduMonitorService] keeping `OduTelemetryHub.serviceActive = true`.
     */
    fun onUiStarted() {
        if (isUiStarted) return
        isUiStarted = true
        OduTelemetryHub.acquireUi(context, _uiState.value.pollingIntervalMs)
        startPolling()
    }

    /**
     * Releases the UI poller and chart history when backgrounded so the hub can
     * enter screen-off cadence or offline backoff.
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
        updateController.maybeAutoCheck()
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

    private fun localizedContext(): Context = LocaleHelper.wrap(context)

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
        if (dbHistory.isNotEmpty()) dbHistory else listOf(latestState)
    }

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
        val clamped = tabIndex.coerceIn(0, DashboardNavTab.entries.lastIndex)
        val prevNeeds = _uiState.value.needsHistoryForSignal()
        val nextState = _uiState.updateAndGet { it.copy(selectedTab = clamped) }
        persistCurrentUiPreferences(nextState)
        syncHistoryForStateChange(prevNeeds, nextState)
        if (clamped == DashboardNavTab.SETTINGS.ordinal) {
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
        if (metricId !in GatewayMetricId.all) return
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
                // OduTelemetryHub.refreshNow publishes into latestSignal, which startPolling()
                // collects to load history and update uiState once.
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
                supportedBands = RouterBandCapabilities()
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
                lctx.getString(R.string.vm_login_success)
            } else {
                val friendlyErr = ErrorMessageMapper.toUserMessage(lctx, res.exceptionOrNull())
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

    fun setNetworkSelect(mode: String) = radioController.setNetworkSelect(mode)

    fun set4gBandLock(bandsStr: String, label: String) = radioController.set4gBandLock(bandsStr, label)

    fun set5gBandLock(bandsStr: String, label: String) = radioController.set5gBandLock(bandsStr, label)

    fun lock4gCell(pci: Int, earfcn: Int) = radioController.lock4gCell(pci, earfcn)

    fun unlock4gCell() = radioController.unlock4gCell()

    fun lock5gCell(pci: Int, earfcnOrArfcn: Int, bandNumber: Int) =
        radioController.lock5gCell(pci, earfcnOrArfcn, bandNumber)

    fun unlock5gCell() = radioController.unlock5gCell()

    fun resetAllLocks() = radioController.resetAllLocks()

    fun setAntennaMode(mode: String) = radioController.setAntennaMode(mode)

    fun setWwanEnabled(enabled: Boolean) = radioController.setWwanEnabled(enabled)

    fun reconnectDataSession() = radioController.reconnectDataSession()

    fun rebootDevice() = radioController.rebootDevice()

    fun powerOffDevice() = radioController.powerOffDevice()

    fun setWatchdog(enabled: Boolean, url: String, pingTimes: Int, timeGapSec: Int) =
        radioController.setWatchdog(enabled, url, pingTimes, timeGapSec)

    fun setRebootSchedule(enabled: Boolean, mode: String, dow: String?, hour: Int, minute: Int) =
        radioController.setRebootSchedule(enabled, mode, dow, hour, minute)

    fun setPowerOnOffSchedule(
        enabled: Boolean,
        powerOnHour: Int,
        powerOnMin: Int,
        powerOffHour: Int,
        powerOffMin: Int
    ) = radioController.setPowerOnOffSchedule(enabled, powerOnHour, powerOnMin, powerOffHour, powerOffMin)

    fun clearRadioCommandMessage() = radioController.clearRadioCommandMessage()

    fun clearRadioSuccessDialog() = radioController.clearRadioSuccessDialog()

    fun checkForAppUpdate(silent: Boolean = false) = updateController.checkForAppUpdate(silent)

    fun downloadAppUpdate() = updateController.downloadAppUpdate()

    fun cancelAppUpdateDownload() = updateController.cancelAppUpdateDownload()

    fun dismissUpdateBanner() = updateController.dismissUpdateBanner()

    fun openUpdateDialog() = updateController.openUpdateDialog()

    fun dismissUpdateDialog() = updateController.dismissUpdateDialog()

    fun reportUpdateError(message: String) = updateController.reportUpdateError(message)

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(context) as T
        }
    }
}
