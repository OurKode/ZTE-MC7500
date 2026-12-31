package com.example.odumonitor.ui.dashboard.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.TrafficChartStyle
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.formatSpeed
import com.example.odumonitor.ui.theme.*

/**
 * The hero plate: download and upload as two large tabular readings, with the
 * live trace underneath. Packet counters deliberately live in their own card,
 * so this plate never becomes a wall of unrelated numbers.
 */
@Composable
fun RouterTrafficCard(
    signal: OduSignalState,
    history: List<OduSignalState>,
    chartTimeRange: ChartTimeRange,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenOduSession: () -> Unit = onOpenSettings,
    chartStyle: TrafficChartStyle = TrafficChartStyle.LINE,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val motion = LocalMotionScale.current
    val downloadColor = MaterialTheme.colorScheme.primary
    val uploadColor = MaterialTheme.colorScheme.onSurface
    val isConnected = signal.isConnected
    val isWwanDown = isConnected && signal.wwanConnectStatus?.lowercase()?.contains("disconnect") == true

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = RetroMotion.layout(motion))
                .padding(horizontal = 16.dp, vertical = if (isCollapsed) 12.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapsed),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_throughput),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val stateLabel = when {
                    !isConnected -> stringResource(R.string.traffic_state_offline)
                    isWwanDown -> stringResource(R.string.traffic_state_internet_off)
                    signal.isRouterLoggedIn -> stringResource(R.string.traffic_state_admin)
                    else -> stringResource(R.string.traffic_state_guest)
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clickable(onClick = if (isWwanDown) onOpenOduSession else onOpenSettings)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    InstrumentTag(
                        text = stateLabel,
                        accent = isConnected && !isWwanDown && signal.isRouterLoggedIn
                    )
                }

                Spacer(Modifier.width(2.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                InstrumentDragHandle(dragHandleModifier)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(4.dp))
                val hasSpeed = isConnected && !isWwanDown && signal.trafficAvailable
                val dl = if (hasSpeed) formatSpeed(signal.downloadSpeedBps) else "--"
                val ul = if (hasSpeed) formatSpeed(signal.uploadSpeedBps) else "--"
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                val summary = buildAnnotatedString {
                    if (isWwanDown) {
                        withStyle(
                            SpanStyle(
                                color = signalColor(2, LocalRetroSkin.current == RetroSkin.CHARCOAL),
                                fontWeight = FontWeight.SemiBold
                            )
                        ) { append(stringResource(R.string.traffic_internet_off_short)) }
                        withStyle(SpanStyle(color = muted)) { append(" \u00B7 ") }
                    }
                    withStyle(
                        SpanStyle(
                            color = if (hasSpeed) downloadColor else muted,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) { append("\u2193 $dl") }
                    withStyle(SpanStyle(color = muted)) { append(" \u00B7 ") }
                    withStyle(
                        SpanStyle(
                            color = if (hasSpeed) uploadColor else muted,
                            fontWeight = FontWeight.Medium
                        )
                    ) { append("\u2191 $ul") }
                }
                Text(
                    text = summary,
                    style = MonoLabel.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (isWwanDown) it.clickable(onClick = onOpenOduSession) else it }
                )
            } else {
                val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
                if (isWwanDown) {
                    Spacer(Modifier.height(10.dp))
                    val warnFg = signalColor(2, isDark)
                    val warnBg = signalContainer(2, isDark)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(warnBg, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenOduSession)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = stringResource(R.string.traffic_internet_off_banner),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = warnFg
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                InstrumentDivider()
                Spacer(Modifier.height(12.dp))

                if (chartStyle == TrafficChartStyle.GAUGE) {
                    TrafficGaugeMeter(
                        signal = signal,
                        history = history,
                        isConnected = isConnected
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        HeroReadout(
                            label = stringResource(R.string.traffic_download),
                            value = if (isConnected && signal.trafficAvailable) formatSpeed(signal.downloadSpeedBps) else null,
                            peak = if (isConnected && signal.trafficAvailable && signal.peakDownloadSpeedBps > 0L) {
                                formatSpeed(signal.peakDownloadSpeedBps)
                            } else null,
                            color = downloadColor,
                            motionScale = motion,
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        HeroReadout(
                            label = stringResource(R.string.traffic_upload),
                            value = if (isConnected && signal.trafficAvailable) formatSpeed(signal.uploadSpeedBps) else null,
                            peak = if (isConnected && signal.trafficAvailable && signal.peakUploadSpeedBps > 0L) {
                                formatSpeed(signal.peakUploadSpeedBps)
                            } else null,
                            color = uploadColor,
                            motionScale = motion,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                        )
                    }

                    when (chartStyle) {
                        TrafficChartStyle.LINE -> {
                            Spacer(Modifier.height(12.dp))
                            InstrumentDivider()
                            Spacer(Modifier.height(12.dp))
                            ThroughputTrendChart(
                                history = history,
                                chartTimeRange = chartTimeRange,
                                isConnected = isConnected
                            )
                        }
                        TrafficChartStyle.BAR -> {
                            Spacer(Modifier.height(12.dp))
                            InstrumentDivider()
                            Spacer(Modifier.height(12.dp))
                            TrafficBarChart(
                                history = history,
                                chartTimeRange = chartTimeRange,
                                isConnected = isConnected
                            )
                        }
                        TrafficChartStyle.NUMERIC_ONLY, TrafficChartStyle.GAUGE -> Unit
                    }
                }
            }
        }
    }
}

/**
 * Splits "17.8 Mbps" into the numeral and its unit so the value can lead and the
 * unit can sit beside it as a qualifier.
 */
private fun splitReading(reading: String): Pair<String, String> {
    val cut = reading.lastIndexOf(' ')
    return if (cut <= 0) reading to "" else reading.substring(0, cut) to reading.substring(cut + 1)
}

@Composable
private fun HeroReadout(
    label: String,
    value: String?,
    peak: String?,
    color: Color,
    motionScale: Float,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(vertical = 2.dp)) {
        PlateLabelText(text = label)
        Spacer(Modifier.height(8.dp))
        if (value == null) {
            Text(
                text = "--",
                style = HeroNumeral,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val (numeral, unit) = splitReading(value)
            Row(verticalAlignment = Alignment.Bottom) {
                Crossfade(
                    targetState = numeral,
                    animationSpec = RetroMotion.value(motionScale),
                    label = "hero-numeral",
                    modifier = Modifier.weight(1f, fill = false)
                ) { shown ->
                    Text(
                        text = shown,
                        style = HeroNumeral,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = unit,
                        style = UnitLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = peak?.let { stringResource(R.string.traffic_peak, it) } ?: " ",
            style = MonoLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
