package com.example.odumonitor.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.DisplayDensity
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.MonitorPresets
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.local.needsTimeSeriesHistory
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.ui.common.packetIntegrity
import com.example.odumonitor.ui.dashboard.components.*
import com.example.odumonitor.ui.odu.OduControlScreen
import com.example.odumonitor.ui.radio.RadioControlScreen
import com.example.odumonitor.ui.settings.SettingsScreen
import com.example.odumonitor.ui.settings.SettingsSection
import com.example.odumonitor.ui.theme.*
import com.example.odumonitor.util.FrequencyConverter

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

        val hasPendingUpdate = uiState.appUpdateState is com.example.odumonitor.data.update.AppUpdateState.Available ||
            uiState.appUpdateState is com.example.odumonitor.data.update.AppUpdateState.ReadyToInstall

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonitorContent(
    uiState: DashboardUiState,
    isExpandedWidth: Boolean,
    horizontalPad: Dp,
    isConnected: Boolean,
    selected5gMetric: ChartMetric,
    selected4gMetric: ChartMetric,
    onRefresh: () -> Unit,
    onPollingIntervalSelected: (Long) -> Unit,
    onChartTimeRangeSelected: (ChartTimeRange) -> Unit,
    onSelect5gMetric: (String) -> Unit,
    onSelect4gMetric: (String) -> Unit,
    onToggleCard: (String) -> Unit,
    onToggleCardHidden: (String) -> Unit,
    onToggleGatewayMetricHidden: (String) -> Unit,
    onResetMonitorLayout: () -> Unit,
    onSelectMonitorPreset: (MonitorPreset) -> Unit,
    onSetNrChartStyle: (SignalChartStyle) -> Unit,
    onSetLteChartStyle: (SignalChartStyle) -> Unit,
    onSetTrafficChartStyle: (TrafficChartStyle) -> Unit,
    isEditing: Boolean,
    onExitEdit: () -> Unit,
    onReorderCard: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOduSession: () -> Unit,
    onOpenOtaSettings: () -> Unit,
    onDismissUpdateBanner: () -> Unit
) {
    val signal = uiState.signalState
    val packets = signal.packetIntegrity()
    val collapsed = uiState.collapsedCards

    val isGuestMode = isConnected && !signal.isRouterLoggedIn
    val hiddenCards = uiState.hiddenCards
    val orderedCards = remember(uiState.cardOrder, hiddenCards, isGuestMode, isEditing) {
        val loginGated = setOf(MonitorCard.TRAFFIC, MonitorCard.PACKETS, MonitorCard.GATEWAY)
        uiState.cardOrder.filter { id ->
            val allowedByAuth = !isGuestMode || id !in loginGated
            val visibleByUser = isEditing || id !in hiddenCards
            allowedByAuth && visibleByUser
        }
    }
    val showTimeRangeBar = needsTimeSeriesHistory(
        hiddenCards = hiddenCards,
        collapsedCards = collapsed,
        isGuestMode = isGuestMode,
        nrChartStyle = uiState.nrChartStyle,
        lteChartStyle = uiState.lteChartStyle,
        trafficChartStyle = uiState.trafficChartStyle
    )

    val listState = rememberLazyListState()
    val displayDensity = LocalDisplayDensity.current
    val spacing = when (displayDensity) {
        DisplayDensity.COMPACT -> 8.dp
        DisplayDensity.NORMAL -> 12.dp
        DisplayDensity.LARGE -> 16.dp
    }
    var gatewayItemsExpanded by rememberSaveable { mutableStateOf(false) }
    var previewCardId by rememberSaveable { mutableStateOf<String?>(null) }
    val activePreviewCardId = previewCardId?.takeIf { it in orderedCards }
        ?: orderedCards.firstOrNull { it !in hiddenCards }
        ?: orderedCards.firstOrNull()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxHeight()
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = spacing),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            if (isEditing) {
                item(key = "edit-toolbar", contentType = "edit-toolbar") {
                    MonitorEditToolbar(
                        activePreset = uiState.activeMonitorPreset,
                        canSelectCustom = uiState.customMonitorSnapshot != null ||
                            uiState.activeMonitorPreset == MonitorPreset.CUSTOM,
                        onSelectPreset = onSelectMonitorPreset,
                        onReset = onResetMonitorLayout,
                        onDone = {
                            gatewayItemsExpanded = false
                            onExitEdit()
                        }
                    )
                }

                item(key = "edit-compact-list", contentType = "edit-compact-list") {
                    val visibleCount = orderedCards.count { it !in hiddenCards }
                    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlateLabelText(stringResource(R.string.monitor_edit_order_header))
                                Text(
                                    text = stringResource(R.string.monitor_edit_visible_count, visibleCount, orderedCards.size),
                                    style = MonoLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            InstrumentDivider()
                            orderedCards.forEachIndexed { index, cardId ->
                                if (index > 0) {
                                    InstrumentDivider(Modifier.padding(horizontal = 12.dp))
                                }
                                val isHidden = cardId in hiddenCards
                                val cardLabel = when (cardId) {
                                    MonitorCard.TRAFFIC -> stringResource(R.string.section_throughput)
                                    MonitorCard.PACKETS -> stringResource(R.string.section_link_integrity)
                                    MonitorCard.NR -> stringResource(R.string.tech_5g)
                                    MonitorCard.LTE -> stringResource(R.string.tech_4g)
                                    MonitorCard.CA -> stringResource(R.string.ca_title)
                                    MonitorCard.GATEWAY -> stringResource(R.string.section_gateway)
                                    else -> cardId
                                }
                                val styleControl: MonitorCardStyleControl? = when (cardId) {
                                    MonitorCard.TRAFFIC -> MonitorCardStyleControl(
                                        currentLabel = trafficChartStyleLabel(uiState.trafficChartStyle),
                                        options = TrafficChartStyle.entries.map { style ->
                                            MonitorStyleOption(
                                                label = trafficChartStyleLabel(style),
                                                selected = uiState.trafficChartStyle == style,
                                                onSelect = {
                                                    previewCardId = cardId
                                                    onSetTrafficChartStyle(style)
                                                }
                                            )
                                        }
                                    )
                                    MonitorCard.NR -> MonitorCardStyleControl(
                                        currentLabel = signalChartStyleLabel(uiState.nrChartStyle),
                                        options = SignalChartStyle.entries.map { style ->
                                            MonitorStyleOption(
                                                label = signalChartStyleLabel(style),
                                                selected = uiState.nrChartStyle == style,
                                                onSelect = {
                                                    previewCardId = cardId
                                                    onSetNrChartStyle(style)
                                                }
                                            )
                                        }
                                    )
                                    MonitorCard.LTE -> MonitorCardStyleControl(
                                        currentLabel = signalChartStyleLabel(uiState.lteChartStyle),
                                        options = SignalChartStyle.entries.map { style ->
                                            MonitorStyleOption(
                                                label = signalChartStyleLabel(style),
                                                selected = uiState.lteChartStyle == style,
                                                onSelect = {
                                                    previewCardId = cardId
                                                    onSetLteChartStyle(style)
                                                }
                                            )
                                        }
                                    )
                                    else -> null
                                }
                                CompactReorderRow(
                                    rank = index + 1,
                                    title = cardLabel,
                                    isHidden = isHidden,
                                    isPreviewSelected = activePreviewCardId == cardId,
                                    onSelectPreview = { previewCardId = cardId },
                                    canMoveUp = index > 0,
                                    canMoveDown = index < orderedCards.lastIndex,
                                    styleControl = styleControl,
                                    gatewayItemsExpanded = if (cardId == MonitorCard.GATEWAY && !isHidden) {
                                        gatewayItemsExpanded
                                    } else {
                                        null
                                    },
                                    onToggleGatewayItems = {
                                        previewCardId = MonitorCard.GATEWAY
                                        gatewayItemsExpanded = !gatewayItemsExpanded
                                    },
                                    hiddenGatewayMetrics = uiState.hiddenGatewayMetrics,
                                    onToggleGatewayMetricHidden = { metricId ->
                                        previewCardId = MonitorCard.GATEWAY
                                        onToggleGatewayMetricHidden(metricId)
                                    },
                                    onToggleHidden = {
                                        previewCardId = cardId
                                        onToggleCardHidden(cardId)
                                    },
                                    onMoveUp = {
                                        if (index > 0) {
                                            previewCardId = cardId
                                            onReorderCard(cardId, orderedCards[index - 1])
                                        }
                                    },
                                    onMoveDown = {
                                        if (index < orderedCards.lastIndex) {
                                            previewCardId = cardId
                                            onReorderCard(cardId, orderedCards[index + 1])
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (activePreviewCardId != null) {
                    item(key = "edit-live-preview", contentType = "edit-live-preview") {
                        val previewHidden = activePreviewCardId in hiddenCards
                        val previewLabel = when (activePreviewCardId) {
                            MonitorCard.TRAFFIC -> stringResource(R.string.section_throughput)
                            MonitorCard.PACKETS -> stringResource(R.string.section_link_integrity)
                            MonitorCard.NR -> stringResource(R.string.tech_5g)
                            MonitorCard.LTE -> stringResource(R.string.tech_4g)
                            MonitorCard.CA -> stringResource(R.string.ca_title)
                            MonitorCard.GATEWAY -> stringResource(R.string.section_gateway)
                            else -> activePreviewCardId
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlateLabelText(stringResource(R.string.monitor_edit_preview_label, previewLabel))
                                InstrumentTag(
                                    text = stringResource(
                                        if (previewHidden) R.string.monitor_edit_hidden_tag
                                        else R.string.monitor_edit_visible_tag
                                    ),
                                    accent = !previewHidden
                                )
                            }
                            CompositionLocalProvider(LocalMonitorEditMode provides false) {
                                Box(modifier = Modifier.graphicsLayer { alpha = if (previewHidden) 0.45f else 1f }) {
                                    when (activePreviewCardId) {
                                        MonitorCard.TRAFFIC -> RouterTrafficCard(
                                            signal = signal,
                                            history = uiState.signalHistory,
                                            chartTimeRange = uiState.chartTimeRange,
                                            onOpenSettings = onOpenSettings,
                                            onOpenOduSession = onOpenOduSession,
                                            chartStyle = uiState.trafficChartStyle,
                                            isCollapsed = false,
                                            onToggleCollapsed = {}
                                        )
                                        MonitorCard.PACKETS -> PacketIntegrityCard(
                                            signal = signal,
                                            isConnected = isConnected,
                                            isExpandedWidth = isExpandedWidth,
                                            isCollapsed = false,
                                            onToggleCollapsed = {}
                                        )
                                        MonitorCard.NR -> RadioTechCard(
                                            is5g = true,
                                            uiState = uiState,
                                            isConnected = isConnected,
                                            selectedMetric = selected5gMetric,
                                            onSelectMetric = onSelect5gMetric,
                                            isCollapsed = false,
                                            onToggleCollapsed = {}
                                        )
                                        MonitorCard.LTE -> RadioTechCard(
                                            is5g = false,
                                            uiState = uiState,
                                            isConnected = isConnected,
                                            selectedMetric = selected4gMetric,
                                            onSelectMetric = onSelect4gMetric,
                                            isCollapsed = false,
                                            onToggleCollapsed = {}
                                        )
                                        MonitorCard.CA -> CarrierAggregationCard(
                                            signal = signal,
                                            isCollapsed = false,
                                            onToggleCollapsed = {}
                                        )
                                        MonitorCard.GATEWAY -> GatewayDetailsCard(
                                            signal = signal,
                                            isConnected = isConnected,
                                            isExpandedWidth = isExpandedWidth,
                                            isCollapsed = false,
                                            onToggleCollapsed = {},
                                            isEditing = false,
                                            hiddenMetrics = uiState.hiddenGatewayMetrics,
                                            onToggleMetricHidden = onToggleGatewayMetricHidden
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (!isConnected) {
                    item(key = "connection", contentType = "connection") {
                        ConnectionStatusBanner(
                            signal = signal,
                            routerHost = uiState.routerCredentials.host,
                            pollingInterval = uiState.pollingIntervalMs,
                            isRefreshing = uiState.isRefreshing,
                            onPollingIntervalSelected = onPollingIntervalSelected,
                            onRefresh = onRefresh,
                            onOpenRouterSettings = onOpenSettings
                        )
                    }
                }

                if (showTimeRangeBar) {
                    item(key = "time-range", contentType = "time-range") {
                        ChartTimeRangeBar(
                            selectedRange = uiState.chartTimeRange,
                            availableRanges = ChartTimeRange.availableRanges(uiState.saveHistoryToStorage),
                            onRangeSelected = onChartTimeRangeSelected
                        )
                    }
                }

                if (isConnected && packets.hasTrouble) {
                    item(key = "alert", contentType = "alert") {
                        PacketAlertStrip(signal = signal, isConnected = true)
                    }
                }

                val updateState = uiState.appUpdateState
                if (updateState is AppUpdateState.Available && !uiState.isUpdateBannerDismissed) {
                    item(key = "ota-banner", contentType = "ota-banner") {
                        val shape = RoundedCornerShape(8.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), shape)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), shape)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ota_banner_title, updateState.info.versionName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenOtaSettings) {
                                Text(stringResource(R.string.ota_banner_action))
                            }
                            IconButton(
                                onClick = onDismissUpdateBanner,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.ota_banner_dismiss),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                items(items = orderedCards, key = { it }, contentType = { it }) { cardId ->
                    CompositionLocalProvider(LocalMonitorEditMode provides false) {
                        Box(modifier = Modifier.animateItemPlacement()) {
                            when (cardId) {
                                MonitorCard.TRAFFIC -> RouterTrafficCard(
                                    signal = signal,
                                    history = uiState.signalHistory,
                                    chartTimeRange = uiState.chartTimeRange,
                                    onOpenSettings = onOpenSettings,
                                    onOpenOduSession = onOpenOduSession,
                                    chartStyle = uiState.trafficChartStyle,
                                    isCollapsed = MonitorCard.TRAFFIC in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.TRAFFIC) }
                                )

                                MonitorCard.PACKETS -> PacketIntegrityCard(
                                    signal = signal,
                                    isConnected = isConnected,
                                    isExpandedWidth = isExpandedWidth,
                                    isCollapsed = MonitorCard.PACKETS in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.PACKETS) }
                                )

                                MonitorCard.NR -> RadioTechCard(
                                    is5g = true,
                                    uiState = uiState,
                                    isConnected = isConnected,
                                    selectedMetric = selected5gMetric,
                                    onSelectMetric = onSelect5gMetric,
                                    isCollapsed = MonitorCard.NR in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.NR) }
                                )

                                MonitorCard.LTE -> RadioTechCard(
                                    is5g = false,
                                    uiState = uiState,
                                    isConnected = isConnected,
                                    selectedMetric = selected4gMetric,
                                    onSelectMetric = onSelect4gMetric,
                                    isCollapsed = MonitorCard.LTE in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.LTE) }
                                )

                                MonitorCard.CA -> CarrierAggregationCard(
                                    signal = signal,
                                    isCollapsed = MonitorCard.CA in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.CA) }
                                )

                                MonitorCard.GATEWAY -> GatewayDetailsCard(
                                    signal = signal,
                                    isConnected = isConnected,
                                    isExpandedWidth = isExpandedWidth,
                                    isCollapsed = MonitorCard.GATEWAY in collapsed,
                                    onToggleCollapsed = { onToggleCard(MonitorCard.GATEWAY) },
                                    isEditing = false,
                                    hiddenMetrics = uiState.hiddenGatewayMetrics,
                                    onToggleMetricHidden = onToggleGatewayMetricHidden
                                )
                            }
                        }
                    }
                }
            }

            if (!isEditing && orderedCards.isEmpty()) {
                item(key = "all-hidden", contentType = "all-hidden") {
                    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.monitor_edit_all_hidden),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            InstrumentButton(
                                text = stringResource(R.string.monitor_edit_reset),
                                onClick = onResetMonitorLayout,
                                filled = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (isGuestMode) {
                item(key = "guest-signin", contentType = "guest-signin") {
                    GuestSignInStrip(onOpenSettings = onOpenSettings)
                }
            }

            item(key = "footer", contentType = "footer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorEditToolbar(
    activePreset: MonitorPreset,
    canSelectCustom: Boolean,
    onSelectPreset: (MonitorPreset) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    val presetOptions = remember(canSelectCustom) {
        if (canSelectCustom) MonitorPresets.builtInOrder + MonitorPreset.CUSTOM else MonitorPresets.builtInOrder
    }
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.monitor_edit_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presetOptions.forEach { preset ->
                    InstrumentChip(
                        selected = activePreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = monitorPresetLabel(preset)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InstrumentButton(
                    text = stringResource(R.string.monitor_edit_reset),
                    onClick = onReset,
                    filled = false,
                    modifier = Modifier.weight(1f)
                )
                InstrumentButton(
                    text = stringResource(R.string.monitor_edit_done),
                    onClick = onDone,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private data class MonitorStyleOption(
    val label: String,
    val selected: Boolean,
    val onSelect: () -> Unit
)

private data class MonitorCardStyleControl(
    val currentLabel: String,
    val options: List<MonitorStyleOption>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactReorderRow(
    rank: Int,
    title: String,
    isHidden: Boolean,
    isPreviewSelected: Boolean,
    onSelectPreview: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    styleControl: MonitorCardStyleControl?,
    gatewayItemsExpanded: Boolean?,
    onToggleGatewayItems: () -> Unit,
    hiddenGatewayMetrics: Set<String>,
    onToggleGatewayMetricHidden: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val contentAlpha = if (isHidden) 0.55f else 1f
    val rowBg = if (isPreviewSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        Color.Transparent
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .graphicsLayer { alpha = contentAlpha }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onSelectPreview)
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (isHidden) "$rank. $title · ${stringResource(R.string.monitor_edit_hidden_tag)}" else "$rank. $title",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isPreviewSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = when {
                    isHidden -> MaterialTheme.colorScheme.onSurfaceVariant
                    isPreviewSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (styleControl != null && !isHidden) {
                var menuExpanded by remember { mutableStateOf(false) }
                val chipShape = RoundedCornerShape(6.dp)
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(chipShape)
                            .clickable { menuExpanded = true }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant, chipShape)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, chipShape)
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = styleControl.currentLabel,
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        styleControl.options.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        fontWeight = if (option.selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (option.selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                leadingIcon = if (option.selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    menuExpanded = false
                                    option.onSelect()
                                }
                            )
                        }
                    }
                }
            } else if (gatewayItemsExpanded != null) {
                val chipShape = RoundedCornerShape(6.dp)
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(chipShape)
                        .clickable(onClick = onToggleGatewayItems)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(
                                if (gatewayItemsExpanded) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                chipShape
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, chipShape)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.monitor_gateway_items)} ${GatewayMetricId.all.size - hiddenGatewayMetrics.size}/${GatewayMetricId.all.size}",
                            style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                            color = if (gatewayItemsExpanded) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        Icon(
                            imageVector = if (gatewayItemsExpanded) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onToggleHidden, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(
                        if (isHidden) R.string.monitor_edit_show else R.string.monitor_edit_hide
                    ),
                    tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.monitor_move_up),
                    tint = if (canMoveUp) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.monitor_move_down),
                    tint = if (canMoveDown) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (gatewayItemsExpanded == true) {
            val metrics = listOf(
                GatewayMetricId.WAN_IP to stringResource(R.string.metric_wan_ip),
                GatewayMetricId.SIM_NO to stringResource(R.string.metric_sim_no),
                GatewayMetricId.DEVICES to stringResource(R.string.metric_devices),
                GatewayMetricId.TODAY to stringResource(R.string.metric_today),
                GatewayMetricId.MONTH to stringResource(R.string.metric_month),
                GatewayMetricId.CPU_TEMP to stringResource(R.string.metric_cpu_temp),
                GatewayMetricId.UPTIME to stringResource(R.string.metric_uptime),
                GatewayMetricId.SESSION to stringResource(R.string.metric_session),
                GatewayMetricId.RAM to stringResource(R.string.metric_ram),
                GatewayMetricId.OVERLAY to stringResource(R.string.metric_overlay)
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                metrics.forEach { (id, label) ->
                    InstrumentChip(
                        selected = id !in hiddenGatewayMetrics,
                        onClick = { onToggleGatewayMetricHidden(id) },
                        label = label
                    )
                }
            }
        }
    }
}

@Composable
private fun monitorPresetLabel(preset: MonitorPreset): String = stringResource(
    when (preset) {
        MonitorPreset.COMPACT -> R.string.monitor_preset_compact
        MonitorPreset.DAILY -> R.string.monitor_preset_daily
        MonitorPreset.ANTENNA_ALIGN -> R.string.monitor_preset_antenna
        MonitorPreset.DIAGNOSTIC -> R.string.monitor_preset_diagnostic
        MonitorPreset.CUSTOM -> R.string.monitor_preset_custom
    }
)

@Composable
private fun signalChartStyleLabel(style: SignalChartStyle): String = stringResource(
    when (style) {
        SignalChartStyle.LINE -> R.string.chart_style_line
        SignalChartStyle.BAR -> R.string.chart_style_bar
        SignalChartStyle.GAUGE -> R.string.chart_style_gauge
        SignalChartStyle.NUMERIC_ONLY -> R.string.chart_style_numeric
    }
)

@Composable
private fun trafficChartStyleLabel(style: TrafficChartStyle): String = stringResource(
    when (style) {
        TrafficChartStyle.LINE -> R.string.chart_style_line
        TrafficChartStyle.BAR -> R.string.chart_style_bar
        TrafficChartStyle.GAUGE -> R.string.chart_style_gauge
        TrafficChartStyle.NUMERIC_ONLY -> R.string.chart_style_numeric
    }
)

@Composable
private fun GuestSignInStrip(onOpenSettings: () -> Unit) {
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.guest_signin_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.guest_signin_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            InstrumentButton(
                text = stringResource(R.string.guest_signin_action),
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun ChartTimeRangeBar(
    selectedRange: ChartTimeRange,
    availableRanges: List<ChartTimeRange>,
    onRangeSelected: (ChartTimeRange) -> Unit
) {
    val selectedTextColor = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            availableRanges.forEach { rangeOption ->
                val selected = selectedRange == rangeOption
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onRangeSelected(rangeOption) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = rangeOption.shortLabel,
                        style = MonoLabel.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) selectedTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
        }
        InstrumentDivider()
    }
}

@Composable
private fun RadioTechCard(
    is5g: Boolean,
    uiState: DashboardUiState,
    isConnected: Boolean,
    selectedMetric: ChartMetric,
    onSelectMetric: (String) -> Unit,
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier
) {
    val state = uiState.signalState
    SignalTechCard(
        title = stringResource(if (is5g) R.string.tech_5g else R.string.tech_4g),
        isConnected = isConnected,
        band = if (is5g) state.nrBand else state.lteBand,
        rsrp = if (is5g) state.nrRsrp else state.lteRsrp,
        sinr = if (is5g) state.nrSinr else state.lteSinr,
        rsrq = if (is5g) state.nrRsrq else state.lteRsrq,
        pci = if (is5g) state.nrPci else state.ltePci,
        cellId = if (is5g) state.nrCellId else state.lteCellId,
        earfcnOrArfcn = if (is5g) state.nrArfcn else state.lteEarfcn,
        dlFreqMhz = if (is5g) state.nrDlFreqMhz else state.lteDlFreqMhz,
        bandwidth = if (is5g) state.nrBandwidth else state.lteBandwidth,
        bandLockStatus = if (is5g) {
            FrequencyConverter.format5gBandLockCompact(
                state.nrBandLock,
                uiState.supportedBands.effective5gBands.map { it.toString() }
            )
        } else {
            FrequencyConverter.format4gBandLockCompact(
                state.lteBandLock,
                uiState.supportedBands.lte4gBands
            )
        },
        history = uiState.signalHistory,
        chartTimeRange = uiState.chartTimeRange,
        selectedMetric = selectedMetric,
        onMetricSelected = { onSelectMetric(it.name) },
        is5g = is5g,
        modifier = modifier,
        chartStyle = if (is5g) uiState.nrChartStyle else uiState.lteChartStyle,
        isCollapsed = isCollapsed,
        onToggleCollapsed = onToggleCollapsed,
        dragHandleModifier = dragHandleModifier
    )
}

@Composable
private fun DashboardTopBar(
    activeTab: DashboardNavTab,
    signal: com.example.odumonitor.data.model.OduSignalState,
    routerHost: String,
    pollingIntervalMs: Long,
    onPollingIntervalSelected: (Long) -> Unit,
    hasPendingUpdate: Boolean,
    isRouterLoggedIn: Boolean,
    isConnected: Boolean,
    isRefreshing: Boolean,
    isEditingMonitor: Boolean = false,
    onToggleEditMonitor: () -> Unit = {},
    onRefresh: () -> Unit,
    horizontalPad: Dp
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val level = if (isConnected) 0 else 2
    val nextInterval = when (pollingIntervalMs) {
        1000L -> 3000L
        3000L -> 5000L
        else -> 1000L
    }
    val intervalLabel = "${pollingIntervalMs / 1000}s"

    val guestTag = stringResource(R.string.traffic_state_guest)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = horizontalPad, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (activeTab) {
                DashboardNavTab.MONITOR -> {
                    SignalLed(level = level, size = 7.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isConnected) signal.provider else "ZTE MC7500",
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isConnected) {
                                val base = "${signal.connectionType} \u00B7 ${signal.signalBar}/5"
                                if (isRouterLoggedIn) base else "$base \u00B7 $guestTag"
                            } else {
                                routerHost
                            },
                            style = MonoLabel,
                            color = if (isConnected) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                signalColor(2, night)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DashboardNavTab.RADIO -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.radio_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            Text(
                                text = if (isRouterLoggedIn) {
                                    FrequencyConverter.formatBearerModeName(signal.netSelect)
                                } else {
                                    guestTag
                                },
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                DashboardNavTab.ODU -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.odu_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            val sub = when {
                                !isRouterLoggedIn -> guestTag
                                signal.deviceUptimeSeconds != null ->
                                    "${stringResource(R.string.metric_uptime)} ${FrequencyConverter.formatUptime(signal.deviceUptimeSeconds)}"
                                else -> stringResource(R.string.settings_badge_admin)
                            }
                            Text(
                                text = sub,
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                DashboardNavTab.SETTINGS -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        when {
                            hasPendingUpdate -> Text(
                                text = stringResource(R.string.settings_badge_update),
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            isRouterLoggedIn -> Text(
                                text = stringResource(R.string.settings_badge_admin),
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = if (!night) PaleGreenInk else signalColor(0, night)
                            )
                            isConnected -> Text(
                                text = guestTag,
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (activeTab == DashboardNavTab.MONITOR) {
                IconButton(
                    onClick = onToggleEditMonitor,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isEditingMonitor) Icons.Default.Check else Icons.Default.Tune,
                        contentDescription = stringResource(
                            if (isEditingMonitor) R.string.monitor_edit_done else R.string.monitor_edit_action
                        ),
                        tint = if (isEditingMonitor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (activeTab == DashboardNavTab.MONITOR && isConnected && !isEditingMonitor) {
                val intervalShape = RoundedCornerShape(8.dp)
                Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(intervalShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, intervalShape)
                        .clickable { onPollingIntervalSelected(nextInterval) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = intervalLabel,
                        style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            if (activeTab != DashboardNavTab.SETTINGS) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.size(44.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        InstrumentDivider()
    }
}

@Composable
private fun BottomNavigationBar(
    activeTab: DashboardNavTab,
    monitorLabel: String,
    radioLabel: String,
    oduLabel: String,
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val selectedText = MaterialTheme.colorScheme.primary
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = selectedText,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val items = listOf(
        Triple(DashboardNavTab.MONITOR, Icons.Default.SignalCellularAlt, monitorLabel),
        Triple(DashboardNavTab.RADIO, Icons.Default.SettingsInputAntenna, radioLabel),
        Triple(DashboardNavTab.ODU, Icons.Default.Router, oduLabel),
        Triple(DashboardNavTab.SETTINGS, Icons.Default.Tune, settingsLabel)
    )

    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        InstrumentDivider()
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = activeTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.ordinal) },
                    icon = { Icon(imageVector = icon, contentDescription = null) },
                    label = {
                        Text(
                            text = label,
                            style = UnitLabel.copy(
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors
                )
            }
        }
    }
}

@Composable
private fun SideNavigationRail(
    activeTab: DashboardNavTab,
    monitorLabel: String,
    radioLabel: String,
    oduLabel: String,
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val selectedText = MaterialTheme.colorScheme.primary
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = selectedText,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val items = listOf(
        Triple(DashboardNavTab.MONITOR, Icons.Default.SignalCellularAlt, monitorLabel),
        Triple(DashboardNavTab.RADIO, Icons.Default.SettingsInputAntenna, radioLabel),
        Triple(DashboardNavTab.ODU, Icons.Default.Router, oduLabel),
        Triple(DashboardNavTab.SETTINGS, Icons.Default.Tune, settingsLabel)
    )

    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(Modifier.height(16.dp))
        items.forEach { (tab, icon, label) ->
            val selected = activeTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab.ordinal) },
                icon = { Icon(imageVector = icon, contentDescription = null) },
                label = {
                    Text(
                        text = label,
                        style = UnitLabel.copy(
                            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
