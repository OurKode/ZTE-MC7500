package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    val isConnected = signal.isConnected
    val isActive = isConnected && signal.isCaActive

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp).animateContentSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                InstrumentDragHandle(dragHandleModifier)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ca_title),
                        style = EditorialTitle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.ca_neighbor_cells),
                        style = UnitLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                InstrumentTag(
                    text = when {
                        !isConnected -> stringResource(R.string.traffic_state_offline)
                        isActive -> stringResource(R.string.ca_active)
                        else -> stringResource(R.string.ca_inactive)
                    },
                    selected = isActive
                )

                Spacer(Modifier.width(8.dp))
                InstrumentCollapseToggle(collapsed = isCollapsed, onToggle = onToggleCollapsed)
            }

            if (!isCollapsed) {
                Spacer(Modifier.height(16.dp))
                InstrumentDivider()
                Spacer(Modifier.height(14.dp))

                Text(
                    text = if (isActive && signal.caDetails != "-") {
                        signal.caDetails
                    } else {
                        stringResource(R.string.ca_inactive_detail)
                    },
                    style = MonoLabel,
                    color = if (isActive) signalColor(0, night) else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (isConnected) signal.neighborCells else "-",
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
