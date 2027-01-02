package com.example.odumonitor.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.MonitorPresets
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.dashboard.components.CarrierAggregationCard
import com.example.odumonitor.ui.dashboard.components.GatewayDetailsCard
import com.example.odumonitor.ui.dashboard.components.PacketIntegrityCard
import com.example.odumonitor.ui.dashboard.components.RouterTrafficCard
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTag
import com.example.odumonitor.ui.theme.LocalMonitorEditMode
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabelText

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonitorEditToolbar(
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

@Composable
internal fun MonitorEditReorderCard(
    uiState: DashboardUiState,
    orderedCards: List<String>,
    hiddenCards: Set<String>,
    activePreviewCardId: String?,
    gatewayItemsExpanded: Boolean,
    onSelectPreview: (String) -> Unit,
    onToggleGatewayItems: () -> Unit,
    onToggleGatewayMetricHidden: (String) -> Unit,
    onSetTrafficChartStyle: (TrafficChartStyle) -> Unit,
    onSetNrChartStyle: (SignalChartStyle) -> Unit,
    onSetLteChartStyle: (SignalChartStyle) -> Unit,
    onToggleCardHidden: (String) -> Unit,
    onReorderCard: (String, String) -> Unit
) {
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
                val styleControl: MonitorCardStyleControl? = when (cardId) {
                    MonitorCard.TRAFFIC -> MonitorCardStyleControl(
                        currentLabel = trafficChartStyleLabel(uiState.trafficChartStyle),
                        options = TrafficChartStyle.entries.map { style ->
                            MonitorStyleOption(
                                label = trafficChartStyleLabel(style),
                                selected = uiState.trafficChartStyle == style,
                                onSelect = {
                                    onSelectPreview(cardId)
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
                                    onSelectPreview(cardId)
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
                                    onSelectPreview(cardId)
                                    onSetLteChartStyle(style)
                                }
                            )
                        }
                    )
                    else -> null
                }
                CompactReorderRow(
                    rank = index + 1,
                    title = monitorCardTitle(cardId),
                    isHidden = isHidden,
                    isPreviewSelected = activePreviewCardId == cardId,
                    onSelectPreview = { onSelectPreview(cardId) },
                    canMoveUp = index > 0,
                    canMoveDown = index < orderedCards.lastIndex,
                    styleControl = styleControl,
                    gatewayItemsExpanded = if (cardId == MonitorCard.GATEWAY && !isHidden) {
                        gatewayItemsExpanded
                    } else {
                        null
                    },
                    onToggleGatewayItems = onToggleGatewayItems,
                    hiddenGatewayMetrics = uiState.hiddenGatewayMetrics,
                    onToggleGatewayMetricHidden = onToggleGatewayMetricHidden,
                    onToggleHidden = {
                        onSelectPreview(cardId)
                        onToggleCardHidden(cardId)
                    },
                    onMoveUp = {
                        if (index > 0) {
                            onSelectPreview(cardId)
                            onReorderCard(cardId, orderedCards[index - 1])
                        }
                    },
                    onMoveDown = {
                        if (index < orderedCards.lastIndex) {
                            onSelectPreview(cardId)
                            onReorderCard(cardId, orderedCards[index + 1])
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun MonitorEditPreviewSection(
    cardId: String,
    isHidden: Boolean,
    uiState: DashboardUiState,
    isConnected: Boolean,
    isExpandedWidth: Boolean,
    selected5gMetric: ChartMetric,
    selected4gMetric: ChartMetric,
    onSelect5gMetric: (String) -> Unit,
    onSelect4gMetric: (String) -> Unit,
    onToggleGatewayMetricHidden: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOduSession: () -> Unit
) {
    val signal = uiState.signalState
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlateLabelText(stringResource(R.string.monitor_edit_preview_label, monitorCardTitle(cardId)))
            InstrumentTag(
                text = stringResource(
                    if (isHidden) R.string.monitor_edit_hidden_tag
                    else R.string.monitor_edit_visible_tag
                ),
                accent = !isHidden
            )
        }
        CompositionLocalProvider(LocalMonitorEditMode provides false) {
            Box(modifier = Modifier.graphicsLayer { alpha = if (isHidden) 0.45f else 1f }) {
                when (cardId) {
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
                    imageVector = ImageVector.vectorResource(
                        if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                    ),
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
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_upward),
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
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_downward),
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
private fun monitorCardTitle(cardId: String): String = when (cardId) {
    MonitorCard.TRAFFIC -> stringResource(R.string.section_throughput)
    MonitorCard.PACKETS -> stringResource(R.string.section_link_integrity)
    MonitorCard.NR -> stringResource(R.string.tech_5g)
    MonitorCard.LTE -> stringResource(R.string.tech_4g)
    MonitorCard.CA -> stringResource(R.string.ca_title)
    MonitorCard.GATEWAY -> stringResource(R.string.section_gateway)
    else -> cardId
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
