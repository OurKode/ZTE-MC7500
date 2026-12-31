package com.example.odumonitor.ui.dashboard.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.formatBytes
import com.example.odumonitor.ui.common.formatBytesDetailed
import com.example.odumonitor.ui.dashboard.GatewayMetricId
import com.example.odumonitor.ui.theme.*
import com.example.odumonitor.util.FrequencyConverter

/**
 * The slow-moving facts about the link: address, SIM, temperature, counters and
 * uptime. In Monitor Edit Mode every metric can be toggled visible or hidden live.
 */
@Composable
fun GatewayDetailsCard(
    signal: OduSignalState,
    isConnected: Boolean,
    isExpandedWidth: Boolean,
    modifier: Modifier = Modifier,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier,
    isEditing: Boolean = false,
    hiddenMetrics: Set<String> = emptySet(),
    onToggleMetricHidden: (String) -> Unit = {}
) {
    val hasAuth = isConnected && signal.isRouterLoggedIn
    val dayTotal = signal.dayRxBytes + signal.dayTxBytes
    val monthTotal = signal.monthRxBytes + signal.monthTxBytes

    val connectionMetrics = listOf(
        GatewayMetric(
            id = GatewayMetricId.WAN_IP,
            label = stringResource(R.string.metric_wan_ip),
            value = if (hasAuth) signal.wanIp ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            id = GatewayMetricId.SIM_NO,
            label = stringResource(R.string.metric_sim_no),
            value = if (hasAuth) signal.simPhoneNumber ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            id = GatewayMetricId.DEVICES,
            label = stringResource(R.string.metric_devices),
            value = if (hasAuth) stringResource(R.string.metric_devices_count, signal.connectedDevicesCount) else "-"
        )
    )
    val quotaMetrics = listOf(
        GatewayMetric(
            id = GatewayMetricId.TODAY,
            label = stringResource(R.string.metric_today),
            value = if (hasAuth && dayTotal > 0L) formatBytesDetailed(dayTotal) else "-",
            detail = if (hasAuth && dayTotal > 0L) {
                "\u2193 ${formatBytesDetailed(signal.dayRxBytes)} \u00B7 \u2191 ${formatBytesDetailed(signal.dayTxBytes)}"
            } else null
        ),
        GatewayMetric(
            id = GatewayMetricId.MONTH,
            label = stringResource(R.string.metric_month),
            value = if (hasAuth && monthTotal > 0L) formatBytesDetailed(monthTotal) else "-",
            detail = if (hasAuth && monthTotal > 0L) {
                "\u2193 ${formatBytesDetailed(signal.monthRxBytes)} \u00B7 \u2191 ${formatBytesDetailed(signal.monthTxBytes)}"
            } else null
        )
    )
    val deviceMetrics = listOf(
        GatewayMetric(
            id = GatewayMetricId.CPU_TEMP,
            label = stringResource(R.string.metric_cpu_temp),
            value = if (hasAuth) {
                signal.cpuTemp?.let { stringResource(R.string.unit_celsius, it) } ?: "-"
            } else "-"
        ),
        GatewayMetric(
            id = GatewayMetricId.UPTIME,
            label = stringResource(R.string.metric_uptime),
            value = if (hasAuth) {
                signal.deviceUptimeSeconds?.let { FrequencyConverter.formatUptime(it) } ?: "-"
            } else "-",
            mono = true
        ),
        GatewayMetric(
            id = GatewayMetricId.SESSION,
            label = stringResource(R.string.metric_session),
            value = if (hasAuth && signal.connectionDurationSeconds > 0L) {
                FrequencyConverter.formatUptime(signal.connectionDurationSeconds)
            } else "-",
            mono = true
        ),
        GatewayMetric(
            id = GatewayMetricId.RAM,
            label = stringResource(R.string.metric_ram),
            value = if (hasAuth && signal.memAvailableKb != null) {
                formatBytes(signal.memAvailableKb * 1024L)
            } else "-",
            detail = if (hasAuth && signal.memTotalKb != null) {
                stringResource(R.string.metric_of_total, formatBytes(signal.memTotalKb * 1024L))
            } else null,
            mono = true
        ),
        GatewayMetric(
            id = GatewayMetricId.OVERLAY,
            label = stringResource(R.string.metric_overlay),
            value = if (hasAuth && signal.flashUsedKb != null) {
                val pct = signal.flashUsePercent?.let { " ($it)" } ?: ""
                "${formatBytes(signal.flashUsedKb * 1024L)}$pct"
            } else "-",
            detail = if (hasAuth && signal.flashSizeKb != null) {
                stringResource(R.string.metric_of_total, formatBytes(signal.flashSizeKb * 1024L))
            } else null,
            mono = true
        )
    )

    val visibleConnection = if (isEditing) connectionMetrics else connectionMetrics.filter { it.id !in hiddenMetrics }
    val visibleQuota = if (isEditing) quotaMetrics else quotaMetrics.filter { it.id !in hiddenMetrics }
    val visibleDevice = if (isEditing) deviceMetrics else deviceMetrics.filter { it.id !in hiddenMetrics }

    val motion = LocalMotionScale.current
    val effectiveCollapsed = isCollapsed && !isEditing

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = if (effectiveCollapsed) 12.dp else 14.dp)
                .animateContentSize(animationSpec = RetroMotion.layout(motion))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isEditing, onClick = onToggleCollapsed),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_gateway),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!isEditing) {
                    Spacer(Modifier.width(4.dp))
                    InstrumentCollapseToggle(collapsed = effectiveCollapsed, onToggle = onToggleCollapsed)
                }
                InstrumentDragHandle(dragHandleModifier)
            }

            if (effectiveCollapsed) {
                val parts = listOfNotNull(
                    quotaMetrics[0].takeIf { it.id !in hiddenMetrics }?.value,
                    deviceMetrics[0].takeIf { it.id !in hiddenMetrics }?.value,
                    connectionMetrics[2].takeIf { it.id !in hiddenMetrics }?.value
                )
                if (parts.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    InstrumentSummaryLine(text = parts.joinToString(" · "))
                }
            } else {
                val groups = listOfNotNull(
                    visibleConnection.takeIf { it.isNotEmpty() }?.let {
                        Triple(
                            stringResource(R.string.gateway_group_connection),
                            it,
                            if (isExpandedWidth) 3 else 2
                        )
                    },
                    visibleQuota.takeIf { it.isNotEmpty() }?.let {
                        Triple(stringResource(R.string.gateway_group_quota), it, 2)
                    },
                    visibleDevice.takeIf { it.isNotEmpty() }?.let {
                        Triple(
                            stringResource(R.string.gateway_group_device),
                            it,
                            if (isExpandedWidth) 5 else 2
                        )
                    }
                )
                groups.forEachIndexed { index, (title, metrics, cols) ->
                    Spacer(Modifier.height(14.dp))
                    if (index > 0 || !isEditing) {
                        InstrumentDivider()
                        Spacer(Modifier.height(14.dp))
                    } else {
                        InstrumentDivider()
                        Spacer(Modifier.height(12.dp))
                    }
                    GatewayMetricGroup(
                        title = title,
                        metrics = metrics,
                        columns = cols,
                        isEditing = isEditing,
                        hiddenMetrics = hiddenMetrics,
                        onToggleMetricHidden = onToggleMetricHidden
                    )
                }
            }
        }
    }
}

