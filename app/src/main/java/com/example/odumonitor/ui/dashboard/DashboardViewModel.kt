package com.example.odumonitor.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.UiPreferences
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.service.OduMonitorService
import com.example.odumonitor.worker.WidgetUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val custom4gBands: Set<Int> = setOf(1, 3, 8, 40),
    val custom5gBands: Set<Int> = setOf(1, 3, 28, 40, 78),
    val collapsedCards: Set<String> = emptySet(),
    val cardOrder: List<String> = MonitorCard.defaultOrder,
    val historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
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
    val radioSuccessDialogMessage: String? = null
)

class DashboardViewModel(
    private val context: Context,
    private val repository: OduRepository = OduRepository(context)
) : ViewModel() {

    private val widgetPrefs = WidgetPreferences(context)
    private val initialUiPrefs = widgetPrefs.getUiPreferences()

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            pollingIntervalMs = initialUiPrefs.pollingIntervalMs,
            chartTimeRange = initialUiPrefs.chartTimeRange,
            selected5gMetric = initialUiPrefs.selected5gMetric,
            selected4gMetric = initialUiPrefs.selected4gMetric,
            selectedTab = initialUiPrefs.lastSelectedTab,
            custom4gBands = initialUiPrefs.custom4gBands,
            custom5gBands = initialUiPrefs.custom5gBands,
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

    init {
        startPolling()
    }

    private fun persistCurrentUiPreferences(state: DashboardUiState = _uiState.value) {
        widgetPrefs.saveUiPreferences(
            UiPreferences(
                pollingIntervalMs = state.pollingIntervalMs,
                chartTimeRange = state.chartTimeRange,
                selected5gMetric = state.selected5gMetric,
                selected4gMetric = state.selected4gMetric,
                lastSelectedTab = state.selectedTab,
                custom4gBands = state.custom4gBands,
                custom5gBands = state.custom5gBands,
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

    fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            repository.getSignalStream(_uiState.value.pollingIntervalMs).collect { newState ->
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

    fun setPollingInterval(intervalMs: Long) {
        val nextState = _uiState.value.copy(pollingIntervalMs = intervalMs)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
        startPolling()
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
        val nextState = _uiState.value.copy(selectedTab = tabIndex.coerceIn(0, 2))
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    fun setCustom4gBands(bands: Set<Int>) {
        val nextState = _uiState.value.copy(custom4gBands = bands)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
    }

    fun setCustom5gBands(bands: Set<Int>) {
        val nextState = _uiState.value.copy(custom5gBands = bands)
        _uiState.value = nextState
        persistCurrentUiPreferences(nextState)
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
        repository.saveHistoryRetention(retention)
        _uiState.value = _uiState.value.copy(historyRetention = retention)
    }

    fun clearSignalHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllHistory()
            _uiState.value = _uiState.value.copy(signalHistory = emptyList())
        }
    }

    fun refreshImmediately() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true)
            val newState = repository.fetchCurrentSignalOnce()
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
    }

    fun updateAppearanceConfig(config: AppearanceConfig) {
        widgetPrefs.saveAppearanceConfig(config)
        _uiState.value = _uiState.value.copy(appearanceConfig = config)
        WidgetUpdateManager.triggerImmediateSync(context)
    }

    fun updateRouterCredentials(creds: RouterCredentials) {
        widgetPrefs.saveRouterCredentials(creds)
        repository.resetAuthSession()
        _uiState.value = _uiState.value.copy(routerCredentials = creds)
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
            val msg = if (res.isSuccess) {
                context.getString(R.string.vm_login_success, "${res.getOrNull()?.take(8)}")
            } else {
                val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                    context,
                    res.exceptionOrNull()
                )
                context.getString(R.string.vm_login_failed, friendlyErr)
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
            loginStatusMessage = context.getString(R.string.vm_certificate_pin_forgotten),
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
            _uiState.value = _uiState.value.copy(
                isExecutingRadioCommand = true,
                radioCommandMessage = context.getString(R.string.vm_applying, actionName)
            )
            val res = block()
            val msg = if (res.isSuccess) {
                context.getString(R.string.vm_applied, actionName)
            } else {
                val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                    context,
                    res.exceptionOrNull()
                )
                context.getString(R.string.vm_apply_failed, actionName, friendlyErr)
            }
            _uiState.value = _uiState.value.copy(
                isExecutingRadioCommand = false,
                radioCommandMessage = msg,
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
        executeRadioAction(context.getString(R.string.vm_action_network_mode, label)) {
            repository.setNetworkSelect(mode)
        }
    }

    fun set4gBandLock(maskStr: String, label: String) {
        executeRadioAction(context.getString(R.string.vm_action_lock_4g_band, label)) {
            repository.set4gBandLock(maskStr)
        }
    }

    fun set5gBandLock(bandsStr: String, label: String) {
        executeRadioAction(context.getString(R.string.vm_action_lock_5g_band, label)) {
            repository.set5gBandLock(bandsStr)
        }
    }

    fun lock4gCell(pci: Int, earfcn: Int) {
        executeRadioAction(context.getString(R.string.vm_action_lock_4g_cell, pci, earfcn)) {
            repository.lock4gCell(pci, earfcn)
        }
    }

    fun unlock4gCell() {
        executeRadioAction(context.getString(R.string.vm_action_unlock_4g_cell)) {
            repository.unlock4gCell()
        }
    }

    fun lock5gCell(pci: Int, earfcnOrArfcn: Int, bandNumber: Int) {
        executeRadioAction(
            context.getString(R.string.vm_action_lock_5g_cell, pci, earfcnOrArfcn, bandNumber)
        ) {
            repository.lock5gCell(pci, earfcnOrArfcn, bandNumber)
        }
    }

    fun unlock5gCell() {
        executeRadioAction(context.getString(R.string.vm_action_unlock_5g_cell)) {
            repository.unlock5gCell()
        }
    }

    fun clearRadioCommandMessage() {
        _uiState.value = _uiState.value.copy(radioCommandMessage = null)
    }

    fun clearRadioSuccessDialog() {
        _uiState.value = _uiState.value.copy(radioSuccessDialogMessage = null)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(context) as T
        }
    }
}
