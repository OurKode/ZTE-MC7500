package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The top plate: who we are talking to, how often, and over what window.
 * When the link is down the same plate becomes the alarm, because an interface
 * should not grow a second face when it fails.
 */
@Composable
fun ConnectionStatusBanner(
    signal: OduSignalState,
    routerHost: String,
    pollingInterval: Long,
    chartTimeRange: ChartTimeRange,
    isRefreshing: Boolean,
    onPollingIntervalSelected: (Long) -> Unit,
    onChartTimeRangeSelected: (ChartTimeRange) -> Unit,
    onRefresh: () -> Unit,
    onOpenRouterSettings: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {}
) {
    val isOk = signal.isConnected && signal.errorMessage == null
    val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(signal.lastUpdated))

    if (!isOk) {
        InstrumentPlate(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.errorContainer,
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "!",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.status_link_lost),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stamp,
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = signal.errorMessage ?: stringResource(R.string.status_link_lost_detail),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = routerHost,
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = MaterialTheme.shapes.small,
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp)
                    ) {
                        Text(
                            text = if (isRefreshing) stringResource(R.string.action_contacting)
                            else stringResource(R.string.action_retry),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenRouterSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.32f)),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(stringResource(R.string.action_router_ip), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    } else {
        val nextInterval = when (pollingInterval) {
            1000L -> 3000L
            3000L -> 5000L
            else -> 1000L
        }
        val intervalLabel = "${pollingInterval / 1000}s"

        InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SignalLed(level = 0, size = 7.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = signal.provider,
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$routerHost \u00B7 $stamp",
                            style = MonoLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    InstrumentTag(
                        text = "${signal.connectionType}  ${signal.signalBar}/5",
                        selected = true
                    )

                    Spacer(Modifier.width(8.dp))
                    InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                }

                if (!isCollapsed) {
                    Spacer(Modifier.height(14.dp))
                    InstrumentDivider()
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onPollingIntervalSelected(nextInterval) }
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.status_refresh, intervalLabel),
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        Text(
                            text = stringResource(R.string.status_range),
                            style = PlateLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ChartTimeRange.entries.forEach { rangeOption ->
                            val isSelected = chartTimeRange == rangeOption
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onChartTimeRangeSelected(rangeOption) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = rangeOption.shortLabel.uppercase(),
                                    style = MonoLabel,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    Modifier
                                        .width(14.dp)
                                        .height(2.dp)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.onSurface
                                            else Color.Transparent
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