@Composable
private fun GatewayMetricGroup(
    title: String,
    metrics: List<GatewayMetric>,
    columns: Int,
    isEditing: Boolean,
    hiddenMetrics: Set<String>,
    onToggleMetricHidden: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = PlateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(if (isEditing) 8.dp else 14.dp)) {
            metrics.chunked(columns).forEach { rowMetrics ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isEditing) 8.dp else 16.dp)
                ) {
                    rowMetrics.forEach { metric ->
                        GatewayMetricItem(
                            metric = metric,
                            isEditing = isEditing,
                            isHidden = metric.id in hiddenMetrics,
                            onToggleHidden = { onToggleMetricHidden(metric.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowMetrics.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class GatewayMetric(
    val id: String,
    val label: String,
    val value: String,
    val mono: Boolean = false,
    val detail: String? = null
)

@Composable
private fun GatewayMetricItem(
    metric: GatewayMetric,
    isEditing: Boolean,
    isHidden: Boolean,
    onToggleHidden: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editShape = RoundedCornerShape(8.dp)
    val itemMod = if (isEditing) {
        modifier
            .clip(editShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isHidden) 0.2f else 0.45f), editShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, editShape)
            .clickable(onClick = onToggleHidden)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .alpha(if (isHidden) 0.5f else 1f)
    } else {
        modifier
    }

    Column(itemMod) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metric.label,
                style = PlateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (isEditing) {
                Icon(
                    imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(
                        if (isHidden) R.string.monitor_edit_show else R.string.monitor_edit_hide
                    ),
                    tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = metric.value,
            style = (if (metric.mono) MonoLabel.copy(fontSize = 12.sp) else GridValue).copy(
                textDecoration = if (isEditing && isHidden) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!metric.detail.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = metric.detail,
                style = MonoLabel.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
