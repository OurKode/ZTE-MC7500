package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.TimedMetricPoint
import com.example.odumonitor.ui.common.formatSpeed
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleBlue
import com.example.odumonitor.ui.theme.PaleBlueInk
import com.example.odumonitor.ui.theme.PlateLabel

@Composable
fun ThroughputTrendChart(
    history: List<OduSignalState>,
    chartTimeRange: ChartTimeRange,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val dlColor = MaterialTheme.colorScheme.onSurface
    val ulColor = if (isDark) PaleBlue else PaleBlueInk
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

    // Samples without traffic counters (guest session or rejected get_wwandst) are gaps,
    // not 0 B/s, so they must not become a flat zero line.
    val trafficHistory = if (isConnected) history.filter { it.trafficAvailable } else emptyList()
    val dlPoints = trafficHistory.map { TimedMetricPoint(it.lastUpdated, it.downloadSpeedBps.toFloat()) }
    val ulPoints = trafficHistory.map { TimedMetricPoint(it.lastUpdated, it.uploadSpeedBps.toFloat()) }

    val avgDl = if (dlPoints.isNotEmpty()) dlPoints.map { it.value.toDouble() }.average().toLong() else 0L
    val allValues = dlPoints.map { it.value } + ulPoints.map { it.value }
    val actualMax = allValues.maxOrNull() ?: 0f

    // A single burst must not flatten the rest of the range. Scale to the 95th percentile
    // of the positive samples and let the peak readout report the real maximum.
    val positiveValues = allValues.filter { it > 0f }.sorted()
    val scaleMax = if (positiveValues.isEmpty()) {
        actualMax
    } else {
        val index = ((positiveValues.size - 1) * 0.95f).toInt().coerceIn(0, positiveValues.lastIndex)
        positiveValues[index]
    }

    val maxVal = if (scaleMax > 0f) scaleMax else 125_000f // Fallback to 1 Mbps when traffic is 0

    val chartHeightDp = 76.dp

    val windowEndMs = dlPoints.lastOrNull()?.timestampMs ?: System.currentTimeMillis()
    val windowDurationMs = chartTimeRange.durationMillis.coerceAtLeast(1000L)
    val windowStartMs = windowEndMs - windowDurationMs
    val maxGapMs = maxOf((windowDurationMs / 60L) * 4L, 15_000L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "-${chartTimeRange.shortLabel.uppercase()}",
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
            Text(
                text = stringResource(R.string.chart_scale, "0", formatSpeed(maxVal.toLong())),
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
            Text(
                text = "0s",
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeightDp)
                .padding(vertical = 4.dp)
        ) {
            if (!isConnected || history.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (!isConnected) {
                            stringResource(R.string.chart_paused_traffic)
                        } else {
                            stringResource(R.string.chart_collecting_samples)
                        },
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            } else if (trafficHistory.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.chart_traffic_unavailable),
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawLine(gridColor, Offset(0f, 0f), Offset(w, 0f), 1f)
                    drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f)
                    drawLine(gridColor, Offset(0f, h), Offset(w, h), 1f)

                    fun toTimedOffsets(pts: List<TimedMetricPoint>): List<Pair<Long, Offset>> {
                        return pts.map { pt ->
                            val timeFraction = ((pt.timestampMs - windowStartMs).toFloat() / windowDurationMs.toFloat()).coerceIn(0f, 1f)
                            val x = timeFraction * w
                            val norm = (pt.value / maxVal).coerceIn(0f, 1f)
                            val y = h - (norm * (h - 4.dp.toPx())) - 2.dp.toPx()
                            Pair(pt.timestampMs, Offset(x, y))
                        }
                    }

                    fun drawLinearSeries(mapped: List<Pair<Long, Offset>>, color: Color) {
                        if (mapped.isEmpty()) return
                        if (mapped.size == 1) {
                            drawCircle(color = color, radius = 3.dp.toPx(), center = mapped.first().second)
                            return
                        }

                        val linePath = Path()
                        val fillPath = Path()
                        var segStartX = mapped.first().second.x

                        linePath.moveTo(mapped.first().second.x, mapped.first().second.y)
                        fillPath.moveTo(mapped.first().second.x, h)
                        fillPath.lineTo(mapped.first().second.x, mapped.first().second.y)

                        for (i in 1 until mapped.size) {
                            val prev = mapped[i - 1]
                            val curr = mapped[i]
                            if (curr.first - prev.first > maxGapMs) {
                                fillPath.lineTo(prev.second.x, h)
                                fillPath.lineTo(segStartX, h)
                                fillPath.close()

                                segStartX = curr.second.x
                                linePath.moveTo(curr.second.x, curr.second.y)
                                fillPath.moveTo(curr.second.x, h)
                                fillPath.lineTo(curr.second.x, curr.second.y)
                            } else {
                                linePath.lineTo(curr.second.x, curr.second.y)
                                fillPath.lineTo(curr.second.x, curr.second.y)
                            }
                        }

                        fillPath.lineTo(mapped.last().second.x, h)
                        fillPath.lineTo(segStartX, h)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            color = color.copy(alpha = 0.05f)
                        )

                        drawPath(
                            path = linePath,
                            color = color,
                            style = Stroke(
                                width = 1.75.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        drawCircle(
                            color = color,
                            radius = 3.dp.toPx(),
                            center = mapped.last().second
                        )
                    }

                    drawLinearSeries(toTimedOffsets(dlPoints), dlColor)
                    drawLinearSeries(toTimedOffsets(ulPoints), ulColor)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.chart_traffic_title, chartTimeRange.shortLabel.uppercase()),
                style = PlateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.chart_average_peak,
                    if (isConnected) formatSpeed(avgDl) else "--",
                    if (isConnected) formatSpeed(actualMax.toLong()) else "--"
                ),
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
