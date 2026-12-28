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
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.ui.common.packetIntegrity
import com.example.odumonitor.ui.dashboard.components.*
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
    onReorderCard: (String, String) -> Unit = { _, _ -> },
    onUpdateHistoryRetention: (HistoryRetention) -> Unit = {},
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
    val settingsLabel = stringResource(R.string.nav_settings)

    var selectedSettingsSection by rememberSaveable { mutableStateOf(SettingsSection.ROUTER) }
    val openRouterSettings: () -> Unit = {
        selectedSettingsSection = SettingsSection.ROUTER
        onSelectTab(DashboardNavTab.SETTINGS.ordinal)
    }
    val openSystemSettings: () -> Unit = {
        selectedSettingsSection = SettingsSection.SYSTEM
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
                                onReorderCard = onReorderCard,
                                onOpenSettings = openRouterSettings,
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

                        DashboardNavTab.SETTINGS -> {
                            SettingsScreen(
                                horizontalPad = horizontalPad,
                                config = uiState.widgetConfig,
                                appearanceConfig = uiState.appearanceConfig,
                                routerCreds = uiState.routerCredentials,
                                notifConfig = uiState.notificationConfig,
                                historyRetention = uiState.historyRetention,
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
                                onClearHistory = onClearHistory,
                                appUpdateState = uiState.appUpdateState,
                                onCheckForAppUpdate = onCheckForAppUpdate,
                                onDownloadAppUpdate = onDownloadAppUpdate,
                                onCancelAppUpdate = onCancelAppUpdate,
                                onInstallAppUpdate = onInstallAppUpdate,
                                showUpdateDialog = uiState.showUpdateDialog,
                                onOpenUpdateDialog = onOpenUpdateDialog,
                                onDismissUpdateDialog = onDismissUpdateDialog,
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
    onReorderCard: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOtaSettings: () -> Unit,
    onDismissUpdateBanner: () -> Unit
) {
    val signal = uiState.signalState
    val packets = signal.packetIntegrity()
    val collapsed = uiState.collapsedCards

    val isGuestMode = isConnected && !signal.isRouterLoggedIn
    val showCa = uiState.appearanceConfig.showCarrierAggregationCard
    val orderedCards = remember(uiState.cardOrder, showCa, isGuestMode) {
        val loginGated = setOf(MonitorCard.TRAFFIC, MonitorCard.PACKETS, MonitorCard.GATEWAY)
        uiState.cardOrder.filter { id ->
            (id != MonitorCard.CA || showCa) && (!isGuestMode || id !in loginGated)
        }
    }
    val listState = rememberLazyListState()
    val spacing = 14.dp
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val reorder = rememberCardReorderState(
        listState = listState,
        cardKeys = orderedCards,
        spacingPx = spacingPx,
        onMove = onReorderCard
    )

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
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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

            item(key = "time-range", contentType = "time-range") {
                ChartTimeRangeBar(
                    selectedRange = uiState.chartTimeRange,
                    onRangeSelected = onChartTimeRangeSelected
                )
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
                val dragging = reorder.draggingKey == cardId
                val placement = if (dragging) Modifier else Modifier.animateItemPlacement()
                Box(
                    modifier = placement
                        .graphicsLayer {
                            translationY = if (dragging) reorder.dragDelta else 0f
                        }
                        .zIndex(if (dragging) 1f else 0f)
                ) {
                    when (cardId) {
                        MonitorCard.TRAFFIC -> RouterTrafficCard(
                            signal = signal,
                            history = uiState.signalHistory,
                            chartTimeRange = uiState.chartTimeRange,
                            onOpenSettings = onOpenSettings,
                            appearanceConfig = uiState.appearanceConfig,
                            isCollapsed = MonitorCard.TRAFFIC in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.TRAFFIC) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )

                        MonitorCard.PACKETS -> PacketIntegrityCard(
                            signal = signal,
                            isConnected = isConnected,
                            isExpandedWidth = isExpandedWidth,
                            isCollapsed = MonitorCard.PACKETS in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.PACKETS) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )

                        MonitorCard.NR -> RadioTechCard(
                            is5g = true,
                            uiState = uiState,
                            isConnected = isConnected,
                            selectedMetric = selected5gMetric,
                            onSelectMetric = onSelect5gMetric,
                            isCollapsed = MonitorCard.NR in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.NR) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )

                        MonitorCard.LTE -> RadioTechCard(
                            is5g = false,
                            uiState = uiState,
                            isConnected = isConnected,
                            selectedMetric = selected4gMetric,
                            onSelectMetric = onSelect4gMetric,
                            isCollapsed = MonitorCard.LTE in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.LTE) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )

                        MonitorCard.CA -> CarrierAggregationCard(
                            signal = signal,
                            isCollapsed = MonitorCard.CA in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.CA) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )

                        MonitorCard.GATEWAY -> GatewayDetailsCard(
                            signal = signal,
                            isConnected = isConnected,
                            isExpandedWidth = isExpandedWidth,
                            isCollapsed = MonitorCard.GATEWAY in collapsed,
                            onToggleCollapsed = { onToggleCard(MonitorCard.GATEWAY) },
                            dragHandleModifier = Modifier.cardReorderHandle(
                                key = cardId,
                                onStart = { reorder.startDrag(cardId) },
                                onDrag = reorder::dragBy,
                                onStop = reorder::stopDrag
                            )
                        )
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
    onRangeSelected: (ChartTimeRange) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val selectedTextColor = if (night) MaterialTheme.colorScheme.primary else PaleBlueInk
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartTimeRange.entries.forEach { rangeOption ->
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
        appearanceConfig = uiState.appearanceConfig,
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

            if (activeTab == DashboardNavTab.MONITOR && isConnected) {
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
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val selectedText = if (night) MaterialTheme.colorScheme.primary else PaleBlueInk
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
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val selectedText = if (night) MaterialTheme.colorScheme.primary else PaleBlueInk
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
