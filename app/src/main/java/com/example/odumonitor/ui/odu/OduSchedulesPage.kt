package com.example.odumonitor.ui.odu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.PlateLabel

@Composable
internal fun OduSchedulesPage(
    signalState: OduSignalState,
    isExecuting: Boolean,
    onSetRebootSchedule: (Boolean, String, String?, Int, Int) -> Unit,
    onSetPowerOnOffSchedule: (Boolean, Int, Int, Int, Int) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    var rebootSchedEnabled by remember(signalState.rebootScheduleEnabled) {
        mutableStateOf(signalState.rebootScheduleEnabled)
    }
    var rebootMode by remember(signalState.rebootScheduleMode) {
        mutableStateOf(if (signalState.rebootScheduleMode == "1") "1" else "2")
    }
    var rebootDow by remember(signalState.rebootScheduleDow) {
        mutableStateOf(signalState.rebootScheduleDow?.takeIf { it.isNotBlank() } ?: "1")
    }
    var rebootHour by remember(signalState.rebootScheduleHour) {
        mutableStateOf(signalState.rebootScheduleHour ?: "4")
    }
    var rebootMin by remember(signalState.rebootScheduleMin) {
        mutableStateOf(signalState.rebootScheduleMin ?: "0")
    }

    val days = listOf(
        "1" to stringResource(R.string.odu_day_mon),
        "2" to stringResource(R.string.odu_day_tue),
        "3" to stringResource(R.string.odu_day_wed),
        "4" to stringResource(R.string.odu_day_thu),
        "5" to stringResource(R.string.odu_day_fri),
        "6" to stringResource(R.string.odu_day_sat),
        "0" to stringResource(R.string.odu_day_sun)
    )
    val selectedDayLabel = days.firstOrNull { it.first == rebootDow }?.second ?: days.first().second
    val rebootSchedPrompt = stringResource(R.string.settings_odu_confirm_reboot_schedule)
    val inputHourInt = rebootHour.toIntOrNull()?.coerceIn(0, 23) ?: 4
    val inputMinInt = rebootMin.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val rebootH = inputHourInt.toString().padStart(2, '0')
    val rebootM = inputMinInt.toString().padStart(2, '0')

    val savedEnabled = signalState.rebootScheduleEnabled
    val savedMode = if (signalState.rebootScheduleMode == "1") "1" else "2"
    val savedDow = signalState.rebootScheduleDow?.takeIf { it.isNotBlank() } ?: "1"
    val savedHourInt = signalState.rebootScheduleHour?.toIntOrNull()?.coerceIn(0, 23) ?: 4
    val savedMinInt = signalState.rebootScheduleMin?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val isScheduleDirty = when {
        rebootSchedEnabled != savedEnabled -> true
        !rebootSchedEnabled -> false
        rebootMode != savedMode -> true
        rebootMode == "1" && rebootDow != savedDow -> true
        inputHourInt != savedHourInt || inputMinInt != savedMinInt -> true
        else -> false
    }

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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_odu_reboot_schedule),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (rebootMode == "1") {
                            stringResource(R.string.odu_schedule_mode_weekly).uppercase()
                        } else {
                            stringResource(R.string.odu_schedule_daily_badge)
                        },
                        style = PlateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InstrumentToggle(
                    checked = rebootSchedEnabled,
                    enabled = !isExecuting,
                    onCheckedChange = { rebootSchedEnabled = it }
                )
            }
            if (rebootSchedEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstrumentChip(
                        selected = rebootMode == "2",
                        onClick = { rebootMode = "2" },
                        enabled = !isExecuting,
                        label = stringResource(R.string.odu_schedule_mode_daily),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                    InstrumentChip(
                        selected = rebootMode == "1",
                        onClick = { rebootMode = "1" },
                        enabled = !isExecuting,
                        label = stringResource(R.string.odu_schedule_mode_weekly),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }
                if (rebootMode == "1") {
                    Text(
                        text = stringResource(R.string.odu_schedule_day_label),
                        style = PlateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        days.chunked(4).forEach { rowDays ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowDays.forEach { (code, label) ->
                                    InstrumentChip(
                                        selected = rebootDow == code,
                                        onClick = { rebootDow = code },
                                        enabled = !isExecuting,
                                        label = label,
                                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                    )
                                }
                                repeat(4 - rowDays.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstrumentTextField(
                        value = rebootHour,
                        onValueChange = { rebootHour = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.settings_odu_hour),
                        keyboardType = KeyboardType.Number,
                        enabled = !isExecuting,
                        modifier = Modifier.weight(1f)
                    )
                    InstrumentTextField(
                        value = rebootMin,
                        onValueChange = { rebootMin = it.filter(Char::isDigit).take(2) },
                        label = stringResource(R.string.settings_odu_min),
                        keyboardType = KeyboardType.Number,
                        enabled = !isExecuting,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (rebootMode == "1") {
                        stringResource(R.string.odu_schedule_reboot_weekly_desc, selectedDayLabel, rebootH, rebootM)
                    } else {
                        stringResource(R.string.odu_schedule_reboot_desc, rebootH, rebootM)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            InstrumentButton(
                text = stringResource(R.string.settings_odu_apply_schedule),
                onClick = {
                    val h = rebootHour.toIntOrNull()?.coerceIn(0, 23) ?: 4
                    val m = rebootMin.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val dowToSend = if (rebootMode == "1") rebootDow else null
                    onConfirm(
                        rebootSchedPrompt to {
                            onSetRebootSchedule(rebootSchedEnabled, rebootMode, dowToSend, h, m)
                        }
                    )
                },
                enabled = !isExecuting && isScheduleDirty,
                filled = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Text(
        text = stringResource(R.string.odu_schedule_interval_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    OduWarningPlate(
        title = stringResource(R.string.odu_schedule_reboot_reset_title),
        body = stringResource(
            R.string.odu_schedule_reboot_reset_body,
            if (savedMode == "1") {
                "${days.firstOrNull { it.first == savedDow }?.second ?: days.first().second} ${savedHourInt.toString().padStart(2, '0')}:${savedMinInt.toString().padStart(2, '0')}"
            } else {
                "${savedHourInt.toString().padStart(2, '0')}:${savedMinInt.toString().padStart(2, '0')}"
            }
        )
    )
}
