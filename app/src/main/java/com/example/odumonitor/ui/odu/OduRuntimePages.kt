package com.example.odumonitor.ui.odu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.SignalLed
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer
import com.example.odumonitor.util.FrequencyConverter

@Composable
internal fun OduSessionPage(
    signalState: OduSignalState,
    isExecuting: Boolean,
    onSetWwanEnabled: (Boolean) -> Unit,
    onReconnectDataSession: () -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val rawStatus = signalState.wwanConnectStatus?.lowercase().orEmpty()
    val isDown = rawStatus.contains("disconnect")
    val isUp = rawStatus.contains("connect") && !isDown
    val statusLabel = when {
        isDown -> stringResource(R.string.radio_wwan_down)
        isUp -> stringResource(R.string.radio_wwan_up)
        else -> stringResource(R.string.radio_wwan_unknown)
    }
    val statusLevel = when {
        isDown -> 2
        isUp -> 0
        else -> null
    }
    val reconnectPrompt = stringResource(R.string.radio_confirm_wwan_reconnect)
    val disconnectPrompt = stringResource(R.string.radio_confirm_wwan_disconnect)
    val connectPrompt = stringResource(R.string.radio_confirm_wwan_connect)

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.odu_session_state_label),
                    style = PlateLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (statusLevel != null) SignalLed(level = statusLevel, size = 7.dp)
                    Text(
                        text = statusLabel,
                        style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                        color = if (statusLevel != null) signalColor(statusLevel, night) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            InstrumentDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.odu_session_wan_ip_label),
                    style = PlateLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = signalState.wanIp?.takeIf { it.isNotBlank() && it != "-" } ?: "-",
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.odu_session_uptime_label),
                    style = PlateLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (signalState.connectionDurationSeconds > 0L) {
                        FrequencyConverter.formatUptime(signalState.connectionDurationSeconds)
                    } else "-",
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    Text(
        text = stringResource(R.string.odu_session_help_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InstrumentButton(
            text = stringResource(R.string.radio_wwan_reconnect),
            onClick = { onConfirm(reconnectPrompt to onReconnectDataSession) },
            enabled = !isExecuting,
            modifier = Modifier.fillMaxWidth()
        )
        InstrumentButton(
            text = stringResource(if (isDown) R.string.radio_wwan_connect_btn else R.string.radio_wwan_disconnect_btn),
            onClick = {
                if (isDown) onConfirm(connectPrompt to { onSetWwanEnabled(true) })
                else onConfirm(disconnectPrompt to { onSetWwanEnabled(false) })
            },
            enabled = !isExecuting,
            filled = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun OduPowerPage(
    isExecuting: Boolean,
    onRebootDevice: () -> Unit,
    onPowerOffDevice: () -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    OduWarningPlate(
        title = stringResource(R.string.odu_power_warning_title),
        body = stringResource(R.string.odu_power_warning_body)
    )

    val rebootPrompt = stringResource(R.string.settings_odu_confirm_reboot)
    val powerOffPrompt = stringResource(R.string.settings_odu_confirm_poweroff)

    Text(
        text = stringResource(R.string.odu_power_help_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InstrumentButton(
            text = stringResource(R.string.settings_odu_reboot),
            onClick = { onConfirm(rebootPrompt to onRebootDevice) },
            enabled = !isExecuting,
            filled = false,
            modifier = Modifier.fillMaxWidth()
        )
        val dangerFg = signalColor(2, night)
        val dangerBg = signalContainer(2, night)
        InstrumentPlate(
            modifier = Modifier.fillMaxWidth(),
            color = dangerBg,
            borderColor = dangerFg.copy(alpha = 0.45f),
            corner = 8.dp
        ) {
            TextButton(
                onClick = { onConfirm(powerOffPrompt to onPowerOffDevice) },
                enabled = !isExecuting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_odu_poweroff),
                    style = MaterialTheme.typography.labelLarge,
                    color = dangerFg
                )
            }
        }
    }
}

@Composable
internal fun OduAntennaPage(
    signalState: OduSignalState,
    isExecuting: Boolean,
    onSetAntennaMode: (String) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    OduWarningPlate(
        title = stringResource(R.string.odu_antenna_warning_title),
        body = stringResource(R.string.odu_antenna_warning_body)
    )

    val active = signalState.antennaMode ?: "auto"
    var previewMode by remember(active) { mutableStateOf(active) }
    val modes = listOf(
        Triple(stringResource(R.string.radio_ant_auto), "auto", stringResource(R.string.radio_confirm_ant_auto)),
        Triple(stringResource(R.string.radio_ant_front), "front_directional", stringResource(R.string.radio_confirm_ant_front)),
        Triple(stringResource(R.string.radio_ant_rear), "rear_directional", stringResource(R.string.radio_confirm_ant_rear)),
        Triple(stringResource(R.string.radio_ant_omni), "omni", stringResource(R.string.radio_confirm_ant_omni))
    )
    val selectedTriple = modes.firstOrNull { it.second.equals(previewMode, ignoreCase = true) } ?: modes.first()
    val isSameAsActive = active.equals(selectedTriple.second, ignoreCase = true)

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AntennaModePreview(
                mode = selectedTriple.second,
                activeMode = active
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.chunked(2).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowModes.forEach { (label, code, _) ->
                            InstrumentChip(
                                selected = previewMode.equals(code, ignoreCase = true),
                                onClick = { previewMode = code },
                                enabled = !isExecuting,
                                label = label,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            InstrumentButton(
                text = stringResource(R.string.odu_antenna_apply_btn, selectedTriple.first),
                onClick = { onConfirm(selectedTriple.third to { onSetAntennaMode(selectedTriple.second) }) },
                enabled = !isExecuting && !isSameAsActive,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
