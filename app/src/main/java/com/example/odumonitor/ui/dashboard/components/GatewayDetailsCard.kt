package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.formatBytesDetailed
import com.example.odumonitor.ui.theme.*
import com.example.odumonitor.util.FrequencyConverter

/**
 * The slow-moving facts about the link: address, SIM, temperature, counters and
 * uptime. They live in their own card so the traffic plate can stay about
 * throughput and the integrity plate can stay about loss.
 */
@Composable
fun GatewayDetailsCard(
    signal: OduSignalState,
    isConnected: Boolean,
    isExpandedWidth: Boolean,
    modifier: Modifier = Modifier,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val hasAuth = isConnected && signal.isRouterLoggedIn
    val dayTotal = signal.dayRxBytes + signal.dayTxBytes
    val monthTotal = signal.monthRxBytes + signal.monthTxBytes
    val metrics = listOf(
        GatewayMetric(
            label = stringResource(R.string.metric_wan_ip),
            value = if (hasAuth) signal.wanIp ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_sim_no),
            value = if (hasAuth) signal.simPhoneNumber ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_cpu_temp),
            value = if (hasAuth) {
                signal.cpuTemp?.let { stringResource(R.string.unit_celsius, it) } ?: "-"
            } else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_devices),
            value = if (hasAuth) signal.connectedDevicesCount.toString() else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_today),
            value = if (hasAuth && dayTotal > 0L) formatBytesDetailed(dayTotal) else "-",
            detail = if (hasAuth && dayTotal > 0L) {
                "\u2193 ${formatBytesDetailed(signal.dayRxBytes)} \u00B7 \u2191 ${formatBytesDetailed(signal.dayTxBytes)}"
            } else null
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_month),
            value = if (hasAuth && monthTotal > 0L) formatBytesDetailed(monthTotal) else "-",
            detail = if (hasAuth && monthTotal > 0L) {
                "\u2193 ${formatBytesDetailed(signal.monthRxBytes)} \u00B7 \u2191 ${formatBytesDetailed(signal.monthTxBytes)}"
            } else null
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_uptime),
            value = if (hasAuth) {
                signal.deviceUptimeSeconds?.let { FrequencyConverter.formatUptime(it) } ?: "-"
            } else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_session),
            value = if (hasAuth && signal.connectionDurationSeconds > 0L) {
                FrequencyConverter.formatUptime(signal.connectionDurationSeconds)
            } else "-",
            mono = true
        )
    )

    val motion = LocalMotionScale.current
    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = if (isCollapsed) 12.dp else 14.dp)
                .animateContentSize(animationSpec = RetroMotion.layout(motion))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapsed),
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

                Spacer(Modifier.width(4.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                InstrumentDragHandle(dragHandleModifier)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(4.dp))
                InstrumentSummaryLine(
                    text = stringResource(
                        R.string.card_summary_gateway,
                        metrics[4].value,
                        metrics[2].value,
                        metrics[3].value
                    )
                )
            } else {
                Spacer(Modifier.height(16.dp))
                InstrumentDivider()
                Spacer(Modifier.height(16.dp))

                val columns = if (isExpandedWidth) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    metrics.chunked(columns).forEach { rowMetrics ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            rowMetrics.forEach { metric ->
                                GatewayMetricItem(metric = metric, modifier = Modifier.weight(1f))
                            }
                            repeat(columns - rowMetrics.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class GatewayMetric(
    val label: String,
    val value: String,
    val mono: Boolean = false,
    val detail: String? = null
)

@Composable
private fun GatewayMetricItem(metric: GatewayMetric, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = metric.label,
            style = PlateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = metric.value,
            style = if (metric.mono) MonoLabel.copy(fontSize = 12.sp) else GridValue,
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
