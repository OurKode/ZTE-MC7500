package com.example.odumonitor.ui.dashboard

import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorLayoutSnapshot
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.needsTimeSeriesHistory
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.DashboardNavTab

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
    val supportedBands: RouterBandCapabilities = RouterBandCapabilities()
)

internal fun DashboardUiState.toLayoutSnapshot(): MonitorLayoutSnapshot = MonitorLayoutSnapshot(
    cardOrder = cardOrder,
    hiddenCards = hiddenCards,
    collapsedCards = collapsedCards,
    hiddenGatewayMetrics = hiddenGatewayMetrics,
    nrChartStyle = nrChartStyle,
    lteChartStyle = lteChartStyle,
    trafficChartStyle = trafficChartStyle
)

internal fun DashboardUiState.needsHistoryForSignal(signal: OduSignalState = signalState): Boolean =
    selectedTab == DashboardNavTab.MONITOR.ordinal &&
        needsTimeSeriesHistory(
            hiddenCards = hiddenCards,
            collapsedCards = collapsedCards,
            isGuestMode = signal.isConnected && !signal.isRouterLoggedIn,
            nrChartStyle = nrChartStyle,
            lteChartStyle = lteChartStyle,
            trafficChartStyle = trafficChartStyle
        )

internal fun DashboardUiState.withLayout(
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
