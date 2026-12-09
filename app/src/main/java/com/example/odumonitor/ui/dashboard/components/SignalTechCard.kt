package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.RetroSkin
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
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val hasValidSignal = isConnected && rsrp != 0
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val isChartVisible = if (is5g) appearanceConfig.show5gChart else appearanceConfig.show4gChart

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp).animateContentSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InstrumentDragHandle(dragHandleModifier)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                val cleanBand = when {
                    band.startsWith("LTE BAND ", ignoreCase = true) -> "B" + band.substringAfter("LTE BAND ", "").trim()
                    band.startsWith("BAND ", ignoreCase = true) -> "B" + band.substringAfter("BAND ", "").trim()
                    else -> band
                }
                val freqPart = dlFreqMhz?.let { "  ${it.toInt()} MHz" } ?: ""
                val displayBand = when {
                    !isConnected -> stringResource(R.string.traffic_state_offline)
                    cleanBand.isNotBlank() && cleanBand != "-" -> {
                        val prefix = if (cleanBand.startsWith("B", true) || cleanBand.startsWith("n", true)) "" else "B"
                        "$prefix$cleanBand$freqPart"
                    }
                    else -> stringResource(R.string.tech_no_signal)
                }

                Spacer(Modifier.width(10.dp))
                InstrumentTag(
                    text = displayBand,
                    selected = false,
                    modifier = Modifier.widthIn(max = 168.dp)
                )

                Spacer(Modifier.width(8.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(8.dp))
                InstrumentSummaryLine(
                    text = stringResource(
                        R.string.card_summary_radio,
                        if (hasValidSignal) "$rsrp" else "--",
                        if (hasValidSignal) "$sinr" else "--",
                        if (hasValidSignal) "$rsrq" else "--"
                    )
                )
            } else {
                Spacer(Modifier.height(16.dp))
                InstrumentDivider()
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricColumnItem(
                        label = stringResource(R.string.tech_rsrp),
                        valueText = if (hasValidSignal) "$rsrp" else "--",
                        unitText = stringResource(R.string.tech_dbm),
                        valueColor = if (hasValidSignal) getRsrpColor(rsrp, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                        isSelected = selectedMetric == ChartMetric.RSRP,
                        onClick = { onMetricSelected(ChartMetric.RSRP) },
                        modifier = Modifier.weight(1f)
                    )

                    MetricSeparator()

                    MetricColumnItem(
                        label = stringResource(R.string.tech_sinr),
                        valueText = if (hasValidSignal) "$sinr" else "--",
                        unitText = stringResource(R.string.tech_db),
                        valueColor = if (hasValidSignal) getSinrColor(sinr, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                        isSelected = selectedMetric == ChartMetric.SINR,
                        onClick = { onMetricSelected(ChartMetric.SINR) },
                        modifier = Modifier.weight(1f)
                    )

                    MetricSeparator()

                    MetricColumnItem(
                        label = stringResource(R.string.tech_rsrq),
                        valueText = if (hasValidSignal) "$rsrq" else "--",
                        unitText = stringResource(R.string.tech_db),
                        valueColor = if (hasValidSignal) getRsrqColor(rsrq, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                        isSelected = selectedMetric == ChartMetric.RSRQ,
                        onClick = { onMetricSelected(ChartMetric.RSRQ) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isChartVisible) {
                    Spacer(Modifier.height(14.dp))
                    InstrumentDivider()
                    Spacer(Modifier.height(12.dp))

                    SignalLineChart(
                        history = history,
                        isConnected = isConnected,
                        metric = selectedMetric,
                        chartTimeRange = chartTimeRange,
                        is5g = is5g
                    )
                }

                Spacer(Modifier.height(14.dp))
                InstrumentDivider()
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val chanPrefix = stringResource(if (is5g) R.string.tech_arfcn else R.string.tech_earfcn)
                    val chanText = if (isConnected && earfcnOrArfcn != null) "$chanPrefix $earfcnOrArfcn" else "$chanPrefix -"
                    val bwText = if (isConnected && bandwidth != null) "  $bandwidth" else ""
                    Text(
                        text = "$chanText$bwText",
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isConnected) {
                            val p = stringResource(R.string.tech_pci)
                            val c = stringResource(R.string.tech_cell_id)
                            "$p ${if (pci > 0) pci else "-"}  $c ${if (cellId > 0) cellId else "-"}"
                        } else {
                            "${stringResource(R.string.tech_pci)} -  ${stringResource(R.string.tech_cell_id)} -"
                        },
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (isConnected && !bandLockStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tech_band_lock_label),
                            style = PlateLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        InstrumentTag(
                            text = bandLockStatus,
                            selected = bandLockStatus != "AUTO"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .padding(vertical = 4.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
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
    Column(
        modifier = modifier
            .heightIn(min = 74.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = PlateLabel,
            color = if (isSelected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = valueText,
                style = MetricValue,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            )
            if (unitText.isNotBlank()) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = unitText,
                    style = UnitLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth(if (isSelected) 0.6f else 0f)
                .height(2.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
        )
    }
}
