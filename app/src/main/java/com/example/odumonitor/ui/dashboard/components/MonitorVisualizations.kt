package com.example.odumonitor.ui.dashboard.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.TrafficGaugeScale
import com.example.odumonitor.data.local.computeSignalBarRange
import com.example.odumonitor.data.local.isValidSignalSample
import com.example.odumonitor.data.local.signalGaugeSpec
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.formatSpeed
import com.example.odumonitor.ui.theme.HeroNumeral
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabelText
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.UnitLabel
import com.example.odumonitor.ui.theme.getRsrpColor
import com.example.odumonitor.ui.theme.getRsrqColor
import com.example.odumonitor.ui.theme.getSinrColor
import com.example.odumonitor.ui.theme.signalColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_BAR_SLOTS = 48

@Composable
fun SignalBarChart(
    history: List<OduSignalState>,
    isConnected: Boolean,
    metric: ChartMetric,
    chartTimeRange: ChartTimeRange,
    is5g: Boolean,
    liveValue: Float?,
    modifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val samples = remember(history, metric, is5g, isConnected) {
        if (!isConnected) {
            emptyList()
        } else {
            history.takeLast(MAX_BAR_SLOTS).map { state ->
                val raw = if (is5g) {
                    when (metric) {
                        ChartMetric.RSRP -> state.nrRsrp.toFloat()
                        ChartMetric.SINR -> state.nrSinr
                        ChartMetric.RSRQ -> state.nrRsrq.toFloat()
                    }
                } else {
                    when (metric) {
                        ChartMetric.RSRP -> state.lteRsrp.toFloat()
                        ChartMetric.SINR -> state.lteSinr
                        ChartMetric.RSRQ -> state.lteRsrq.toFloat()
                    }
                }
                if (isValidSignalSample(metric, raw)) raw else null
            }
        }
    }

    val validValues = remember(samples) { samples.filterNotNull() }
    if (!isConnected || validValues.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(80.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(
                    if (isConnected) R.string.chart_waiting_samples else R.string.traffic_state_offline
                ),
                style = MonoLabel,
                color = mutedColor
            )
        }
        return
    }

    val minSpan = when (metric) {
        ChartMetric.RSRP -> 12f
        ChartMetric.SINR -> 10f
        ChartMetric.RSRQ -> 6f
    }
    val range = remember(validValues, minSpan) { computeSignalBarRange(validValues, minSpan) }
    val span = max(range.endInclusive - range.start, 1f)
    val latestText = liveValue?.let { formatSignalMetricValue(metric, it) } ?: "--"
    val chartDesc = stringResource(
        R.string.cd_signal_bar_chart,
        metric.label,
        chartTimeRange.fullLabel,
        latestText
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDesc },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${metric.label} · ${chartTimeRange.shortLabel}",
                style = MonoLabel,
                color = mutedColor
            )
            Text(
                text = "${formatSignalMetricValue(metric, validValues.min())} .. ${formatSignalMetricValue(metric, validValues.max())}",
                style = MonoLabel,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(104.dp)
            ) {
                val topPad = 4.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + plotH

                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad),
                    end = Offset(size.width, topPad),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad + plotH / 2f),
                    end = Offset(size.width, topPad + plotH / 2f),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, baseY),
                    end = Offset(size.width, baseY),
                    strokeWidth = 1.dp.toPx()
                )

                val slotCount = samples.size.coerceAtLeast(1)
                val slotWidth = size.width / slotCount
                val gap = (slotWidth * 0.22f).coerceIn(1.dp.toPx(), 4.dp.toPx())
                val barWidth = (slotWidth - gap).coerceIn(2.dp.toPx(), 16.dp.toPx())
                val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

                samples.forEachIndexed { index, value ->
                    if (value == null) return@forEachIndexed
                    val normalized = ((value - range.start) / span).coerceIn(0.06f, 1f)
                    val barH = plotH * normalized
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    val y = baseY - barH
                    val color = signalMetricColor(metric, value, night)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

/**
 * Compact 3-in-1 horizontal row of needle-free arc gauges for RSRP, SINR, and RSRQ.
 * Replaces the 3 metric boxes + divider + large single gauge to save ~160dp vertically.
 */
@Composable
fun SignalGaugeTriplet(
    isConnected: Boolean,
    hasValidSignal: Boolean,
    rsrp: Int,
    sinr: Float,
    rsrq: Int,
    modifier: Modifier = Modifier
) {
    val active = isConnected && hasValidSignal
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        CompactSignalGauge(
            metric = ChartMetric.RSRP,
            value = if (active) rsrp.toFloat() else null,
            isConnected = isConnected,
            modifier = Modifier.weight(1f)
        )
        CompactSignalGauge(
            metric = ChartMetric.SINR,
            value = if (active) sinr else null,
            isConnected = isConnected,
            modifier = Modifier.weight(1f)
        )
        CompactSignalGauge(
            metric = ChartMetric.RSRQ,
            value = if (active) rsrq.toFloat() else null,
            isConnected = isConnected,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompactSignalGauge(
    metric: ChartMetric,
    value: Float?,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current
    val spec = remember(metric) { signalGaugeSpec(metric) }
    val hasValue = isConnected && value != null && isValidSignalSample(metric, value)
    val targetFraction = if (hasValue) spec.normalize(value!!) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = RetroMotion.value(motion),
        label = "compact-signal-gauge"
    )

    val poorColor = signalColor(2, night)
    val fairColor = signalColor(1, night)
    val excellentColor = signalColor(0, night)
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.surface
    val valueColor = if (hasValue) signalMetricColor(metric, value!!, night) else MaterialTheme.colorScheme.onSurfaceVariant

    val qualityRes = when {
        !hasValue -> R.string.gauge_state_inactive
        targetFraction >= spec.excellentStartFraction -> R.string.gauge_quality_excellent
        targetFraction >= spec.fairStartFraction -> R.string.gauge_quality_fair
        else -> R.string.gauge_quality_poor
    }
    val qualityLabel = stringResource(qualityRes)
    val formattedValue = if (hasValue) formatSignalMetricValue(metric, value!!, includeUnit = false) else "--"
    val gaugeDesc = stringResource(
        R.string.cd_signal_gauge,
        metric.label,
        if (hasValue) "$formattedValue ${metric.unit}" else qualityLabel,
        qualityLabel
    )

    Column(
        modifier = modifier.semantics { contentDescription = gaugeDesc },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                val strokeW = 7.5.dp.toPx()
                val radius = (minOf(size.width / 2f, size.height - 6.dp.toPx()) - strokeW / 2f)
                    .coerceAtLeast(12f)
                val center = Offset(size.width / 2f, size.height - 6.dp.toPx())
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val roundStroke = Stroke(width = strokeW, cap = StrokeCap.Round)

                if (!hasValue) {
                    drawArc(
                        color = trackColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = roundStroke
                    )
                } else {
                    val zoneAlpha = 0.22f
                    val zoneStroke = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    drawArc(poorColor.copy(alpha = zoneAlpha), 180f, 180f * spec.fairStartFraction, false, arcTopLeft, arcSize, style = zoneStroke)
                    drawArc(
                        fairColor.copy(alpha = zoneAlpha),
                        180f + 180f * spec.fairStartFraction,
                        180f * (spec.excellentStartFraction - spec.fairStartFraction),
                        false,
                        arcTopLeft,
                        arcSize,
                        style = zoneStroke
                    )
                    drawArc(
                        excellentColor.copy(alpha = zoneAlpha),
                        180f + 180f * spec.excellentStartFraction,
                        180f * (1f - spec.excellentStartFraction),
                        false,
                        arcTopLeft,
                        arcSize,
                        style = zoneStroke
                    )
                    val activeSweep = (180f * animatedFraction).coerceIn(0f, 180f)
                    if (activeSweep > 1f) {
                        drawArc(
                            color = valueColor,
                            startAngle = 180f,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = roundStroke
                        )
                    }
                    // Subtle threshold tick marks
                    listOf(spec.fairStartFraction, spec.excellentStartFraction).forEach { frac ->
                        val rad = (180f + 180f * frac) * (PI / 180.0)
                        val inner = radius - strokeW * 0.55f
                        val outer = radius + strokeW * 0.55f
                        drawLine(
                            color = tickColor,
                            start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                            end = Offset(center.x + (cos(rad) * outer).toFloat(), center.y + (sin(rad) * outer).toFloat()),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            }

            Text(
                text = formattedValue,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        Text(
            text = "${metric.label} · ${metric.unit}",
            style = MonoLabel.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SignalGaugeMeter(
    metric: ChartMetric,
    value: Float?,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current
    val spec = remember(metric) { signalGaugeSpec(metric) }
    val hasValue = isConnected && value != null && isValidSignalSample(metric, value)
    val targetFraction = if (hasValue) spec.normalize(value!!) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = RetroMotion.value(motion),
        label = "signal-gauge-needle"
    )

    val poorColor = signalColor(2, night)
    val fairColor = signalColor(1, night)
    val excellentColor = signalColor(0, night)
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.surface
    val valueColor = if (hasValue) signalMetricColor(metric, value!!, night) else MaterialTheme.colorScheme.onSurfaceVariant

    val qualityRes = when {
        !hasValue -> R.string.gauge_state_inactive
        targetFraction >= spec.excellentStartFraction -> R.string.gauge_quality_excellent
        targetFraction >= spec.fairStartFraction -> R.string.gauge_quality_fair
        else -> R.string.gauge_quality_poor
    }
    val qualityLabel = stringResource(qualityRes)
    val formattedValue = if (hasValue) formatSignalMetricValue(metric, value!!, includeUnit = false) else "--"
    val gaugeDesc = stringResource(
        R.string.cd_signal_gauge,
        metric.label,
        if (hasValue) "$formattedValue ${metric.unit}" else qualityLabel,
        qualityLabel
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = gaugeDesc },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .height(142.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                val strokeW = 14.dp.toPx()
                val radius = (minOf(size.width / 2f, size.height - 10.dp.toPx()) - strokeW / 2f)
                    .coerceAtLeast(16f)
                val center = Offset(size.width / 2f, size.height - 10.dp.toPx())
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val roundStroke = Stroke(width = strokeW, cap = StrokeCap.Round)

                if (!hasValue) {
                    drawArc(
                        color = trackColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = roundStroke
                    )
                } else {
                    // Soft base track showing threshold zone proportions, plus solid progress arc (no needle).
                    val zoneAlpha = 0.22f
                    val zoneStroke = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    drawArc(poorColor.copy(alpha = zoneAlpha), 180f, 180f * spec.fairStartFraction, false, arcTopLeft, arcSize, style = zoneStroke)
                    drawArc(
                        fairColor.copy(alpha = zoneAlpha),
                        180f + 180f * spec.fairStartFraction,
                        180f * (spec.excellentStartFraction - spec.fairStartFraction),
                        false,
                        arcTopLeft,
                        arcSize,
                        style = zoneStroke
                    )
                    drawArc(
                        excellentColor.copy(alpha = zoneAlpha),
                        180f + 180f * spec.excellentStartFraction,
                        180f * (1f - spec.excellentStartFraction),
                        false,
                        arcTopLeft,
                        arcSize,
                        style = zoneStroke
                    )

                    val activeSweep = (180f * animatedFraction).coerceIn(0f, 180f)
                    if (activeSweep > 1f) {
                        drawArc(
                            color = valueColor,
                            startAngle = 180f,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = roundStroke
                        )
                    }

                    // Subtle threshold tick marks at fair & excellent boundaries.
                    listOf(spec.fairStartFraction, spec.excellentStartFraction).forEach { frac ->
                        val rad = (180f + 180f * frac) * (PI / 180.0)
                        val inner = radius - strokeW * 0.55f
                        val outer = radius + strokeW * 0.55f
                        drawLine(
                            color = tickColor,
                            start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                            end = Offset(center.x + (cos(rad) * outer).toFloat(), center.y + (sin(rad) * outer).toFloat()),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formattedValue,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        maxLines = 1
                    )
                    if (hasValue) {
                        Text(
                            text = " ${metric.unit}",
                            style = UnitLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                Text(
                    text = "${metric.label} · $qualityLabel",
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatSignalMetricValue(metric, spec.minValue, includeUnit = false),
                style = MonoLabel.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatSignalMetricValue(metric, spec.maxValue, includeUnit = false),
                style = MonoLabel.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TrafficBarChart(
    history: List<OduSignalState>,
    chartTimeRange: ChartTimeRange,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val downloadColor = MaterialTheme.colorScheme.primary
    val uploadColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val samples = remember(history, isConnected) {
        if (!isConnected) {
            emptyList()
        } else {
            history.takeLast(MAX_BAR_SLOTS).map { state ->
                if (state.trafficAvailable) {
                    max(state.downloadSpeedBps, 0L) to max(state.uploadSpeedBps, 0L)
                } else {
                    null
                }
            }
        }
    }

    val validSamples = remember(samples) { samples.filterNotNull() }
    if (!isConnected || validSamples.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(80.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(
                    if (isConnected) R.string.chart_waiting_samples else R.string.traffic_state_offline
                ),
                style = MonoLabel,
                color = mutedColor
            )
        }
        return
    }

    val peakTotalBytesPerSec = remember(validSamples) {
        validSamples.maxOf { (dl, ul) -> dl + ul }
    }
    val ceilingMbps = TrafficGaugeScale.ceilingMbpsFor(liveBytesPerSec = peakTotalBytesPerSec)
    val ceilingBytesPerSec = TrafficGaugeScale.mbpsToBytesPerSec(ceilingMbps).toFloat().coerceAtLeast(1f)
    val ceilingLabel = if (ceilingMbps >= 1000) "1 Gbps" else "$ceilingMbps Mbps"
    val chartDesc = stringResource(
        R.string.cd_traffic_bar_chart,
        chartTimeRange.fullLabel,
        ceilingLabel
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDesc },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = downloadColor, label = stringResource(R.string.traffic_download))
                LegendChip(color = uploadColor, label = stringResource(R.string.traffic_upload))
            }
            Text(
                text = "${chartTimeRange.shortLabel} · $ceilingLabel",
                style = MonoLabel,
                color = mutedColor
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(104.dp)
            ) {
                val topPad = 4.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + plotH

                drawLine(gridColor, Offset(0f, topPad), Offset(size.width, topPad), 1.dp.toPx())
                drawLine(gridColor, Offset(0f, topPad + plotH / 2f), Offset(size.width, topPad + plotH / 2f), 1.dp.toPx())
                drawLine(gridColor, Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())

                val slotCount = samples.size.coerceAtLeast(1)
                val slotWidth = size.width / slotCount
                val gap = (slotWidth * 0.22f).coerceIn(1.dp.toPx(), 4.dp.toPx())
                val barWidth = (slotWidth - gap).coerceIn(2.dp.toPx(), 16.dp.toPx())

                // Stacked DL (bottom) + UL (top) avoids 120 sub-2dp paired bars on 360dp phones.
                samples.forEachIndexed { index, pair ->
                    if (pair == null) return@forEachIndexed
                    val (dl, ul) = pair
                    val dlFrac = (dl.toFloat() / ceilingBytesPerSec).coerceIn(0f, 1f)
                    val ulFrac = (ul.toFloat() / ceilingBytesPerSec).coerceIn(0f, 1f - dlFrac)
                    val dlH = plotH * dlFrac
                    val ulH = plotH * ulFrac
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f

                    if (dlH > 0.5f) {
                        drawRoundRect(
                            color = downloadColor,
                            topLeft = Offset(x, baseY - dlH),
                            size = Size(barWidth, dlH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                    if (ulH > 0.5f) {
                        drawRoundRect(
                            color = uploadColor,
                            topLeft = Offset(x, baseY - dlH - ulH),
                            size = Size(barWidth, ulH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrafficGaugeMeter(
    signal: OduSignalState,
    history: List<OduSignalState>,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScale.current
    val hasSpeed = isConnected && signal.trafficAvailable
    val liveDl = if (hasSpeed) max(signal.downloadSpeedBps, 0L) else 0L
    val liveUl = if (hasSpeed) max(signal.uploadSpeedBps, 0L) else 0L

    // Use visible-window peak rather than unbounded lifetime peak so one old speedtest never pins the needle near 0%.
    val windowPeak = remember(history, liveDl) {
        val histMax = history.asSequence()
            .filter { it.trafficAvailable }
            .maxOfOrNull { max(it.downloadSpeedBps, 0L) } ?: 0L
        max(histMax, liveDl)
    }
    val ceilingMbps = TrafficGaugeScale.ceilingMbpsFor(
        liveBytesPerSec = liveDl,
        windowPeakBytesPerSec = windowPeak
    )
    val targetFraction = if (hasSpeed) TrafficGaugeScale.normalize(liveDl, ceilingMbps) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = RetroMotion.value(motion),
        label = "traffic-gauge-needle"
    )

    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val ceilingLabel = if (ceilingMbps >= 1000) "1 Gbps" else "$ceilingMbps Mbps"
    val midLabel = if (ceilingMbps >= 1000) "500 Mbps" else "${ceilingMbps / 2} Mbps"
    val dlText = if (hasSpeed) formatSpeed(liveDl) else "--"
    val ulText = if (hasSpeed) formatSpeed(liveUl) else "--"
    val gaugeDesc = stringResource(
        R.string.cd_traffic_gauge,
        dlText,
        ulText,
        ceilingLabel
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = gaugeDesc },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 240.dp)
                .fillMaxWidth()
                .height(126.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                val strokeW = 14.dp.toPx()
                val radius = (minOf(size.width / 2f, size.height - 10.dp.toPx()) - strokeW / 2f)
                    .coerceAtLeast(16f)
                val center = Offset(size.width / 2f, size.height - 10.dp.toPx())
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val arcStroke = Stroke(width = strokeW, cap = StrokeCap.Round)

                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = arcStroke
                )
                if (hasSpeed && animatedFraction > 0.005f) {
                    drawArc(
                        color = activeColor,
                        startAngle = 180f,
                        sweepAngle = 180f * animatedFraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = arcStroke
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                PlateLabelText(text = stringResource(R.string.traffic_download))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dlText,
                    style = HeroNumeral.copy(fontSize = 24.sp),
                    color = if (hasSpeed) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "0", style = MonoLabel.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = midLabel, style = MonoLabel.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = ceilingLabel, style = MonoLabel.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${stringResource(R.string.traffic_upload)}: $ulText",
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasSpeed && signal.peakDownloadSpeedBps > 0L) {
                Text(
                    text = stringResource(R.string.traffic_peak, formatSpeed(signal.peakDownloadSpeedBps)),
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Text(
            text = label,
            style = MonoLabel.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun signalMetricColor(metric: ChartMetric, value: Float, isDark: Boolean): Color = when (metric) {
    ChartMetric.RSRP -> getRsrpColor(value.roundToInt(), isDark)
    ChartMetric.SINR -> getSinrColor(value, isDark)
    ChartMetric.RSRQ -> getRsrqColor(value.roundToInt(), isDark)
}

private fun formatSignalMetricValue(
    metric: ChartMetric,
    value: Float,
    includeUnit: Boolean = true
): String {
    val num = when (metric) {
        ChartMetric.SINR -> {
            val rounded = (value * 10f).roundToInt() / 10f
            if (rounded % 1f == 0f) rounded.roundToInt().toString() else rounded.toString()
        }
        ChartMetric.RSRP, ChartMetric.RSRQ -> value.roundToInt().toString()
    }
    return if (includeUnit) "$num ${metric.unit}" else num
}
