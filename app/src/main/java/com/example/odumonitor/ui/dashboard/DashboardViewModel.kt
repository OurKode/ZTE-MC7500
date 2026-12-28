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
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.local.UiPreferences
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.WidgetPreferences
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
    val historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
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
    private val repository: OduRepository = OduRepository(context)
) : ViewModel() {

    private val widgetPrefs = WidgetPreferences(context)
    private val initialUiPrefs = widgetPrefs.getUiPreferences()
    private val updateService = AppUpdateService()

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            pollingIntervalMs = initialUiPrefs.pollingIntervalMs,
            chartTimeRange = initialUiPrefs.chartTimeRange,
            selected5gMetric = initialUiPrefs.selected5gMetric,
            selected4gMetric = initialUiPrefs.selected4gMetric,
            selectedTab = initialUiPrefs.lastSelectedTab,
            collapsedCards = initialUiPrefs.collapsedCards,
            cardOrder = normalizeCardOrder(initialUiPrefs.cardOrder),
            historyRetention = repository.getHistoryRetention(),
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

    private companion object {
        const val OTA_AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        const val BAND_CAPS_RETRY_COOLDOWN_MS = 5L * 60L * 1000L
    }

    fun startPolling() {
        pollingJob?.cancel()
        OduTelemetryHub.setUiInterval(_uiState.value.pollingIntervalMs)
        pollingJob = viewModelScope.launch {
            OduTelemetryHub.latestSignal.filterNotNull().collect { newState ->
                if (newState.isConnected && !_uiState.value.supportedBands.isPopulated) {
                    ensureSupportedBandsLoaded()
                }
                val activeRange = _uiState.value.chartTimeRange
                val updatedHistory = loadHistoryForActiveRange(activeRange, newState)
                _uiState.value = if (_uiState.value.chartTimeRange == activeRange) {
                    _uiState.value.copy(
                        signalState = newState,
                        signalHistory = updatedHistory,
                        isRefreshing = false
                    )
                } else {
                    _uiState.value.copy(
                        signalState = newState,
                        isRefreshing = false
                    )
                }
            }
        }
    }

    init {
        OduTelemetryHub.acquireUi(context, _uiState.value.pollingIntervalMs)
        startPolling()
        refreshStorageStats()
        val elapsedSinceLastCheck = System.currentTimeMillis() - widgetPrefs.getLastOtaCheckMs()
        if (elapsedSinceLastCheck >= OTA_AUTO_CHECK_INTERVAL_MS) {
            checkForAppUpdate(silent = true)
        }
    }

    override fun onCleared() {
        OduTelemetryHub.releaseUi()
        super.onCleared()
    }

    private fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = repository.getStorageStats()
            _uiState.value = _uiState.value.copy(storageStats = stats)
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
                cardOrder = state.cardOrder
            )
        )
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
                    _uiState.value = _uiState.value.copy(supportedBands = caps)
                }
            } else {
                bandCapsRetryAfterMs = System.currentTimeMillis() + BAND_CAPS_RETRY_COOLDOWN_MS
            }
        }
    }

    fun setPollingInterval(intervalMs: Long) {
        val nextState = _uiState.value.copy(pollingIntervalMs = intervalMs)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
        OduTelemetryHub.setUiInterval(intervalMs)
    }

    fun setChartTimeRange(range: ChartTimeRange) {
        rangeLoadJob?.cancel()
        val nextState = _uiState.value.copy(chartTimeRange = range)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
        rangeLoadJob = viewModelScope.launch {
            val currentSignal = _uiState.value.signalState
            val updatedHistory = loadHistoryForActiveRange(range, currentSignal)
            if (_uiState.value.chartTimeRange == range) {
                _uiState.value = _uiState.value.copy(signalHistory = updatedHistory)
            }
        }
    }

    fun setSelected5gMetric(metric: String) {
        val nextState = _uiState.value.copy(selected5gMetric = metric)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    fun setSelected4gMetric(metric: String) {
        val nextState = _uiState.value.copy(selected4gMetric = metric)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    fun setSelectedTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 2)
        val nextState = _uiState.value.copy(selectedTab = clamped)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
        if (clamped == 2) {
            refreshStorageStats()
        }
    }

    fun toggleCardCollapsed(cardId: String) {
        if (cardId !in MonitorCard.all) return
        val current = _uiState.value.collapsedCards
        val updated = if (cardId in current) current - cardId else current + cardId
        val nextState = _uiState.value.copy(collapsedCards = updated)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    fun reorderCard(fromId: String, toId: String) {
        val current = _uiState.value.cardOrder.toMutableList()
        val from = current.indexOf(fromId)
        val to = current.indexOf(toId)
        if (from < 0 || to < 0 || from == to) return
        val moved = current.removeAt(from)
        current.add(to, moved)
        val nextState = _uiState.value.copy(cardOrder = current)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    private fun normalizeCardOrder(raw: List<String>): List<String> {
        val known = MonitorCard.defaultOrder
        val filtered = raw.filter { it in known }.distinct()
        return filtered + known.filter { it !in filtered }
    }

    fun updateHistoryRetention(retention: HistoryRetention) {
        _uiState.value = _uiState.value.copy(historyRetention = retention)
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveHistoryRetention(retention)
            val stats = repository.getStorageStats()
            _uiState.value = _uiState.value.copy(storageStats = stats)
        }
    }

    fun clearSignalHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllHistory()
            val stats = repository.getStorageStats()
            _uiState.value = _uiState.value.copy(
                signalHistory = emptyList(),
                storageStats = stats
            )
        }
    }

    fun refreshImmediately() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true)
            val newState = OduTelemetryHub.refreshNow(context, forceSlowRefresh = true)
            val activeRange = _uiState.value.chartTimeRange
            val updatedHistory = loadHistoryForActiveRange(activeRange, newState)
            _uiState.value = if (_uiState.value.chartTimeRange == activeRange) {
                _uiState.value.copy(
                    signalState = newState,
                    signalHistory = updatedHistory,
                    isRefreshing = false
                )
            } else {
                _uiState.value.copy(
                    signalState = newState,
                    isRefreshing = false
                )
            }
        }
    }

    fun updateWidgetConfig(config: WidgetConfig) {
        widgetPrefs.saveWidgetConfig(config)
        _uiState.value = _uiState.value.copy(widgetConfig = config)
        WidgetUpdateManager.scheduleWidgetUpdates(context, config.updateIntervalMinutes)
        if (config.updateIntervalMinutes <= 0) {
            WidgetUpdateManager.triggerImmediateSync(context)
        }
    }

    fun updateAppearanceConfig(config: AppearanceConfig) {
        widgetPrefs.saveAppearanceConfig(config)
        _uiState.value = _uiState.value.copy(appearanceConfig = config)
        WidgetUpdateManager.triggerImmediateSync(context)
    }

    fun updateRouterCredentials(creds: RouterCredentials) {
        widgetPrefs.saveRouterCredentials(creds)
        repository.resetAuthSession()
        _uiState.value = _uiState.value.copy(
            routerCredentials = creds,
            supportedBands = com.example.odumonitor.data.remote.RouterBandCapabilities()
        )
        ensureSupportedBandsLoaded(forceRefresh = true)
        refreshImmediately()
    }

    fun testRouterLogin(creds: RouterCredentials) {
        if (_uiState.value.isTestingLogin) return
        val effectiveCreds = creds.copy(isLoginEnabled = true)
        widgetPrefs.saveRouterCredentials(effectiveCreds)
        repository.resetAuthSession()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                routerCredentials = effectiveCreds,
                isTestingLogin = true,
                loginStatusMessage = null
            )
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
                val activeRange = _uiState.value.chartTimeRange
                val updatedHistory = loadHistoryForActiveRange(activeRange, newState)
                _uiState.value = if (_uiState.value.chartTimeRange == activeRange) {
                    _uiState.value.copy(
                        signalState = newState,
                        signalHistory = updatedHistory,
                        isRefreshing = false,
                        isTestingLogin = false,
                        loginStatusMessage = msg,
                        loginStatusSuccess = true
                    )
                } else {
                    _uiState.value.copy(
                        signalState = newState,
                        isRefreshing = false,
                        isTestingLogin = false,
                        loginStatusMessage = msg,
                        loginStatusSuccess = true
                    )
                }
            } else {
                _uiState.value = _uiState.value.copy(
                    isTestingLogin = false,
                    loginStatusMessage = msg,
                    loginStatusSuccess = false
                )
            }
        }
    }

    fun forgetPinnedCertificate() {
        repository.forgetPinnedCertificates()
        _uiState.value = _uiState.value.copy(
            loginStatusMessage = localizedContext().getString(R.string.vm_certificate_pin_forgotten),
            loginStatusSuccess = true
        )
        refreshImmediately()
    }

    fun updateNotificationConfig(config: NotificationConfig) {
        widgetPrefs.saveNotificationConfig(config)
        _uiState.value = _uiState.value.copy(notificationConfig = config)
        if (config.isServiceEnabled) {
            OduMonitorService.startService(context)
        } else {
            OduMonitorService.stopService(context)
        }
    }

    private fun executeRadioAction(actionName: String, block: suspend () -> Result<Boolean>) {
        if (_uiState.value.isExecutingRadioCommand) return
        viewModelScope.launch {
            val lctx = localizedContext()
            _uiState.value = _uiState.value.copy(
                isExecutingRadioCommand = true,
                radioCommandMessage = lctx.getString(R.string.vm_applying, actionName),
                radioCommandSucceeded = null
            )
            val res = block()
            val msg = if (res.isSuccess) {
                lctx.getString(R.string.vm_applied, actionName)
            } else {
                val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                    lctx,
                    res.exceptionOrNull()
                )
                lctx.getString(R.string.vm_apply_failed, actionName, friendlyErr)
            }
            _uiState.value = _uiState.value.copy(
                isExecutingRadioCommand = false,
                radioCommandMessage = msg,
                radioCommandSucceeded = res.isSuccess,
                radioSuccessDialogMessage = if (res.isSuccess) msg else _uiState.value.radioSuccessDialogMessage
            )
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
        val caps = _uiState.value.supportedBands
        val effective4g = caps.lte4gBands.ifEmpty { com.example.odumonitor.util.FrequencyConverter.SUPPORTED_4G_BANDS }
        val effective5g = caps.effective5gBands.ifEmpty {
            com.example.odumonitor.util.FrequencyConverter.FULL_5G_BANDS.mapNotNull { it.toIntOrNull() }
        }
        executeRadioAction(localizedContext().getString(R.string.vm_action_reset_all_locks)) {
            repository.resetAllLocks(effective4g, effective5g)
        }
    }

    fun clearRadioCommandMessage() {
        _uiState.value = _uiState.value.copy(
            radioCommandMessage = null,
            radioCommandSucceeded = null
        )
    }

    fun clearRadioSuccessDialog() {
        _uiState.value = _uiState.value.copy(radioSuccessDialogMessage = null)
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (updateCheckJob?.isActive == true || updateDownloadJob?.isActive == true) return
        if (!silent) {
            _uiState.value = _uiState.value.copy(
                appUpdateState = AppUpdateState.Checking,
                isUpdateBannerDismissed = false
            )
        }
        updateCheckJob = viewModelScope.launch {
            val result = updateService.checkForUpdate(BuildConfig.VERSION_NAME)
            result.onSuccess { info ->
                widgetPrefs.saveLastOtaCheckMs(System.currentTimeMillis())
                _uiState.value = _uiState.value.copy(
                    appUpdateState = if (info != null) {
                        AppUpdateState.Available(info)
                    } else if (!silent) {
                        AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                    } else {
                        AppUpdateState.Idle
                    },
                    isUpdateBannerDismissed = if (info != null) false else _uiState.value.isUpdateBannerDismissed,
                    showUpdateDialog = info != null && !silent
                )
            }.onFailure { err ->
                if (!silent) {
                    _uiState.value = _uiState.value.copy(
                        appUpdateState = AppUpdateState.Error(
                            err.message ?: context.getString(R.string.ota_error_generic)
                        )
                    )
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

        _uiState.value = _uiState.value.copy(
            showUpdateDialog = false,
            appUpdateState = AppUpdateState.Downloading(
                info = info,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = info.assetSizeBytes
            )
        )
        val updatesDir = File(context.cacheDir, "updates")
        updateDownloadJob = viewModelScope.launch {
            try {
                val result = updateService.downloadApk(
                    info = info,
                    targetDir = updatesDir
                ) { downloaded, total, percent ->
                    _uiState.value = _uiState.value.copy(
                        appUpdateState = AppUpdateState.Downloading(
                            info = info,
                            progressPercent = percent,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    )
                }
                result.onSuccess { apkFile ->
                    _uiState.value = _uiState.value.copy(
                        appUpdateState = AppUpdateState.ReadyToInstall(info, apkFile.absolutePath)
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        appUpdateState = AppUpdateState.Error(
                            message = err.message ?: context.getString(R.string.ota_download_failed),
                            info = info
                        )
                    )
                }
            } catch (_: CancellationException) {
                _uiState.value = _uiState.value.copy(
                    appUpdateState = AppUpdateState.Available(info)
                )
            }
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    fun dismissUpdateBanner() {
        _uiState.value = _uiState.value.copy(isUpdateBannerDismissed = true)
    }

    fun openUpdateDialog() {
        if (_uiState.value.appUpdateState is AppUpdateState.Available) {
            _uiState.value = _uiState.value.copy(showUpdateDialog = true)
        }
    }

    fun dismissUpdateDialog() {
        _uiState.value = _uiState.value.copy(showUpdateDialog = false)
    }

    fun reportUpdateError(message: String) {
        val info = when (val state = _uiState.value.appUpdateState) {
            is AppUpdateState.ReadyToInstall -> state.info
            is AppUpdateState.Available -> state.info
            is AppUpdateState.Error -> state.info
            else -> null
        }
        _uiState.value = _uiState.value.copy(
            appUpdateState = AppUpdateState.Error(message, info)
        )
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(context) as T
        }
    }
}
