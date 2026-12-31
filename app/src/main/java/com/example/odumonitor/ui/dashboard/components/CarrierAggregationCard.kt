package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.*

@Composable
fun CarrierAggregationCard(
    signal: OduSignalState,
    modifier: Modifier = Modifier,
    isCollapsed: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current
    val isConnected = signal.isConnected
    val isActive = isConnected && signal.isCaActive
    val rawNeighbors = if (isConnected) signal.neighborCells.trim() else ""
    val parsedNeighbors = parseNeighborCells(rawNeighbors)
    val rawNrNeighbors = if (isConnected) signal.nrNeighborCells.trim() else ""
    val parsedNrNeighbors = parseNeighborCells(rawNrNeighbors)
    val lteNeighborCount = if (parsedNeighbors.isNotEmpty()) {
        parsedNeighbors.size
    } else if (isConnected && rawNeighbors.isNotEmpty() && rawNeighbors != "-") {
        rawNeighbors.split(";").count { it.isNotBlank() }
    } else {
        0
    }
    val nrNeighborCount = if (parsedNrNeighbors.isNotEmpty()) {
        parsedNrNeighbors.size
    } else if (isConnected && rawNrNeighbors.isNotEmpty() && rawNrNeighbors != "-") {
        rawNrNeighbors.split(";").count { it.isNotBlank() }
    } else {
        0
    }
    val neighborCount = lteNeighborCount + nrNeighborCount

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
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
                    text = stringResource(R.string.ca_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(6.dp))
                InstrumentTag(
                    text = when {
                        !isConnected -> stringResource(R.string.traffic_state_offline)
                        isActive -> stringResource(R.string.ca_active)
                        else -> stringResource(R.string.ca_inactive)
                    },
                    selected = isActive
                )

                Spacer(Modifier.width(2.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
                InstrumentDragHandle(dragHandleModifier)
            }

            if (isCollapsed) {
                Spacer(Modifier.height(4.dp))
                val summary = when {
                    isActive && signal.caDetails != "-" -> signal.caDetails
                    neighborCount > 0 -> stringResource(R.string.card_summary_ca_inactive, neighborCount)
                    else -> stringResource(R.string.card_summary_ca_inactive_none)
                }
                InstrumentSummaryLine(text = summary)
            } else {
                Spacer(Modifier.height(10.dp))
                InstrumentDivider()
                Spacer(Modifier.height(10.dp))

                Text(
                    text = if (isActive && signal.caDetails != "-") {
                        signal.caDetails
                    } else {
                        stringResource(R.string.ca_inactive_detail)
                    },
                    style = MonoLabel,
                    color = if (isActive) {
                        if (night) SignalExcellent else PaleGreenInk
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                if (isConnected && signal.nrCaDetails.isNotBlank() && signal.nrCaDetails != "-") {
                    Spacer(Modifier.height(6.dp))
                    PlateLabelText(stringResource(R.string.ca_5g_label))
                    Text(
                        text = signal.nrCaDetails.trimEnd(';'),
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isConnected && rawNrNeighbors.isNotEmpty() && rawNrNeighbors != "-") {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PlateLabelText(stringResource(R.string.ca_nr_neighbor_cells).uppercase())
                        if (parsedNrNeighbors.isNotEmpty()) {
                            parsedNrNeighbors.forEach { (pci, arfcn) ->
                                Text(
                                    text = "PCI $pci \u00B7 ARFCN $arfcn",
                                    style = MonoLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = rawNrNeighbors.trimEnd(';'),
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (isConnected && rawNeighbors.isNotEmpty() && rawNeighbors != "-") {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PlateLabelText(stringResource(R.string.ca_neighbor_cells).uppercase())
                        if (parsedNeighbors.isNotEmpty()) {
                            parsedNeighbors.forEach { (pci, earfcn) ->
                                Text(
                                    text = "PCI $pci \u00B7 EARFCN $earfcn",
                                    style = MonoLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = rawNeighbors.trimEnd(';'),
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseNeighborCells(raw: String): List<Pair<String, String>> {
    if (raw.isBlank() || raw == "-") return emptyList()
    return raw.split(";")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { entry ->
            val parts = entry.split(",").map { it.trim() }
            if (parts.size >= 2 && parts[0].toIntOrNull() != null && parts[1].toIntOrNull() != null) {
                parts[0] to parts[1]
            } else {
                null
            }
        }
}
