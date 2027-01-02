package com.example.odumonitor.ui.dashboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.DisplayDensity
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.local.needsTimeSeriesHistory
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.packetIntegrity
import com.example.odumonitor.ui.dashboard.components.CarrierAggregationCard
import com.example.odumonitor.ui.dashboard.components.ConnectionStatusBanner
import com.example.odumonitor.ui.dashboard.components.GatewayDetailsCard
import com.example.odumonitor.ui.dashboard.components.PacketAlertStrip
import com.example.odumonitor.ui.dashboard.components.PacketIntegrityCard
import com.example.odumonitor.ui.dashboard.components.RouterTrafficCard
import com.example.odumonitor.ui.dashboard.components.SignalTechCard
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalDisplayDensity
import com.example.odumonitor.ui.theme.LocalMonitorEditMode
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.util.FrequencyConverter

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MonitorContent(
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
                    MonitorEditReorderCard(
                        uiState = uiState,
                        orderedCards = orderedCards,
                        hiddenCards = hiddenCards,
                        activePreviewCardId = activePreviewCardId,
                        gatewayItemsExpanded = gatewayItemsExpanded,
                        onSelectPreview = { previewCardId = it },
                        onToggleGatewayItems = {
                            previewCardId = MonitorCard.GATEWAY
                            gatewayItemsExpanded = !gatewayItemsExpanded
                        },
                        onToggleGatewayMetricHidden = { metricId ->
                            previewCardId = MonitorCard.GATEWAY
                            onToggleGatewayMetricHidden(metricId)
                        },
                        onSetTrafficChartStyle = onSetTrafficChartStyle,
                        onSetNrChartStyle = onSetNrChartStyle,
                        onSetLteChartStyle = onSetLteChartStyle,
                        onToggleCardHidden = onToggleCardHidden,
                        onReorderCard = onReorderCard
                    )
                }

                if (activePreviewCardId != null) {
                    item(key = "edit-live-preview", contentType = "edit-live-preview") {
                        MonitorEditPreviewSection(
                            cardId = activePreviewCardId,
                            isHidden = activePreviewCardId in hiddenCards,
                            uiState = uiState,
                            isConnected = isConnected,
                            isExpandedWidth = isExpandedWidth,
                            selected5gMetric = selected5gMetric,
                            selected4gMetric = selected4gMetric,
                            onSelect5gMetric = onSelect5gMetric,
                            onSelect4gMetric = onSelect4gMetric,
                            onToggleGatewayMetricHidden = onToggleGatewayMetricHidden,
                            onOpenSettings = onOpenSettings,
                            onOpenOduSession = onOpenOduSession
                        )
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
internal fun RadioTechCard(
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
