package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.TimedMetricPoint
import com.example.odumonitor.ui.common.formatSpeed
import com.example.odumonitor.ui.theme.MonoLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun ThroughputTrendChart(
    history: List<OduSignalState>,
    chartTimeRange: ChartTimeRange,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val dlColor = MaterialTheme.colorScheme.primary
    val dlTextColor = dlColor
    val ulColor = MaterialTheme.colorScheme.onSurfaceVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val solidGridColor = MaterialTheme.colorScheme.outlineVariant
    val dashedGridColor = MaterialTheme.colorScheme.outline

    val windowEndMs = history.lastOrNull()?.lastUpdated ?: System.currentTimeMillis()
    val windowDurationMs = chartTimeRange.durationMillis.coerceAtLeast(1000L)
    val windowStartMs = windowEndMs - windowDurationMs
    // Screen-off background polling runs every ~15s (plus HTTP/Doze jitter, measured ~22s),
    // so keep the gap threshold above one screen-off interval while still breaking real outages.
    val maxGapMs = maxOf((windowDurationMs / 60L) * 4L, 45_000L)

    // Samples without traffic counters (guest session or rejected get_wwandst) are gaps,
    // not 0 B/s, so they must not become a flat zero line. Filter to the active window so
    // older samples never pile up at x = 0 during range switches.
    val trafficHistory = remember(history, isConnected, windowStartMs) {
        if (isConnected) history.filter { it.trafficAvailable && it.lastUpdated >= windowStartMs } else emptyList()
    }
    val dlPoints = remember(trafficHistory) {
        trafficHistory.map { TimedMetricPoint(it.lastUpdated, it.downloadSpeedBps.toFloat()) }
    }
    val ulPoints = remember(trafficHistory) {
        trafficHistory.map { TimedMetricPoint(it.lastUpdated, it.uploadSpeedBps.toFloat()) }
    }

    val (avgDl, actualMax, maxVal) = remember(dlPoints, ulPoints) {
        var dlSum = 0.0
        var peak = 0f
        for (i in dlPoints.indices) {
            val v = dlPoints[i].value
            dlSum += v.toDouble()
            if (v > peak) peak = v
        }
        for (i in ulPoints.indices) {
            val v = ulPoints[i].value
            if (v > peak) peak = v
        }
        val avg = if (dlPoints.isNotEmpty()) (dlSum / dlPoints.size).toLong() else 0L
        val scaleMax = niceAxisMaxBytesPerSec(peak)
        Triple(avg, peak, scaleMax)
    }
    val chartHeightDp = 132.dp
    val yAxisWidth = 36.dp

    var scrubbedIndex by remember(trafficHistory.size, chartTimeRange) { mutableStateOf<Int?>(null) }
    val timeFmtAxis = remember(chartTimeRange) {
        SimpleDateFormat(
            if (chartTimeRange == ChartTimeRange.ONE_MINUTE) "HH:mm:ss" else "HH:mm",
            Locale.getDefault()
        )
    }
    val timeFmtHms = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
    val crosshairDash = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f) }

    val latestHistory by rememberUpdatedState(trafficHistory)
    val latestWindowStart by rememberUpdatedState(windowStartMs)
    val latestWindowDuration by rememberUpdatedState(windowDurationMs)

    fun nearestIndexForX(x: Float, width: Float): Int? {
        val hist = latestHistory
        if (hist.isEmpty() || width <= 0f) return null
        val start = latestWindowStart
        val dur = latestWindowDuration
        val targetMs = start + ((x / width).coerceIn(0f, 1f) * dur).toLong()
        var bestIdx = 0
        var bestDist = Long.MAX_VALUE
        for (idx in hist.indices) {
            val d = abs(hist[idx].lastUpdated - targetMs)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        return bestIdx
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend + Scrub Tooltip / Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dlColor))
                    Text(
                        text = stringResource(R.string.chart_dl_legend),
                        style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                        color = dlTextColor
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(ulColor))
                    Text(
                        text = stringResource(R.string.chart_ul_legend),
                        style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                        color = ulColor
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            val activeIdx = scrubbedIndex?.takeIf { it in trafficHistory.indices }
            if (activeIdx != null) {
                val pt = trafficHistory[activeIdx]
                val stamp = timeFmtHms.format(Date(pt.lastUpdated))
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.inverseSurface)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$stamp · \u2193${formatCompactSpeed(pt.downloadSpeedBps)} \u2191${formatCompactSpeed(pt.uploadSpeedBps)}",
                        style = MonoLabel.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.chart_average_peak,
                        if (isConnected) formatSpeed(avgDl) else "--",
                        if (isConnected) formatSpeed(actualMax.toLong()) else "--"
                    ),
                    style = MonoLabel.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (!isConnected || history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.chart_traffic_unavailable),
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        } else {
            // Y-axis + 132dp Interactive Plot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(yAxisWidth)
                        .fillMaxHeight()
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatAxisSpeed(maxVal),
                        style = MonoLabel.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = formatAxisSpeed(maxVal * 0.5f),
                        style = MonoLabel.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = "0",
                        style = MonoLabel.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End
                    )
                }

                val chartA11ySummary = stringResource(
                    R.string.chart_average_peak,
                    formatSpeed(avgDl),
                    formatSpeed(actualMax.toLong())
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .semantics { contentDescription = "Throughput chart, $chartA11ySummary" }
                        .pointerInput(chartTimeRange) {
                            detectTapGestures { offset ->
                                val idx = nearestIndexForX(offset.x, size.width.toFloat())
                                scrubbedIndex = if (scrubbedIndex == idx) null else idx
                            }
                        }
                        .pointerInput(chartTimeRange) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    scrubbedIndex = nearestIndexForX(offset.x, size.width.toFloat())
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    scrubbedIndex = nearestIndexForX(change.position.x, size.width.toFloat())
                                },
                                onDragEnd = {},
                                onDragCancel = {}
                            )
                        }
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val padX = 4.dp.toPx()
                            val usableW = (w - padX * 2f).coerceAtLeast(1f)
                            val padY = 4.dp.toPx()
                            val usableH = (h - padY * 2f).coerceAtLeast(1f)

                            fun buildSeries(pts: List<TimedMetricPoint>): Triple<Path, Path, List<Offset>> {
                                val linePath = Path()
                                val fillPath = Path()
                                val isolated = ArrayList<Offset>()
                                if (pts.isEmpty()) return Triple(linePath, fillPath, isolated)
                                fun mapPt(pt: TimedMetricPoint): Offset {
                                    val timeFraction = ((pt.timestampMs - windowStartMs).toFloat() / windowDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val x = padX + timeFraction * usableW
                                    val norm = (pt.value / maxVal).coerceIn(0f, 1f)
                                    val y = h - (norm * usableH) - padY
                                    return Offset(x, y)
                                }
                                val firstOffset = mapPt(pts.first())
                                if (pts.size == 1) {
                                    isolated.add(firstOffset)
                                    return Triple(linePath, fillPath, isolated)
                                }

                                var segStartX = firstOffset.x
                                var prevOffset = firstOffset
                                var prevTs = pts.first().timestampMs
                                var segCount = 1
                                linePath.moveTo(firstOffset.x, firstOffset.y)
                                fillPath.moveTo(firstOffset.x, h)
                                fillPath.lineTo(firstOffset.x, firstOffset.y)

                                for (i in 1 until pts.size) {
                                    val pt = pts[i]
                                    val currOffset = mapPt(pt)
                                    if (pt.timestampMs - prevTs > maxGapMs) {
                                        if (segCount == 1) {
                                            isolated.add(prevOffset)
                                        }
                                        fillPath.lineTo(prevOffset.x, h)
                                        fillPath.lineTo(segStartX, h)
                                        fillPath.close()
                                        segStartX = currOffset.x
                                        linePath.moveTo(currOffset.x, currOffset.y)
                                        fillPath.moveTo(currOffset.x, h)
                                        fillPath.lineTo(currOffset.x, currOffset.y)
                                        segCount = 1
                                    } else {
                                        linePath.lineTo(currOffset.x, currOffset.y)
                                        fillPath.lineTo(currOffset.x, currOffset.y)
                                        segCount++
                                    }
                                    prevOffset = currOffset
                                    prevTs = pt.timestampMs
                                }
                                if (segCount == 1) {
                                    isolated.add(prevOffset)
                                }
                                fillPath.lineTo(prevOffset.x, h)
                                fillPath.lineTo(segStartX, h)
                                fillPath.close()
                                return Triple(linePath, fillPath, isolated)
                            }

                            val (dlLine, dlFill, dlIsolated) = buildSeries(dlPoints)
                            val (ulLine, ulFill, ulIsolated) = buildSeries(ulPoints)
                            val ulStroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val dlStroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val gridStrokePx = 1.dp.toPx()

                            onDrawBehind {
                                drawLine(solidGridColor, Offset(0f, 0f), Offset(w, 0f), gridStrokePx)
                                drawLine(
                                    color = dashedGridColor,
                                    start = Offset(0f, h * 0.5f),
                                    end = Offset(w, h * 0.5f),
                                    strokeWidth = gridStrokePx,
                                    pathEffect = dashEffect
                                )
                                drawLine(solidGridColor, Offset(0f, h), Offset(w, h), gridStrokePx)

                                if (ulPoints.size > 1) {
                                    drawPath(path = ulFill, color = ulColor.copy(alpha = 0.04f))
                                    drawPath(path = ulLine, color = ulColor, style = ulStroke)
                                }
                                for (pt in ulIsolated) {
                                    drawCircle(color = ulColor, radius = 3.5.dp.toPx(), center = pt)
                                }

                                if (dlPoints.size > 1) {
                                    drawPath(path = dlFill, color = dlColor.copy(alpha = 0.12f))
                                    drawPath(path = dlLine, color = dlColor, style = dlStroke)
                                }
                                for (pt in dlIsolated) {
                                    drawCircle(color = dlColor, radius = 3.5.dp.toPx(), center = pt)
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val padX = 4.dp.toPx()
                        val usableW = (w - padX * 2f).coerceAtLeast(1f)
                        val padY = 4.dp.toPx()
                        val usableH = (h - padY * 2f).coerceAtLeast(1f)
                        fun mapPt(pt: TimedMetricPoint): Offset {
                            val timeFraction = ((pt.timestampMs - windowStartMs).toFloat() / windowDurationMs.toFloat()).coerceIn(0f, 1f)
                            val x = padX + timeFraction * usableW
                            val norm = (pt.value / maxVal).coerceIn(0f, 1f)
                            val y = h - (norm * usableH) - padY
                            return Offset(x, y)
                        }

                        val activeIdx = scrubbedIndex?.takeIf { it in dlPoints.indices && it in ulPoints.indices }
                        if (activeIdx != null) {
                            val dlPt = mapPt(dlPoints[activeIdx])
                            val ulPt = mapPt(ulPoints[activeIdx])
                            drawLine(
                                color = crosshairColor,
                                start = Offset(dlPt.x, 0f),
                                end = Offset(dlPt.x, h),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = crosshairDash
                            )
                            drawCircle(color = ulColor, radius = 4.dp.toPx(), center = ulPt)
                            drawCircle(color = dotCenterColor, radius = 2.dp.toPx(), center = ulPt)
                            drawCircle(color = dlColor, radius = 5.dp.toPx(), center = dlPt)
                            drawCircle(color = dotCenterColor, radius = 2.5.dp.toPx(), center = dlPt)
                        } else if (dlPoints.isNotEmpty()) {
                            val lastDl = mapPt(dlPoints.last())
                            drawCircle(color = dlColor, radius = 3.5.dp.toPx(), center = lastDl)
                            drawCircle(color = dotCenterColor, radius = 1.5.dp.toPx(), center = lastDl)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Wall-clock X-axis timestamps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = yAxisWidth),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val midMs = windowStartMs + windowDurationMs / 2L
                Text(
                    text = timeFmtAxis.format(Date(windowStartMs)),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeFmtAxis.format(Date(midMs)),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeFmtAxis.format(Date(windowEndMs)),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun niceAxisMaxBytesPerSec(peakBytesPerSec: Float): Float {
    if (!peakBytesPerSec.isFinite() || peakBytesPerSec <= 0f) return 125_000f
    val targetBps = peakBytesPerSec * 8f * 1.12f
    val exponent = kotlin.math.floor(kotlin.math.log10(targetBps.toDouble()))
    val magnitude = Math.pow(10.0, exponent)
    val fraction = targetBps / magnitude
    val niceFraction = when {
        fraction <= 1.0 -> 1.0
        fraction <= 1.5 -> 1.5
        fraction <= 2.0 -> 2.0
        fraction <= 3.0 -> 3.0
        fraction <= 4.0 -> 4.0
        fraction <= 5.0 -> 5.0
        fraction <= 6.0 -> 6.0
        fraction <= 8.0 -> 8.0
        else -> 10.0
    }
    return ((niceFraction * magnitude) / 8.0).toFloat().coerceAtLeast(peakBytesPerSec * 1.05f)
}

private fun formatAxisSpeed(bytesPerSec: Float): String {
    if (!bytesPerSec.isFinite() || bytesPerSec <= 0f) return "0"
    val bps = bytesPerSec * 8f
    return when {
        bps >= 1_000_000f -> {
            val mbps = bps / 1_000_000f
            if (mbps < 10f && mbps % 1f != 0f) String.format(Locale.US, "%.1fM", mbps)
            else String.format(Locale.US, "%.0fM", mbps)
        }
        bps >= 1_000f -> String.format(Locale.US, "%.0fK", bps / 1_000f)
        else -> String.format(Locale.US, "%.0fb", bps)
    }
}

private fun formatCompactSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0b"
    val bps = bytesPerSec * 8.0
    return when {
        bps >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", bps / 1_000_000.0)
        bps >= 1_000.0 -> String.format(Locale.US, "%.0fK", bps / 1_000.0)
        else -> String.format(Locale.US, "%.0fb", bps)
    }
}
