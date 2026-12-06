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
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.RetroSkin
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
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current
    val uploadColor = if (night) PaleBlue else PaleBlueInk
    val isConnected = signal.isConnected

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                InstrumentDragHandle(dragHandleModifier)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.section_throughput),
                        style = EditorialTitle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.traffic_subtitle),
                        style = UnitLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clickable(onClick = onOpenSettings)
                ) {
                    InstrumentTag(
                        text = when {
                            !isConnected -> stringResource(R.string.traffic_state_offline)
                            signal.isRouterLoggedIn -> stringResource(R.string.traffic_state_admin)
                            else -> stringResource(R.string.traffic_state_guest)
                        },
                        selected = isConnected && signal.isRouterLoggedIn
                    )
                }

                Spacer(Modifier.width(8.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(8.dp))
                InstrumentSummaryLine(
                    text = stringResource(
                        R.string.card_summary_traffic,
                        if (isConnected) formatSpeed(signal.downloadSpeedBps) else "--",
                        if (isConnected) formatSpeed(signal.uploadSpeedBps) else "--"
                    )
                )
            } else {
                Spacer(Modifier.height(16.dp))
                InstrumentDivider()
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    HeroReadout(
                        label = stringResource(R.string.traffic_download),
                        value = if (isConnected) formatSpeed(signal.downloadSpeedBps) else null,
                        peak = if (isConnected) formatSpeed(signal.peakDownloadSpeedBps) else null,
                        color = MaterialTheme.colorScheme.onSurface,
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
                        value = if (isConnected) formatSpeed(signal.uploadSpeedBps) else null,
                        peak = if (isConnected) formatSpeed(signal.peakUploadSpeedBps) else null,
                        color = uploadColor,
                        motionScale = motion,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                    )
                }

                if (appearanceConfig.showTrafficChart) {
                    Spacer(Modifier.height(16.dp))
                    InstrumentDivider()
                    Spacer(Modifier.height(12.dp))
                    ThroughputTrendChart(
                        history = history,
                        chartTimeRange = chartTimeRange,
                        isConnected = isConnected
                    )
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
                    label = "hero-numeral"
                ) { shown ->
                    Text(
                        text = shown,
                        style = HeroNumeral,
                        color = color,
                        maxLines = 1
                    )
                }
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = unit,
                        style = UnitLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = peak?.let { stringResource(R.string.traffic_peak, it) } ?: " ",
            style = MonoLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
