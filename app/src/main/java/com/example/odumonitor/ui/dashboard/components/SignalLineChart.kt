package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.common.TimedMetricPoint
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.getRsrqColor
import com.example.odumonitor.ui.theme.getRsrpColor
import com.example.odumonitor.ui.theme.getSinrColor
import com.example.odumonitor.ui.theme.signalColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun SignalLineChart(
    history: List<OduSignalState>,
    isConnected: Boolean,
    metric: ChartMetric,
    chartTimeRange: ChartTimeRange = ChartTimeRange.FIVE_MINUTES,
    is5g: Boolean,
    liveValue: Float? = null
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val solidGridColor = MaterialTheme.colorScheme.outlineVariant
    val dashedGridColor = MaterialTheme.colorScheme.outline
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val goodColor = signalColor(0, isDark)
    val fairColor = signalColor(1, isDark)
    val poorColor = signalColor(2, isDark)

    val windowEndMs = history.lastOrNull()?.lastUpdated ?: System.currentTimeMillis()
    val windowDurationMs = chartTimeRange.durationMillis.coerceAtLeast(1000L)
    val windowStartMs = windowEndMs - windowDurationMs
    // Screen-off background polling runs every ~15s (plus HTTP/Doze jitter, measured ~22s),
    // so keep the gap threshold above one screen-off interval while still breaking real outages.
    val maxGapMs = maxOf((windowDurationMs / 60L) * 4L, 45_000L)

    val timedPoints = remember(history, metric, is5g, isConnected, windowStartMs) {
        if (!isConnected) {
            emptyList()
        } else {
            history.mapNotNull { state ->
                if (state.lastUpdated < windowStartMs) return@mapNotNull null
                val raw = if (is5g) {
                    when (metric) {
                        ChartMetric.RSRQ -> state.nrRsrq.toFloat()
                        ChartMetric.RSRP -> state.nrRsrp.toFloat()
                        ChartMetric.SINR -> state.nrSinr
                    }
                } else {
                    when (metric) {
                        ChartMetric.RSRQ -> state.lteRsrq.toFloat()
                        ChartMetric.RSRP -> state.lteRsrp.toFloat()
                        ChartMetric.SINR -> state.lteSinr
                    }
                }
                if (metric == ChartMetric.RSRP && raw == 0f) {
                    null
                } else {
                    TimedMetricPoint(state.lastUpdated, raw)
                }
            }
        }
    }

    if (timedPoints.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (!isConnected) {
                    stringResource(R.string.chart_paused_signal)
                } else {
                    stringResource(R.string.chart_collecting)
                },
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
        return
    }

    val (minVal, maxVal, avgVal, currentVal) = remember(timedPoints, liveValue) {
        var min = Float.POSITIVE_INFINITY
        var max = Float.NEGATIVE_INFINITY
        var sum = 0.0
        for (i in timedPoints.indices) {
            val v = timedPoints[i].value
            if (v < min) min = v
            if (v > max) max = v
            sum += v.toDouble()
        }
        if (liveValue != null) {
            if (liveValue < min) min = liveValue
            if (liveValue > max) max = liveValue
        }
        val avg = if (timedPoints.isNotEmpty()) (sum / timedPoints.size).toFloat() else 0f
        val curr = liveValue ?: timedPoints.last().value
        listOf(min, max, avg, curr)
    }

    val yPad = if (minVal == maxVal) 1f else ((maxVal - minVal) * 0.14f).coerceAtLeast(0.5f)
    val yMax = maxVal + yPad
    val yMin = minVal - yPad
    val totalYSpan = (yMax - yMin).coerceAtLeast(1f)
    val yMid = (yMin + yMax) * 0.5f

    val chartHeightDp = 132.dp
    val yAxisWidth = 36.dp

    val metricColor = when (metric) {
        ChartMetric.RSRQ -> getRsrqColor(currentVal.toInt(), isDark)
        ChartMetric.RSRP -> getRsrpColor(currentVal.toInt(), isDark)
        ChartMetric.SINR -> getSinrColor(currentVal, isDark)
    }

    var scrubbedIndex by remember(timedPoints.size, metric, chartTimeRange) { mutableStateOf<Int?>(null) }
    val timeFmtAxis = remember(chartTimeRange) {
        SimpleDateFormat(
            if (chartTimeRange == ChartTimeRange.ONE_MINUTE) "HH:mm:ss" else "HH:mm",
            Locale.getDefault()
        )
    }
    val timeFmtHms = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
    val crosshairDash = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f) }

    val latestPoints by rememberUpdatedState(timedPoints)
    val latestWindowStart by rememberUpdatedState(windowStartMs)
    val latestWindowDuration by rememberUpdatedState(windowDurationMs)

    fun nearestIndexForX(x: Float, width: Float): Int? {
        val pts = latestPoints
        if (pts.isEmpty() || width <= 0f) return null
        val start = latestWindowStart
        val dur = latestWindowDuration
        val targetMs = start + ((x / width).coerceIn(0f, 1f) * dur).toLong()
        var bestIdx = 0
        var bestDist = Long.MAX_VALUE
        for (idx in pts.indices) {
            val d = abs(pts[idx].timestampMs - targetMs)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        return bestIdx
    }

    fun formatMetricValue(v: Float): String = if (metric == ChartMetric.SINR) {
        String.format(Locale.US, "%.1f", v)
    } else {
        v.toInt().toString()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header: Metric + Range on left, Scrub Tooltip or Min/Avg/Max on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${metric.label} \u00B7 ${chartTimeRange.shortLabel.uppercase()}",
                style = PlateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(Modifier.width(8.dp))

            val activeIdx = scrubbedIndex?.takeIf { it in timedPoints.indices }
            if (activeIdx != null) {
                val pt = timedPoints[activeIdx]
                val stamp = timeFmtHms.format(Date(pt.timestampMs))
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.inverseSurface)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$stamp \u00B7 ${formatMetricValue(pt.value)} ${metric.unit}",
                        style = MonoLabel.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.chart_min_avg_max,
                        formatMetricValue(minVal),
                        formatMetricValue(avgVal),
                        "${formatMetricValue(maxVal)} ${metric.unit}"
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
                    text = formatMetricValue(yMax),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
                Text(
                    text = formatMetricValue(yMid),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
                Text(
                    text = formatMetricValue(yMin),
                    style = MonoLabel.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }

            val chartA11ySummary = "${metric.label} chart, min ${formatMetricValue(minVal)}, avg ${formatMetricValue(avgVal)}, max ${formatMetricValue(maxVal)} ${metric.unit}"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .semantics { contentDescription = chartA11ySummary }
                    .pointerInput(metric, chartTimeRange) {
                        detectTapGestures { offset ->
                            val idx = nearestIndexForX(offset.x, size.width.toFloat())
                            scrubbedIndex = if (scrubbedIndex == idx) null else idx
                        }
                    }
                    .pointerInput(metric, chartTimeRange) {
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
                        val width = size.width
                        val height = size.height
                        val padX = 4.dp.toPx()
                        val usableW = (width - padX * 2f).coerceAtLeast(1f)
                        val padY = 4.dp.toPx()
                        val usableH = (height - padY * 2f).coerceAtLeast(1f)
                        fun valueToY(v: Float): Float {
                            val norm = ((v - yMin) / totalYSpan).coerceIn(0f, 1f)
                            return height - (norm * usableH) - padY
                        }
                        fun mapPt(pt: TimedMetricPoint): Offset {
                            val timeFraction = ((pt.timestampMs - windowStartMs).toFloat() / windowDurationMs.toFloat()).coerceIn(0f, 1f)
                            return Offset(padX + timeFraction * usableW, valueToY(pt.value))
                        }

                        val (goodMin, fairMin) = when (metric) {
                            ChartMetric.RSRP -> -80f to -100f
                            ChartMetric.SINR -> 20f to 10f
                            ChartMetric.RSRQ -> -10f to -15f
                        }
                        val goodBottom = valueToY(goodMin).coerceIn(0f, height)
                        val fairBottom = valueToY(fairMin).coerceIn(0f, height)

                        val strokePath = Path()
                        val fillPath = Path()
                        val isolatedPoints = ArrayList<Offset>()
                        if (timedPoints.size == 1) {
                            isolatedPoints.add(mapPt(timedPoints.first()))
                        } else if (timedPoints.size > 1) {
                            val firstOffset = mapPt(timedPoints.first())
                            var segmentStartX = firstOffset.x
                            var prevOffset = firstOffset
                            var prevTs = timedPoints.first().timestampMs
                            var segmentCount = 1

                            strokePath.moveTo(firstOffset.x, firstOffset.y)
                            fillPath.moveTo(firstOffset.x, height)
                            fillPath.lineTo(firstOffset.x, firstOffset.y)

                            for (i in 1 until timedPoints.size) {
                                val pt = timedPoints[i]
                                val currOffset = mapPt(pt)
                                if (pt.timestampMs - prevTs > maxGapMs) {
                                    if (segmentCount == 1) {
                                        isolatedPoints.add(prevOffset)
                                    }
                                    fillPath.lineTo(prevOffset.x, height)
                                    fillPath.lineTo(segmentStartX, height)
                                    fillPath.close()
                                    segmentStartX = currOffset.x
                                    strokePath.moveTo(currOffset.x, currOffset.y)
                                    fillPath.moveTo(currOffset.x, height)
                                    fillPath.lineTo(currOffset.x, currOffset.y)
                                    segmentCount = 1
                                } else {
                                    strokePath.lineTo(currOffset.x, currOffset.y)
                                    fillPath.lineTo(currOffset.x, currOffset.y)
                                    segmentCount++
                                }
                                prevOffset = currOffset
                                prevTs = pt.timestampMs
                            }
                            if (segmentCount == 1) {
                                isolatedPoints.add(prevOffset)
                            }
                            fillPath.lineTo(prevOffset.x, height)
                            fillPath.lineTo(segmentStartX, height)
                            fillPath.close()
                        }

                        val lineStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        val gridStrokePx = 1.dp.toPx()

                        onDrawBehind {
                            val goodAlpha = if (isDark) 0.035f else 0.055f
                            val fairAlpha = if (isDark) 0.02f else 0.045f
                            val poorAlpha = if (isDark) 0.03f else 0.045f
                            if (goodBottom > 0f) {
                                drawRect(
                                    color = goodColor.copy(alpha = goodAlpha),
                                    topLeft = Offset(0f, 0f),
                                    size = Size(width, goodBottom)
                                )
                            }
                            if (fairBottom > goodBottom) {
                                drawRect(
                                    color = fairColor.copy(alpha = fairAlpha),
                                    topLeft = Offset(0f, goodBottom),
                                    size = Size(width, fairBottom - goodBottom)
                                )
                            }
                            if (height > fairBottom) {
                                drawRect(
                                    color = poorColor.copy(alpha = poorAlpha),
                                    topLeft = Offset(0f, fairBottom),
                                    size = Size(width, height - fairBottom)
                                )
                            }

                            drawLine(solidGridColor, Offset(0f, 0f), Offset(width, 0f), gridStrokePx)
                            drawLine(
                                color = dashedGridColor,
                                start = Offset(0f, height / 2f),
                                end = Offset(width, height / 2f),
                                strokeWidth = gridStrokePx,
                                pathEffect = dashEffect
                            )
                            drawLine(solidGridColor, Offset(0f, height), Offset(width, height), gridStrokePx)

                            if (timedPoints.size > 1) {
                                drawPath(path = fillPath, color = metricColor.copy(alpha = 0.08f))
                                drawPath(path = strokePath, color = metricColor, style = lineStroke)
                            }
                            for (pt in isolatedPoints) {
                                drawCircle(color = metricColor, radius = 4.dp.toPx(), center = pt)
                                drawCircle(color = dotCenterColor, radius = 2.dp.toPx(), center = pt)
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val padX = 4.dp.toPx()
                    val usableW = (width - padX * 2f).coerceAtLeast(1f)
                    val padY = 4.dp.toPx()
                    val usableH = (height - padY * 2f).coerceAtLeast(1f)
                    fun mapPt(pt: TimedMetricPoint): Offset {
                        val timeFraction = ((pt.timestampMs - windowStartMs).toFloat() / windowDurationMs.toFloat()).coerceIn(0f, 1f)
                        val norm = ((pt.value - yMin) / totalYSpan).coerceIn(0f, 1f)
                        return Offset(padX + timeFraction * usableW, height - (norm * usableH) - padY)
                    }
                    val activeIdx = scrubbedIndex?.takeIf { it in timedPoints.indices }
                    if (activeIdx != null) {
                        val pt = mapPt(timedPoints[activeIdx])
                        drawLine(
                            color = crosshairColor,
                            start = Offset(pt.x, 0f),
                            end = Offset(pt.x, height),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = crosshairDash
                        )
                        drawCircle(color = metricColor, radius = 5.dp.toPx(), center = pt)
                        drawCircle(color = dotCenterColor, radius = 2.5.dp.toPx(), center = pt)
                    } else if (timedPoints.size > 1) {
                        val latestPoint = mapPt(timedPoints.last())
                        drawCircle(color = metricColor, radius = 3.5.dp.toPx(), center = latestPoint)
                        drawCircle(color = dotCenterColor, radius = 1.5.dp.toPx(), center = latestPoint)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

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
