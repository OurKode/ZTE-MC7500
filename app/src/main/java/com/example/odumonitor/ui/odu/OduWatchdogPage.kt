package com.example.odumonitor.ui.odu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.getRsrpColor
import com.example.odumonitor.ui.theme.getRsrqColor
import com.example.odumonitor.ui.theme.getSinrColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OduWatchdogPage(
    signalState: OduSignalState,
    isExecuting: Boolean,
    onSetWatchdog: (Boolean, String, Int, Int) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    var watchdogEnabled by remember(signalState.watchdogEnabled) {
        mutableStateOf(signalState.watchdogEnabled)
    }
    var watchdogUrl by remember(signalState.watchdogUrl) {
        mutableStateOf(signalState.watchdogUrl ?: "8.8.8.8")
    }
    var watchdogPingTimes by remember(signalState.watchdogPingTimes) {
        mutableStateOf((signalState.watchdogPingTimes ?: 3).toString())
    }
    var watchdogTimeGap by remember(signalState.watchdogTimeGapSec) {
        mutableStateOf((signalState.watchdogTimeGapSec ?: 60).toString())
    }
    val pingTimesValue = watchdogPingTimes.toIntOrNull()?.coerceIn(1, 20) ?: 3
    val timeGapValue = watchdogTimeGap.toIntOrNull()?.coerceIn(10, 3600) ?: 60
    val hostPreview = watchdogUrl.trim().ifEmpty { "8.8.8.8" }
    val trimmedHost = watchdogUrl.trim()
    val isPresetHost = WATCHDOG_HOST_PRESETS.any { it.equals(trimmedHost, ignoreCase = true) }
    val hostError = if (watchdogEnabled) validateWatchdogHost(watchdogUrl) else null
    val scope = rememberCoroutineScope()
    var isProbingHost by remember { mutableStateOf(false) }
    var probeResult by remember(trimmedHost) { mutableStateOf<WatchdogHostProbeResult?>(null) }

    val savedWdEnabled = signalState.watchdogEnabled
    val savedWdUrl = signalState.watchdogUrl?.trim().orEmpty().ifEmpty { "8.8.8.8" }
    val savedWdPingTimes = (signalState.watchdogPingTimes ?: 3).coerceIn(1, 20)
    val savedWdTimeGap = (signalState.watchdogTimeGapSec ?: 60).coerceIn(10, 3600)
    val isWatchdogDirty = when {
        watchdogEnabled != savedWdEnabled -> true
        !watchdogEnabled -> false
        trimmedHost != savedWdUrl -> true
        pingTimesValue != savedWdPingTimes || timeGapValue != savedWdTimeGap -> true
        else -> false
    }
    val watchdogPrompt = stringResource(R.string.settings_odu_confirm_watchdog)
    val hostProbeFailed = watchdogEnabled && (
        probeResult is WatchdogHostProbeResult.Unresolvable ||
            probeResult is WatchdogHostProbeResult.ResolvedNoPingReply
        )
    val customHostNeedsVerification = watchdogEnabled &&
        !isPresetHost &&
        trimmedHost != savedWdUrl &&
        probeResult !is WatchdogHostProbeResult.Reachable

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.odu_schedule_enable),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_odu_watchdog_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                InstrumentToggle(
                    checked = watchdogEnabled,
                    enabled = !isExecuting,
                    onCheckedChange = { watchdogEnabled = it }
                )
            }
            if (watchdogEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.odu_watchdog_presets_label),
                        style = PlateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WATCHDOG_HOST_PRESETS.forEach { preset ->
                            InstrumentChip(
                                selected = watchdogUrl.trim().equals(preset, ignoreCase = true),
                                onClick = { watchdogUrl = preset },
                                enabled = !isExecuting && !isProbingHost,
                                label = preset
                            )
                        }
                    }
                }
                val hostErrorText = when (hostError) {
                    WatchdogHostError.EMPTY -> stringResource(R.string.odu_watchdog_err_empty)
                    WatchdogHostError.HAS_SCHEME_OR_PATH -> stringResource(R.string.odu_watchdog_err_scheme)
                    WatchdogHostError.INVALID_CHARS -> stringResource(R.string.odu_watchdog_err_chars)
                    WatchdogHostError.INVALID_IPV4 -> stringResource(R.string.odu_watchdog_err_ipv4)
                    WatchdogHostError.INVALID_HOSTNAME -> stringResource(R.string.odu_watchdog_err_hostname)
                    null -> null
                }
                val probeSupportingText = when (val res = probeResult) {
                    is WatchdogHostProbeResult.Reachable -> stringResource(R.string.odu_watchdog_probe_ok)
                    is WatchdogHostProbeResult.ResolvedNoPingReply -> stringResource(R.string.odu_watchdog_probe_no_reply, res.ip)
                    is WatchdogHostProbeResult.Unresolvable -> stringResource(R.string.odu_watchdog_probe_missing)
                    is WatchdogHostProbeResult.Invalid -> hostErrorText
                    null -> hostErrorText ?: if (customHostNeedsVerification) {
                        stringResource(R.string.odu_watchdog_probe_required)
                    } else null
                }
                val isFieldError = hostError != null || hostProbeFailed
                val isFieldWarning = !isFieldError && customHostNeedsVerification
                InstrumentTextField(
                    value = watchdogUrl,
                    onValueChange = { watchdogUrl = it },
                    label = stringResource(R.string.settings_odu_watchdog_url),
                    placeholder = "8.8.8.8",
                    enabled = !isExecuting,
                    isError = isFieldError,
                    supportingText = probeSupportingText,
                    supportingIsWarning = isFieldWarning
                )
                InstrumentButton(
                    text = stringResource(
                        if (isProbingHost) R.string.odu_watchdog_probe_checking
                        else R.string.odu_watchdog_probe_btn
                    ),
                    onClick = {
                        val target = watchdogUrl.trim()
                        scope.launch {
                            isProbingHost = true
                            probeResult = probeWatchdogHost(target)
                            isProbingHost = false
                        }
                    },
                    enabled = !isExecuting && !isProbingHost && hostError == null,
                    filled = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstrumentTextField(
                        value = watchdogPingTimes,
                        onValueChange = { watchdogPingTimes = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.odu_watchdog_ping_times),
                        keyboardType = KeyboardType.Number,
                        enabled = !isExecuting,
                        modifier = Modifier.weight(1f)
                    )
                    InstrumentTextField(
                        value = watchdogTimeGap,
                        onValueChange = { watchdogTimeGap = it.filter(Char::isDigit).take(4) },
                        label = stringResource(R.string.odu_watchdog_time_gap),
                        keyboardType = KeyboardType.Number,
                        enabled = !isExecuting,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = if (watchdogEnabled) {
                    stringResource(
                        R.string.odu_watchdog_rule_summary,
                        hostPreview,
                        pingTimesValue,
                        timeGapValue
                    )
                } else {
                    stringResource(R.string.odu_watchdog_rule_off)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            InstrumentButton(
                text = stringResource(R.string.settings_odu_apply_watchdog),
                onClick = {
                    onConfirm(
                        watchdogPrompt to {
                            onSetWatchdog(
                                watchdogEnabled,
                                watchdogUrl.trim(),
                                pingTimesValue,
                                timeGapValue
                            )
                        }
                    )
                },
                enabled = !isExecuting && !isProbingHost && isWatchdogDirty &&
                    hostError == null && !hostProbeFailed && !customHostNeedsVerification,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.odu_watchdog_signal_title),
                style = PlateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WatchdogSignalRow(
                label = "5G NR",
                band = signalState.nrBand,
                rsrp = signalState.nrRsrp,
                sinr = signalState.nrSinr,
                rsrq = signalState.nrRsrq,
                isDark = isDark
            )
            InstrumentDivider()
            WatchdogSignalRow(
                label = "4G LTE",
                band = signalState.lteBand,
                rsrp = signalState.lteRsrp,
                sinr = signalState.lteSinr,
                rsrq = signalState.lteRsrq,
                isDark = isDark
            )
        }
    }
}

@Composable
private fun WatchdogSignalRow(
    label: String,
    band: String,
    rsrp: Int,
    sinr: Float,
    rsrq: Int,
    isDark: Boolean
) {
    val hasSignal = rsrp != 0
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (band.isNotBlank() && band != "-") "$label · $band" else label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasSignal) "$rsrp dBm" else "-- dBm",
                style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                color = if (hasSignal) getRsrpColor(rsrp, isDark) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (hasSignal) "SINR $sinr dB" else "SINR --",
                style = MonoLabel,
                color = if (hasSignal) getSinrColor(sinr, isDark) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (hasSignal) "RSRQ $rsrq dB" else "RSRQ --",
                style = MonoLabel,
                color = if (hasSignal) getRsrqColor(rsrq, isDark) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
