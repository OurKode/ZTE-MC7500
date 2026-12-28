package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.PacketIntegrity
import com.example.odumonitor.ui.common.formatCount
import com.example.odumonitor.ui.common.formatLoss
import com.example.odumonitor.ui.common.packetIntegrity
import com.example.odumonitor.ui.theme.*

/**
 * The plate that answers "is the link actually delivering packets?".
 *
 * It leads with the loss rate, then keeps all four router counters visible:
 * RX/TX errors and RX/TX drops. A clean link stays white and quiet; the moment
 * anything is non-zero the card takes the warning tint and the badge names the
 * worst thing that happened, because a dropped packet is never cosmetic.
 */
@Composable
fun PacketIntegrityCard(
    signal: OduSignalState,
    isConnected: Boolean,
    isExpandedWidth: Boolean,
    modifier: Modifier = Modifier,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val packets = signal.packetIntegrity()
    val hasCounters = isConnected && packets.hasCounters
    val hasAlert = hasCounters && packets.hasSignificantTrouble
    val severity = if (hasAlert) packets.severity else 0
    val cardColor = if (hasAlert) signalContainer(severity, night) else MaterialTheme.colorScheme.surface
    val borderColor = if (hasAlert) {
        signalColor(severity, night).copy(alpha = 0.32f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    val motion = LocalMotionScale.current
    InstrumentPlate(
        modifier = modifier.fillMaxWidth(),
        color = cardColor,
        borderColor = borderColor
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = if (isCollapsed) 12.dp else 14.dp)
                .animateContentSize(animationSpec = RetroMotion.layout(motion))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapsed),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_link_integrity),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                PacketStatusBadge(packets = packets, isConnected = isConnected, severity = severity)

                Spacer(Modifier.width(2.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                InstrumentDragHandle(dragHandleModifier)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(4.dp))
                InstrumentSummaryLine(
                    text = stringResource(
                        R.string.card_summary_packets,
                        if (hasCounters) formatLoss(packets.lossFraction) else "--",
                        if (hasCounters) formatCount(packets.errorTotal) else "--",
                        if (hasCounters) formatCount(packets.dropTotal) else "--"
                    )
                )
            } else {
                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (hasCounters) formatLoss(packets.lossFraction) else "--",
                        style = HeroNumeral,
                        color = if (hasAlert) signalColor(severity, night) else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.packet_loss_today),
                        style = PlateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))
                LossCompositionBar(
                    packets = packets,
                    hasCounters = hasCounters,
                    night = night
                )

                Spacer(Modifier.height(16.dp))
                InstrumentDivider()
                Spacer(Modifier.height(14.dp))

                val counters = listOf(
                    stringResource(R.string.packet_rx_errors) to packets.rxErrors,
                    stringResource(R.string.packet_tx_errors) to packets.txErrors,
                    stringResource(R.string.packet_rx_drops) to packets.rxDrops,
                    stringResource(R.string.packet_tx_drops) to packets.txDrops
                )
                val columns = if (isExpandedWidth) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    counters.chunked(columns).forEach { rowCounters ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCounters.forEach { (label, value) ->
                                PacketCounter(
                                    label = label,
                                    value = if (hasCounters) value else null,
                                    alertLevel = if (hasCounters && value > 0L && hasAlert) severity else 0,
                                    night = night,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowCounters.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                InstrumentDivider()
                Spacer(Modifier.height(10.dp))

                val footer = when {
                    !isConnected -> stringResource(R.string.packet_waiting_detail)
                    !packets.hasCounters -> stringResource(R.string.packet_unknown_detail)
                    else -> stringResource(
                        R.string.packet_across,
                        formatCount(packets.packetTotal)
                    )
                }
                Text(
                    text = footer,
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * A one-line alert that sits above the dashboard when the day already has
 * losses. It repeats the numbers on purpose: the card below explains them, this
 * strip is the thing the eye catches on first load.
 */
@Composable
fun PacketAlertStrip(
    signal: OduSignalState,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val packets = signal.packetIntegrity()
    if (!isConnected || !packets.hasSignificantTrouble) return
    val severity = packets.severity
    val ink = signalColor(severity, night)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(signalContainer(severity, night))
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(width = 3.dp, height = 30.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ink)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.packet_alert_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = ink,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        R.string.packet_alert_body,
                        formatCount(packets.errorTotal),
                        formatCount(packets.dropTotal),
                        formatLoss(packets.lossFraction)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = ink.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun PacketStatusBadge(packets: PacketIntegrity, isConnected: Boolean, severity: Int) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val hasCounters = isConnected && packets.hasCounters
    val level = when {
        !hasCounters -> 1
        packets.hasSignificantTrouble -> severity
        else -> 0
    }
    val label = when {
        !isConnected -> stringResource(R.string.packet_state_waiting)
        !packets.hasCounters -> stringResource(R.string.packet_state_unknown)
        severity >= 2 -> stringResource(R.string.packet_degraded)
        severity == 1 -> stringResource(R.string.packet_watch)
        packets.hasTrouble -> stringResource(R.string.packet_minor)
        else -> stringResource(R.string.packet_clean)
    }
    val foreground = when {
        !hasCounters -> MaterialTheme.colorScheme.onSurfaceVariant
        packets.hasTrouble && !packets.hasSignificantTrouble -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> signalColor(level, night)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (hasCounters && (!packets.hasTrouble || packets.hasSignificantTrouble)) {
            SignalLed(level = level, size = 6.dp)
        }
        Text(
            text = label,
            style = MonoLabel.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
            color = foreground,
            maxLines = 1
        )
    }
}

/**
 * Loss is usually a handful of packets out of tens of millions, so a linear bar
 * would be a single invisible pixel. This bar shows the composition of the loss
 * (drops versus errors) and stays full and green when the counters prove the
 * link is clean. Without counters the track stays empty: silence is not health.
 */
@Composable
private fun LossCompositionBar(packets: PacketIntegrity, hasCounters: Boolean, night: Boolean) {
    val trackShape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(trackShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        when {
            !hasCounters -> Unit
            !packets.hasTrouble -> Box(
                Modifier
                    .fillMaxSize()
                    .background(signalContainer(0, night))
            )
            else -> {
                val total = packets.badTotal.toFloat().coerceAtLeast(1f)
                Row(modifier = Modifier.fillMaxSize()) {
                    if (packets.dropTotal > 0L) {
                        Box(
                            Modifier
                                .weight(packets.dropTotal / total)
                                .fillMaxHeight()
                                .background(signalColor(2, night))
                        )
                    }
                    if (packets.errorTotal > 0L) {
                        Box(
                            Modifier
                                .weight(packets.errorTotal / total)
                                .fillMaxHeight()
                                .background(signalColor(1, night))
                        )
                    }
                }
            }
        }
    }

    if (hasCounters && packets.hasTrouble) {
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (packets.dropTotal > 0L) {
                Text(
                    text = "${stringResource(R.string.packet_degraded)} ${formatCount(packets.dropTotal)}",
                    style = MonoLabel,
                    color = signalColor(2, night)
                )
            }
            if (packets.errorTotal > 0L) {
                Text(
                    text = "${stringResource(R.string.packet_watch)} ${formatCount(packets.errorTotal)}",
                    style = MonoLabel,
                    color = signalColor(1, night)
                )
            }
        }
    }
}

@Composable
private fun PacketCounter(
    label: String,
    value: Long?,
    alertLevel: Int,
    night: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Text(
            text = label,
            style = PlateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value?.let { formatCount(it) } ?: "--",
                style = MetricValue,
                color = if (alertLevel > 0) signalColor(alertLevel, night) else MaterialTheme.colorScheme.onSurface
            )
            if (value != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.packet_unit_pkts),
                    style = UnitLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}
