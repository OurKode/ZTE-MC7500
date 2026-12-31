package com.example.odumonitor.ui.dashboard.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.odumonitor.data.local.SignalChartStyle
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.theme.*

/**
 * One radio technology, one card. The active metric is marked with an ink rule,
 * because the trace below belongs to it; values keep their semantic colour.
 */
@Composable
fun SignalTechCard(
    title: String,
    isConnected: Boolean,
    band: String,
    rsrp: Int,
    sinr: Float,
    rsrq: Int,
    pci: Int,
    cellId: Long,
    history: List<OduSignalState>,
    chartTimeRange: ChartTimeRange,
    selectedMetric: ChartMetric,
    onMetricSelected: (ChartMetric) -> Unit,
    is5g: Boolean,
    modifier: Modifier = Modifier,
    earfcnOrArfcn: Int? = null,
    dlFreqMhz: Float? = null,
    bandwidth: String? = null,
    bandLockStatus: String? = null,
    chartStyle: SignalChartStyle = SignalChartStyle.LINE,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val hasValidSignal = isConnected && rsrp != 0
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current
    val isNumericOnly = chartStyle == SignalChartStyle.NUMERIC_ONLY

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = if (isCollapsed) 12.dp else 14.dp)
                .animateContentSize(animationSpec = RetroMotion.layout(motion))
        ) {
            val cleanBand = when {
                band.startsWith("LTE BAND ", ignoreCase = true) -> "B" + band.substringAfter("LTE BAND ", "").trim()
                band.startsWith("BAND ", ignoreCase = true) -> "B" + band.substringAfter("BAND ", "").trim()
                else -> band
            }
            val displayBand = when {
                !isConnected -> null
                cleanBand.isNotBlank() && cleanBand != "-" -> {
                    val prefix = if (cleanBand.startsWith("B", true) || cleanBand.startsWith("n", true)) "" else "B"
                    "$prefix$cleanBand"
                }
                else -> null
            }
            val headerTitle = if (displayBand != null) "$title \u00B7 $displayBand" else title

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapsed),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerTitle,
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(6.dp))
                if (!isConnected) {
                    InstrumentTag(text = stringResource(R.string.traffic_state_offline), selected = false)
                } else if (!bandLockStatus.isNullOrBlank()) {
                    val lockTag = if (bandLockStatus == "AUTO") "AUTO" else "LOCK: $bandLockStatus"
                    InstrumentTag(
                        text = lockTag,
                        selected = bandLockStatus != "AUTO",
                        modifier = Modifier.widthIn(max = 148.dp)
                    )
                } else {
                    val freqText = dlFreqMhz?.let { "${it.toInt()} MHz" } ?: stringResource(R.string.tech_no_signal)
                    InstrumentTag(
                        text = freqText,
                        accent = displayBand != null,
                        modifier = Modifier.widthIn(max = 148.dp)
                    )
                }

                Spacer(Modifier.width(2.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                InstrumentDragHandle(dragHandleModifier)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(4.dp))
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                val summary = buildAnnotatedString {
                    if (hasValidSignal) {
                        withStyle(SpanStyle(color = getRsrpColor(rsrp, night), fontWeight = FontWeight.SemiBold)) {
                            append("$rsrp dBm")
                        }
                        withStyle(SpanStyle(color = muted)) { append(" \u00B7 ") }
                        withStyle(SpanStyle(color = getSinrColor(sinr, night), fontWeight = FontWeight.SemiBold)) {
                            append("$sinr dB")
                        }
                        withStyle(SpanStyle(color = muted)) { append(" \u00B7 ") }
                        withStyle(SpanStyle(color = getRsrqColor(rsrq, night), fontWeight = FontWeight.SemiBold)) {
                            append("$rsrq dB")
                        }
                    } else {
                        withStyle(SpanStyle(color = muted)) {
                            append("-- dBm \u00B7 -- dB \u00B7 -- dB")
                        }
                    }
                }
                Text(
                    text = summary,
                    style = MonoLabel.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(Modifier.height(10.dp))

                if (chartStyle == SignalChartStyle.GAUGE) {
                    SignalGaugeTriplet(
                        isConnected = isConnected,
                        hasValidSignal = hasValidSignal,
                        rsrp = rsrp,
                        sinr = sinr,
                        rsrq = rsrq
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricColumnItem(
                            label = stringResource(R.string.tech_rsrp),
                            valueText = if (hasValidSignal) "$rsrp" else "--",
                            unitText = stringResource(R.string.tech_dbm),
                            valueColor = if (hasValidSignal) getRsrpColor(rsrp, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                            isSelected = !isNumericOnly && selectedMetric == ChartMetric.RSRP,
                            onClick = if (isNumericOnly) null else ({ onMetricSelected(ChartMetric.RSRP) }),
                            modifier = Modifier.weight(1f)
                        )

                        if (!isNumericOnly && selectedMetric == ChartMetric.RSRQ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight(0.6f)
                                    .width(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }

                        MetricColumnItem(
                            label = stringResource(R.string.tech_sinr),
                            valueText = if (hasValidSignal) "$sinr" else "--",
                            unitText = stringResource(R.string.tech_db),
                            valueColor = if (hasValidSignal) getSinrColor(sinr, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                            isSelected = !isNumericOnly && selectedMetric == ChartMetric.SINR,
                            onClick = if (isNumericOnly) null else ({ onMetricSelected(ChartMetric.SINR) }),
                            modifier = Modifier.weight(1f)
                        )

                        if (!isNumericOnly && selectedMetric == ChartMetric.RSRP) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight(0.6f)
                                    .width(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }

                        MetricColumnItem(
                            label = stringResource(R.string.tech_rsrq),
                            valueText = if (hasValidSignal) "$rsrq" else "--",
                            unitText = stringResource(R.string.tech_db),
                            valueColor = if (hasValidSignal) getRsrqColor(rsrq, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                            isSelected = !isNumericOnly && selectedMetric == ChartMetric.RSRQ,
                            onClick = if (isNumericOnly) null else ({ onMetricSelected(ChartMetric.RSRQ) }),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!isNumericOnly) {
                        Spacer(Modifier.height(10.dp))
                        InstrumentDivider()
                        Spacer(Modifier.height(10.dp))

                        val liveVal = if (!hasValidSignal) null else when (selectedMetric) {
                            ChartMetric.RSRP -> rsrp.toFloat()
                            ChartMetric.SINR -> sinr
                            ChartMetric.RSRQ -> rsrq.toFloat()
                        }
                        when (chartStyle) {
                            SignalChartStyle.LINE -> SignalLineChart(
                                history = history,
                                isConnected = isConnected,
                                metric = selectedMetric,
                                chartTimeRange = chartTimeRange,
                                is5g = is5g,
                                liveValue = liveVal
                            )
                            SignalChartStyle.BAR -> SignalBarChart(
                                history = history,
                                isConnected = isConnected,
                                metric = selectedMetric,
                                chartTimeRange = chartTimeRange,
                                is5g = is5g,
                                liveValue = liveVal
                            )
                            SignalChartStyle.GAUGE, SignalChartStyle.NUMERIC_ONLY -> Unit
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                InstrumentDivider()
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val chanPrefix = stringResource(if (is5g) R.string.tech_arfcn else R.string.tech_earfcn)
                    val chanText = if (isConnected && earfcnOrArfcn != null) "$chanPrefix $earfcnOrArfcn" else "$chanPrefix -"
                    val bwText = if (isConnected && bandwidth != null) " \u00B7 $bandwidth" else ""
                    Text(
                        text = "$chanText$bwText",
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isConnected) {
                            val p = stringResource(R.string.tech_pci)
                            val c = stringResource(R.string.tech_cell_id)
                            "$p ${if (pci > 0) pci else "-"} \u00B7 $c ${if (cellId > 0) cellId else "-"}"
                        } else {
                            "${stringResource(R.string.tech_pci)} - \u00B7 ${stringResource(R.string.tech_cell_id)} -"
                        },
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MetricColumnItem(
    label: String,
    valueText: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    unitText: String = "",
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val motion = LocalMotionScale.current
    val selectedLabelColor = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(10.dp)
    val bg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            Color.Transparent
        },
        animationSpec = RetroMotion.value(motion),
        label = "rf-tile-bg"
    )
    val border by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = RetroMotion.value(motion),
        label = "rf-tile-border"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) selectedLabelColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = RetroMotion.value(motion),
        label = "rf-tile-label"
    )
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(bg, shape)
            .border(if (isSelected) 1.5.dp else 1.dp, border, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = PlateLabel,
            color = labelColor
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = valueText,
                style = MetricValue,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
            if (unitText.isNotBlank()) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = unitText,
                    style = UnitLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}
