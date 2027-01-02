package com.example.odumonitor.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.ui.odu.OduControlScreen
import com.example.odumonitor.ui.radio.RadioControlScreen
import com.example.odumonitor.ui.settings.SettingsScreen
import com.example.odumonitor.ui.settings.SettingsSection
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.RetroMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onPollingIntervalSelected: (Long) -> Unit,
    onChartTimeRangeSelected: (ChartTimeRange) -> Unit = {},
    onSelect5gMetric: (String) -> Unit = {},
    onSelect4gMetric: (String) -> Unit = {},
    onSelectTab: (Int) -> Unit = {},
    onToggleCardCollapsed: (String) -> Unit = {},
    onToggleCardHidden: (String) -> Unit = {},
    onToggleGatewayMetricHidden: (String) -> Unit = {},
    onResetMonitorLayout: () -> Unit = {},
    onReorderCard: (String, String) -> Unit = { _, _ -> },
    onSelectMonitorPreset: (MonitorPreset) -> Unit = {},
    onSetNrChartStyle: (SignalChartStyle) -> Unit = {},
    onSetLteChartStyle: (SignalChartStyle) -> Unit = {},
    onSetTrafficChartStyle: (TrafficChartStyle) -> Unit = {},
    onUpdateHistoryRetention: (HistoryRetention) -> Unit = {},
    onSaveHistoryToStorageChanged: (Boolean) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onAppearanceConfigChanged: (AppearanceConfig) -> Unit = {},
    onWidgetConfigChanged: (WidgetConfig) -> Unit,
    onRouterCredentialsChanged: (RouterCredentials) -> Unit = {},
    onTestRouterLogin: (RouterCredentials) -> Unit = {},
    onForgetCertificatePin: () -> Unit = {},
    onNotificationConfigChanged: (NotificationConfig) -> Unit = {},
    onSetNetworkSelect: (String) -> Unit = {},
    onSet4gBandLock: (String, String) -> Unit = { _, _ -> },
    onSet5gBandLock: (String, String) -> Unit = { _, _ -> },
    onLock4gCell: (Int, Int) -> Unit = { _, _ -> },
    onUnlock4gCell: () -> Unit = {},
    onLock5gCell: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onUnlock5gCell: () -> Unit = {},
    onResetAllLocks: () -> Unit = {},
    onSetAntennaMode: (String) -> Unit = {},
    onSetWwanEnabled: (Boolean) -> Unit = {},
    onReconnectDataSession: () -> Unit = {},
    onRebootDevice: () -> Unit = {},
    onPowerOffDevice: () -> Unit = {},
    onSetWatchdog: (Boolean, String, Int, Int) -> Unit = { _, _, _, _ -> },
    onSetRebootSchedule: (Boolean, String, String?, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onSetPowerOnOffSchedule: (Boolean, Int, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onClearRadioMessage: () -> Unit = {},
    onClearRadioSuccessDialog: () -> Unit = {},
    onCheckForAppUpdate: () -> Unit = {},
    onDownloadAppUpdate: () -> Unit = {},
    onCancelAppUpdate: () -> Unit = {},
    onInstallAppUpdate: (String) -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateDialog: () -> Unit = {}
) {
    val activeNavTab = DashboardNavTab.entries.getOrElse(uiState.selectedTab) { DashboardNavTab.MONITOR }
    val selected5gMetric = ChartMetric.entries.firstOrNull { it.name == uiState.selected5gMetric } ?: ChartMetric.SINR
    val selected4gMetric = ChartMetric.entries.firstOrNull { it.name == uiState.selected4gMetric } ?: ChartMetric.SINR

    val isConnected = uiState.signalState.isConnected && uiState.signalState.errorMessage == null
    val motion = LocalMotionScale.current
    val monitorLabel = stringResource(R.string.nav_monitor)
    val radioLabel = stringResource(R.string.nav_radio)
    val oduLabel = stringResource(R.string.nav_odu)
    val settingsLabel = stringResource(R.string.nav_settings)

    var selectedSettingsSection by rememberSaveable { mutableStateOf(SettingsSection.HUB) }
    var isEditingMonitor by rememberSaveable { mutableStateOf(false) }
    var openOduSessionRequestId by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(activeNavTab) {
        if (activeNavTab != DashboardNavTab.MONITOR) {
            isEditingMonitor = false
        }
    }
    val openRouterSettings: () -> Unit = {
        selectedSettingsSection = SettingsSection.ROUTER
        onSelectTab(DashboardNavTab.SETTINGS.ordinal)
    }
    val openOduSession: () -> Unit = {
        openOduSessionRequestId++
        onSelectTab(DashboardNavTab.ODU.ordinal)
    }
    val openMonitorEdit: () -> Unit = {
        onSelectTab(DashboardNavTab.MONITOR.ordinal)
        isEditingMonitor = true
    }
    val openSystemSettings: () -> Unit = {
        selectedSettingsSection = SettingsSection.UPDATE
        onSelectTab(DashboardNavTab.SETTINGS.ordinal)
        onOpenUpdateDialog()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 600.dp
        val horizontalPad = if (isExpandedWidth) 32.dp else 18.dp
        val hasPendingUpdate = uiState.appUpdateState is AppUpdateState.Available ||
            uiState.appUpdateState is AppUpdateState.ReadyToInstall

        val topBarContent: @Composable () -> Unit = {
            DashboardTopBar(
                activeTab = activeNavTab,
                signal = uiState.signalState,
                routerHost = uiState.routerCredentials.host,
                pollingIntervalMs = uiState.pollingIntervalMs,
                onPollingIntervalSelected = onPollingIntervalSelected,
                hasPendingUpdate = hasPendingUpdate,
                isRouterLoggedIn = isConnected && uiState.signalState.isRouterLoggedIn,
                isConnected = isConnected,
                isRefreshing = uiState.isRefreshing,
                isEditingMonitor = isEditingMonitor,
                onToggleEditMonitor = { isEditingMonitor = !isEditingMonitor },
                onRefresh = onRefresh,
                horizontalPad = horizontalPad
            )
        }

        val screenContent: @Composable (PaddingValues) -> Unit = { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = activeNavTab,
                    transitionSpec = {
                        val enter = tween<IntOffset>(
                            durationMillis = (RetroMotion.ENTER_MS * motion).toInt(),
                            easing = RetroMotion.Easing
                        )
                        val exit = tween<IntOffset>(
                            durationMillis = (RetroMotion.EXIT_MS * motion).toInt(),
                            easing = RetroMotion.Easing
                        )
                        (
                            fadeIn(RetroMotion.enter(motion)) +
                                slideInVertically(enter) { it / 90 }
                            ).togetherWith(
                            fadeOut(RetroMotion.exit(motion)) +
                                slideOutVertically(exit) { -it / 140 }
                        )
                    },
                    label = "nav-tab"
                ) { tab ->
                    when (tab) {
                        DashboardNavTab.MONITOR -> {
                            MonitorContent(
                                uiState = uiState,
                                isExpandedWidth = isExpandedWidth,
                                horizontalPad = horizontalPad,
                                isConnected = isConnected,
                                selected5gMetric = selected5gMetric,
                                selected4gMetric = selected4gMetric,
                                onRefresh = onRefresh,
                                onPollingIntervalSelected = onPollingIntervalSelected,
                                onChartTimeRangeSelected = onChartTimeRangeSelected,
                                onSelect5gMetric = onSelect5gMetric,
                                onSelect4gMetric = onSelect4gMetric,
                                onToggleCard = onToggleCardCollapsed,
                                onToggleCardHidden = onToggleCardHidden,
                                onToggleGatewayMetricHidden = onToggleGatewayMetricHidden,
                                onResetMonitorLayout = onResetMonitorLayout,
                                onSelectMonitorPreset = onSelectMonitorPreset,
                                onSetNrChartStyle = onSetNrChartStyle,
                                onSetLteChartStyle = onSetLteChartStyle,
                                onSetTrafficChartStyle = onSetTrafficChartStyle,
                                isEditing = isEditingMonitor,
                                onExitEdit = { isEditingMonitor = false },
                                onReorderCard = onReorderCard,
                                onOpenSettings = openRouterSettings,
                                onOpenOduSession = openOduSession,
                                onOpenOtaSettings = openSystemSettings,
                                onDismissUpdateBanner = onDismissUpdateBanner
                            )
                        }

                        DashboardNavTab.RADIO -> {
                            RadioControlScreen(
                                signalState = uiState.signalState,
                                supportedBands = uiState.supportedBands,
                                horizontalPad = horizontalPad,
                                isExecutingRadioCommand = uiState.isExecutingRadioCommand,
                                radioCommandMessage = uiState.radioCommandMessage,
                                radioCommandSucceeded = uiState.radioCommandSucceeded,
                                onSetNetworkSelect = onSetNetworkSelect,
                                onSet4gBandLock = onSet4gBandLock,
                                onSet5gBandLock = onSet5gBandLock,
                                onLock4gCell = onLock4gCell,
                                onUnlock4gCell = onUnlock4gCell,
                                onLock5gCell = onLock5gCell,
                                onUnlock5gCell = onUnlock5gCell,
                                onResetAllLocks = onResetAllLocks,
                                onClearRadioMessage = onClearRadioMessage,
                                radioSuccessDialogMessage = uiState.radioSuccessDialogMessage,
                                onClearRadioSuccessDialog = onClearRadioSuccessDialog,
                                onGoToRouterLogin = openRouterSettings
                            )
                        }

                        DashboardNavTab.ODU -> {
                            OduControlScreen(
                                signalState = uiState.signalState,
                                horizontalPad = horizontalPad,
                                isExecutingCommand = uiState.isExecutingRadioCommand,
                                commandMessage = uiState.radioCommandMessage,
                                commandSucceeded = uiState.radioCommandSucceeded,
                                successDialogMessage = uiState.radioSuccessDialogMessage,
                                onSetAntennaMode = onSetAntennaMode,
                                onSetWwanEnabled = onSetWwanEnabled,
                                onReconnectDataSession = onReconnectDataSession,
                                onRebootDevice = onRebootDevice,
                                onPowerOffDevice = onPowerOffDevice,
                                onSetWatchdog = onSetWatchdog,
                                onSetRebootSchedule = onSetRebootSchedule,
                                onSetPowerOnOffSchedule = onSetPowerOnOffSchedule,
                                onClearMessage = onClearRadioMessage,
                                onClearSuccessDialog = onClearRadioSuccessDialog,
                                onGoToRouterLogin = openRouterSettings,
                                openSessionRequestId = openOduSessionRequestId
                            )
                        }

                        DashboardNavTab.SETTINGS -> {
                            SettingsScreen(
                                horizontalPad = horizontalPad,
                                config = uiState.widgetConfig,
                                appearanceConfig = uiState.appearanceConfig,
                                routerCreds = uiState.routerCredentials,
                                notifConfig = uiState.notificationConfig,
                                historyRetention = uiState.historyRetention,
                                saveHistoryToStorage = uiState.saveHistoryToStorage,
                                storageStats = uiState.storageStats,
                                signalState = uiState.signalState,
                                supportedBands = uiState.supportedBands,
                                isTestingLogin = uiState.isTestingLogin,
                                loginStatusMessage = uiState.loginStatusMessage,
                                loginStatusSuccess = uiState.loginStatusSuccess,
                                isRouterLoggedIn = isConnected && uiState.signalState.isRouterLoggedIn,
                                onConfigChanged = onWidgetConfigChanged,
                                onAppearanceConfigChanged = onAppearanceConfigChanged,
                                onRouterCredentialsChanged = onRouterCredentialsChanged,
                                onTestLogin = onTestRouterLogin,
                                onForgetCertificatePin = onForgetCertificatePin,
                                onNotificationConfigChanged = onNotificationConfigChanged,
                                onHistoryRetentionChanged = onUpdateHistoryRetention,
                                onSaveHistoryToStorageChanged = onSaveHistoryToStorageChanged,
                                onClearHistory = onClearHistory,
                                appUpdateState = uiState.appUpdateState,
                                onCheckForAppUpdate = onCheckForAppUpdate,
                                onDownloadAppUpdate = onDownloadAppUpdate,
                                onCancelAppUpdate = onCancelAppUpdate,
                                onInstallAppUpdate = onInstallAppUpdate,
                                showUpdateDialog = uiState.showUpdateDialog,
                                onOpenUpdateDialog = onOpenUpdateDialog,
                                onDismissUpdateDialog = onDismissUpdateDialog,
                                onCustomizeMonitor = openMonitorEdit,
                                activeMonitorPreset = uiState.activeMonitorPreset,
                                canSelectCustomPreset = uiState.customMonitorSnapshot != null ||
                                    uiState.activeMonitorPreset == MonitorPreset.CUSTOM,
                                onSelectMonitorPreset = onSelectMonitorPreset,
                                selectedSection = selectedSettingsSection,
                                onSelectSection = { selectedSettingsSection = it }
                            )
                        }
                    }
                }
            }
        }

        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                SideNavigationRail(
                    activeTab = activeNavTab,
                    monitorLabel = monitorLabel,
                    radioLabel = radioLabel,
                    oduLabel = oduLabel,
                    settingsLabel = settingsLabel,
                    onSelectTab = onSelectTab
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
                Scaffold(
                    topBar = topBarContent,
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    screenContent(innerPadding)
                }
            }
        } else {
            Scaffold(
                topBar = topBarContent,
                bottomBar = {
                    BottomNavigationBar(
                        activeTab = activeNavTab,
                        monitorLabel = monitorLabel,
                        radioLabel = radioLabel,
                        oduLabel = oduLabel,
                        settingsLabel = settingsLabel,
                        onSelectTab = onSelectTab
                    )
                },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                screenContent(innerPadding)
            }
        }
    }
}
