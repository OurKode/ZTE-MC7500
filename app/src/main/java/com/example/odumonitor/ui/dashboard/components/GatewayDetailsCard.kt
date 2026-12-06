package com.example.odumonitor.ui.dashboard.components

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
import com.example.odumonitor.ui.common.formatBytes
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
    val metrics = listOf(
        GatewayMetric(
            label = stringResource(R.string.metric_wan_ip),
            value = if (isConnected) signal.wanIp ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_sim_no),
            value = if (isConnected) signal.simPhoneNumber ?: "-" else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_cpu_temp),
            value = if (isConnected) {
                signal.cpuTemp?.let { stringResource(R.string.unit_celsius, it) } ?: "-"
            } else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_devices),
            value = if (isConnected) signal.connectedDevicesCount.toString() else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_today),
            value = if (isConnected && signal.dayRxBytes > 0) formatBytes(signal.dayRxBytes) else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_month),
            value = if (isConnected && signal.monthRxBytes > 0) formatBytes(signal.monthRxBytes) else "-"
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_uptime),
            value = if (isConnected) {
                signal.deviceUptimeSeconds?.let { FrequencyConverter.formatUptime(it) } ?: "-"
            } else "-",
            mono = true
        ),
        GatewayMetric(
            label = stringResource(R.string.metric_session),
            value = if (isConnected) FrequencyConverter.formatUptime(signal.connectionDurationSeconds) else "-",
            mono = true
        )
    )

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp).animateContentSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                InstrumentDragHandle(dragHandleModifier)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.section_gateway),
                        style = EditorialTitle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (isConnected) {
                            stringResource(R.string.gateway_subtitle)
                        } else {
                            stringResource(R.string.gateway_subtitle_offline)
                        },
                        style = UnitLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(8.dp))
                InstrumentSummaryLine(
                    text = stringResource(
                        R.string.card_summary_gateway,
                        metrics[0].value,
                        metrics[6].value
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
    val mono: Boolean = false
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
