package com.example.odumonitor.ui.dashboard

import androidx.compose.animation.AnimatedContent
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
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.ui.common.packetIntegrity
import com.example.odumonitor.ui.dashboard.components.*
import com.example.odumonitor.ui.radio.RadioControlScreen
import com.example.odumonitor.ui.settings.SettingsScreen
import com.example.odumonitor.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    onUpdateCustom4gBands: (Set<Int>) -> Unit = {},
    onUpdateCustom5gBands: (Set<Int>) -> Unit = {},
    onUpdateHistoryRetention: (HistoryRetention) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onAppearanceConfigChanged: (AppearanceConfig) -> Unit = {},
    onWidgetConfigChanged: (WidgetConfig) -> Unit,
    onRouterCredentialsChanged: (RouterCredentials) -> Unit = {},
    onTestRouterLogin: (RouterCredentials) -> Unit = {},
    onNotificationConfigChanged: (NotificationConfig) -> Unit = {},
    onSetNetworkSelect: (String) -> Unit = {},
    onSet4gBandLock: (String, String) -> Unit = { _, _ -> },
    onSet5gBandLock: (String, String) -> Unit = { _, _ -> },
    onLock4gCell: (Int, Int) -> Unit = { _, _ -> },
    onUnlock4gCell: () -> Unit = {},
    onLock5gCell: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onUnlock5gCell: () -> Unit = {},
    onClearRadioMessage: () -> Unit = {}
) {
    val activeNavTab = DashboardNavTab.entries.getOrElse(uiState.selectedTab) { DashboardNavTab.MONITOR }
    var settingsSubTab by rememberSaveable { mutableIntStateOf(0) }
    val selected5gMetric = ChartMetric.entries.firstOrNull { it.name == uiState.selected5gMetric } ?: ChartMetric.SINR
    val selected4gMetric = ChartMetric.entries.firstOrNull { it.name == uiState.selected4gMetric } ?: ChartMetric.SINR

    val isConnected = uiState.signalState.isConnected && uiState.signalState.errorMessage == null
    val motion = LocalMotionScale.current
    val monitorLabel = stringResource(R.string.nav_monitor)
    val radioLabel = stringResource(R.string.nav_radio)
    val settingsLabel = stringResource(R.string.nav_settings)

    val openSettings: () -> Unit = {
        settingsSubTab = 0
        onSelectTab(DashboardNavTab.SETTINGS.ordinal)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 600.dp
        val horizontalPad = if (isExpandedWidth) 32.dp else 18.dp

        val topBarContent: @Composable () -> Unit = {
            DashboardTopBar(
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
                                onOpenSettings = openSettings
                            )
                        }

                        DashboardNavTab.RADIO -> {
                            RadioControlScreen(
                                signalState = uiState.signalState,
                                horizontalPad = horizontalPad,
                                isExecutingRadioCommand = uiState.isExecutingRadioCommand,
                                radioCommandMessage = uiState.radioCommandMessage,
                                custom4gBands = uiState.custom4gBands,
                                custom5gBands = uiState.custom5gBands,
                                onUpdateCustom4gBands = onUpdateCustom4gBands,
                                onUpdateCustom5gBands = onUpdateCustom5gBands,
                                onSetNetworkSelect = onSetNetworkSelect,
                                onSet4gBandLock = onSet4gBandLock,
                                onSet5gBandLock = onSet5gBandLock,
                                onLock4gCell = onLock4gCell,
                                onUnlock4gCell = onUnlock4gCell,
                                onLock5gCell = onLock5gCell,
                                onUnlock5gCell = onUnlock5gCell,
                                onClearRadioMessage = onClearRadioMessage,
                                onGoToRouterLogin = openSettings
                            )
                        }

                        DashboardNavTab.SETTINGS -> {
                            SettingsScreen(
                                selectedSubTab = settingsSubTab,
                                horizontalPad = horizontalPad,
                                onSubTabSelected = { settingsSubTab = it },
                                config = uiState.widgetConfig,
                                appearanceConfig = uiState.appearanceConfig,
                                routerCreds = uiState.routerCredentials,
                                notifConfig = uiState.notificationConfig,
                                historyRetention = uiState.historyRetention,
                                isTestingLogin = uiState.isTestingLogin,
                                loginStatusMessage = uiState.loginStatusMessage,
                                loginStatusSuccess = uiState.loginStatusSuccess,
                                onConfigChanged = onWidgetConfigChanged,
                                onAppearanceConfigChanged = onAppearanceConfigChanged,
                                onRouterCredentialsChanged = onRouterCredentialsChanged,
                                onTestLogin = onTestRouterLogin,
                                onNotificationConfigChanged = onNotificationConfigChanged,
                                onHistoryRetentionChanged = onUpdateHistoryRetention,
                                onClearHistory = onClearHistory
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
    onOpenSettings: () -> Unit
) {
    val signal = uiState.signalState
    val packets = signal.packetIntegrity()
    val collapsed = uiState.collapsedCards
    val stamp = remember(signal.lastUpdated) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(signal.lastUpdated))
    }

    val showCa = uiState.appearanceConfig.showCarrierAggregationCard
    val orderedCards = remember(uiState.cardOrder, showCa) {
        uiState.cardOrder.filter { it != MonitorCard.CA || showCa }
    }
    val listState = rememberLazyListState()
    val spacing = 16.dp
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
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.nav_monitor),
                                style = EditorialDisplay,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.monitor_intro),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.status_updated, stamp),
                            style = MonoLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.monitor_reorder_hint),
                        style = MonoLabel.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            item(key = "connection") {
                ConnectionStatusBanner(
                    signal = signal,
                    routerHost = uiState.routerCredentials.host,
                    pollingInterval = uiState.pollingIntervalMs,
                    chartTimeRange = uiState.chartTimeRange,
                    isRefreshing = uiState.isRefreshing,
                    onPollingIntervalSelected = onPollingIntervalSelected,
                    onChartTimeRangeSelected = onChartTimeRangeSelected,
                    onRefresh = onRefresh,
                    onOpenRouterSettings = onOpenSettings,
                    isCollapsed = MonitorCard.CONNECTION in collapsed,
                    onToggleCollapsed = { onToggleCard(MonitorCard.CONNECTION) }
                )
            }

            if (isConnected && packets.hasTrouble) {
                item(key = "alert") {
                    PacketAlertStrip(signal = signal, isConnected = true)
                }
            }

            items(items = orderedCards, key = { it }) { cardId ->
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

            item(key = "footer") {
                Spacer(Modifier.height(12.dp))
            }
        }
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
    isConnected: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    horizontalPad: Dp
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val level = if (isConnected) 0 else 2

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(horizontal = horizontalPad, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InstrumentWordmark(barHeight = 14.dp)

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(signalContainer(level, night))
                    .border(
                        1.dp,
                        signalColor(level, night).copy(alpha = 0.22f),
                        RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignalLed(level = level, size = 5.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(if (isConnected) R.string.status_online else R.string.status_offline),
                    style = MonoLabel,
                    color = signalColor(level, night)
                )
            }

            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    .clickable(enabled = !isRefreshing, onClick = onRefresh),
                contentAlignment = Alignment.Center
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 1.5.dp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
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
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        InstrumentDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp)
        ) {
            BottomNavItem(
                selected = activeTab == DashboardNavTab.MONITOR,
                onClick = { onSelectTab(DashboardNavTab.MONITOR.ordinal) },
                icon = Icons.Default.SignalCellularAlt,
                label = monitorLabel,
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                selected = activeTab == DashboardNavTab.RADIO,
                onClick = { onSelectTab(DashboardNavTab.RADIO.ordinal) },
                icon = Icons.Default.SettingsInputAntenna,
                label = radioLabel,
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                selected = activeTab == DashboardNavTab.SETTINGS,
                onClick = { onSelectTab(DashboardNavTab.SETTINGS.ordinal) },
                icon = Icons.Default.Tune,
                label = settingsLabel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(5.dp))
        Text(text = label, style = UnitLabel, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .width(16.dp)
                .height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
        )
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
    Column(
        modifier = Modifier
            .width(92.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RailNavItem(
            selected = activeTab == DashboardNavTab.MONITOR,
            onClick = { onSelectTab(DashboardNavTab.MONITOR.ordinal) },
            icon = Icons.Default.SignalCellularAlt,
            label = monitorLabel
        )
        Spacer(Modifier.height(8.dp))
        RailNavItem(
            selected = activeTab == DashboardNavTab.RADIO,
            onClick = { onSelectTab(DashboardNavTab.RADIO.ordinal) },
            icon = Icons.Default.SettingsInputAntenna,
            label = radioLabel
        )
        Spacer(Modifier.height(8.dp))
        RailNavItem(
            selected = activeTab == DashboardNavTab.SETTINGS,
            onClick = { onSelectTab(DashboardNavTab.SETTINGS.ordinal) },
            icon = Icons.Default.Tune,
            label = settingsLabel
        )
    }
}

@Composable
private fun RailNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String
) {
    val tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(text = label, style = UnitLabel, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .width(16.dp)
                .height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
        )
    }
}
