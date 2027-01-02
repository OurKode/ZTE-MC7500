@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.odumonitor.ui.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.util.FrequencyConverter

@Composable
internal fun NetworkModeCard(
    signalState: OduSignalState,
    isExecuting: Boolean,
    onSetNetworkSelect: (String) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit
) {
    val modes = listOf(
        Triple(
            stringResource(R.string.radio_mode_auto),
            "WL_AND_5G",
            stringResource(R.string.radio_confirm_bearer_auto)
        ),
        Triple(
            stringResource(R.string.radio_mode_nsa),
            "LTE_AND_5G",
            stringResource(R.string.radio_confirm_bearer_nsa)
        ),
        Triple(
            stringResource(R.string.radio_mode_sa),
            "Only_5G",
            stringResource(R.string.radio_confirm_bearer_sa)
        ),
        Triple(
            stringResource(R.string.radio_mode_lte),
            "Only_LTE",
            stringResource(R.string.radio_confirm_bearer_lte)
        )
    )

    RadioCard(
        title = stringResource(R.string.radio_section_network_mode)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.chunked(2).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowModes.forEach { (label, modeCode, promptText) ->
                        val isCurrentMode = signalState.netSelect == modeCode
                        InstrumentButton(
                            text = label,
                            onClick = {
                                onConfirm(promptText to { onSetNetworkSelect(modeCode) })
                            },
                            enabled = !isExecuting && !isCurrentMode,
                            filled = false,
                            selected = isCurrentMode,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BandLockCard4g(
    signalState: OduSignalState,
    supported4gBands: List<Int>,
    effective4gBands: List<Int>,
    text: String,
    parsed: BandListParse,
    selectedBands: Set<Int>,
    isExecuting: Boolean,
    onTextChange: (String) -> Unit,
    onToggleBand: (Int) -> Unit,
    onRemoveBand: (Int) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit,
    onSet4gBandLock: (String, String) -> Unit
) {
    val singleBands = supported4gBands.ifEmpty { listOf(1, 3, 5, 8, 28, 40) }

    val errorText = when (parsed.error) {
        BandListError.EMPTY -> null
        BandListError.INVALID_TOKEN -> stringResource(R.string.radio_band_set_invalid_error)
        BandListError.DUPLICATE -> stringResource(R.string.radio_band_set_duplicate_error)
        BandListError.OUT_OF_RANGE -> stringResource(R.string.radio_band_set_range_4g)
        null -> null
    }
    val warningText = if (parsed.isValid && parsed.unknownBands.isNotEmpty()) {
        stringResource(
            R.string.radio_band_set_unknown_warning,
            parsed.unknownBands.joinToString(", ")
        )
    } else {
        null
    }
    val hint = stringResource(R.string.radio_band_set_hint)
    val supporting = errorText ?: warningText ?: hint

    val customLabel = stringResource(
        R.string.radio_custom_label,
        parsed.bands.joinToString(", ") { "B$it" }
    )
    val applyBands = parsed.bands.joinToString(",")
    val confirmCustom = stringResource(R.string.radio_confirm_lock_4g_custom, customLabel)
    val unlockAllPrompt = stringResource(R.string.radio_confirm_unlock_all_4g)
    val autoLabel = stringResource(R.string.radio_auto_all)

    val lockCompact = FrequencyConverter.format4gBandLockCompact(signalState.lteBandLock, effective4gBands)
    val active4gBands = remember(signalState.lteBandLock) {
        FrequencyConverter.parse4gActiveBands(signalState.lteBandLock)?.toSet().orEmpty()
    }
    val isSameAsActive = parsed.isValid && active4gBands.isNotEmpty() && parsed.bands.toSet() == active4gBands

    RadioCard(
        title = stringResource(R.string.radio_section_4g_band),
        subtitle = stringResource(R.string.radio_4g_hint),
        trailing = lockCompact?.let { status ->
            { StateTag(text = status, level = if (status == "AUTO") null else 0) }
        }
    ) {
        Text(
            text = stringResource(R.string.radio_lock_status, fourGLockLabel(signalState, effective4gBands)),
            style = MonoLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MicroLabel(stringResource(R.string.radio_single_4g_band))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            singleBands.chunked(3).forEach { rowBands ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowBands.forEach { band ->
                        val isBandSelected = band in selectedBands
                        InstrumentButton(
                            text = "B$band",
                            onClick = { onToggleBand(band) },
                            enabled = !isExecuting,
                            filled = false,
                            selected = isBandSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (singleBands.size > 3) {
                        repeat(3 - rowBands.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        InstrumentTextField(
            value = text,
            onValueChange = onTextChange,
            label = stringResource(R.string.radio_band_set_field),
            placeholder = effective4gBands.take(3).joinToString(", "),
            keyboardType = KeyboardType.Phone,
            enabled = !isExecuting,
            isError = errorText != null,
            supportingText = supporting,
            supportingIsWarning = warningText != null
        )

        val extra4gBands = remember(selectedBands, singleBands) {
            (selectedBands - singleBands.toSet()).sorted()
        }
        if (parsed.isValid && extra4gBands.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                extra4gBands.forEach { band ->
                    BandRemovableChip(
                        label = "B$band",
                        enabled = !isExecuting,
                        onRemove = { onRemoveBand(band) }
                    )
                }
            }
        }

        InstrumentButton(
            text = if (parsed.bands.isEmpty()) {
                stringResource(R.string.radio_apply)
            } else {
                stringResource(R.string.radio_apply_selection, customLabel)
            },
            onClick = {
                onConfirm(confirmCustom to { onSet4gBandLock(applyBands, customLabel) })
            },
            enabled = parsed.isValid && !isSameAsActive && !isExecuting,
            modifier = Modifier.fillMaxWidth()
        )

        InstrumentButton(
            text = stringResource(R.string.radio_unlock_all_4g),
            onClick = {
                onConfirm(
                    unlockAllPrompt to {
                        onSet4gBandLock(effective4gBands.joinToString(","), autoLabel)
                    }
                )
            },
            enabled = !isExecuting && lockCompact != "AUTO",
            filled = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun BandLockCard5g(
    signalState: OduSignalState,
    supported5gBands: List<Int>,
    effective5gBands: List<Int>,
    text: String,
    parsed: BandListParse,
    selectedBands: Set<Int>,
    isExecuting: Boolean,
    onTextChange: (String) -> Unit,
    onToggleBand: (Int) -> Unit,
    onRemoveBand: (Int) -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit,
    onSet5gBandLock: (String, String) -> Unit
) {
    val singleBands = supported5gBands.ifEmpty { listOf(1, 3, 28, 40, 41, 78) }
    val effective5gBandStrings = remember(effective5gBands) { effective5gBands.map { it.toString() } }

    val errorText = when (parsed.error) {
        BandListError.EMPTY -> null
        BandListError.INVALID_TOKEN -> stringResource(R.string.radio_band_set_invalid_error)
        BandListError.DUPLICATE -> stringResource(R.string.radio_band_set_duplicate_error)
        BandListError.OUT_OF_RANGE -> stringResource(R.string.radio_band_set_range_5g)
        null -> null
    }
    val warningText = if (parsed.isValid && parsed.unknownBands.isNotEmpty()) {
        stringResource(
            R.string.radio_band_set_unknown_warning,
            parsed.unknownBands.joinToString(", ") { "n$it" }
        )
    } else {
        null
    }
    val hint = stringResource(R.string.radio_band_set_hint)
    val supporting = errorText ?: warningText ?: hint

    val customLabel = stringResource(
        R.string.radio_custom_label,
        parsed.bands.joinToString(", ") { "n$it" }
    )
    val payload = parsed.bands.joinToString(",")
    val confirmCustom = stringResource(R.string.radio_confirm_lock_5g_custom, customLabel)
    val unlockAllPrompt = stringResource(R.string.radio_confirm_unlock_all_5g)
    val autoLabel = stringResource(R.string.radio_auto_all)

    val lockCompact = FrequencyConverter.format5gBandLockCompact(signalState.nrBandLock, effective5gBandStrings)
    val active5gBands = remember(signalState.nrBandLock) {
        FrequencyConverter.parse5gActiveBands(signalState.nrBandLock)
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }
    val isSameAsActive = parsed.isValid && active5gBands.isNotEmpty() && parsed.bands.toSet() == active5gBands

    RadioCard(
        title = stringResource(R.string.radio_section_5g_band),
        subtitle = stringResource(R.string.radio_5g_band_hint),
        trailing = lockCompact?.let { status ->
            { StateTag(text = status, level = if (status == "AUTO") null else 0) }
        }
    ) {
        Text(
            text = stringResource(R.string.radio_lock_status, fiveGLockLabel(signalState, effective5gBandStrings)),
            style = MonoLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MicroLabel(stringResource(R.string.radio_single_5g_band))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            singleBands.chunked(3).forEach { rowBands ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowBands.forEach { band ->
                        val isBandSelected = band in selectedBands
                        InstrumentButton(
                            text = "n$band",
                            onClick = { onToggleBand(band) },
                            enabled = !isExecuting,
                            filled = false,
                            selected = isBandSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (singleBands.size > 3) {
                        repeat(3 - rowBands.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        InstrumentTextField(
            value = text,
            onValueChange = onTextChange,
            label = stringResource(R.string.radio_band_set_field),
            placeholder = effective5gBands.take(3).joinToString(", "),
            keyboardType = KeyboardType.Phone,
            enabled = !isExecuting,
            isError = errorText != null,
            supportingText = supporting,
            supportingIsWarning = warningText != null
        )

        val extra5gBands = remember(selectedBands, singleBands) {
            (selectedBands - singleBands.toSet()).sorted()
        }
        if (parsed.isValid && extra5gBands.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                extra5gBands.forEach { band ->
                    BandRemovableChip(
                        label = "n$band",
                        enabled = !isExecuting,
                        onRemove = { onRemoveBand(band) }
                    )
                }
            }
        }

        InstrumentButton(
            text = if (parsed.bands.isEmpty()) {
                stringResource(R.string.radio_apply)
            } else {
                stringResource(R.string.radio_apply_selection, customLabel)
            },
            onClick = {
                onConfirm(confirmCustom to { onSet5gBandLock(payload, customLabel) })
            },
            enabled = parsed.isValid && !isSameAsActive && !isExecuting,
            modifier = Modifier.fillMaxWidth()
        )

        InstrumentButton(
            text = stringResource(R.string.radio_unlock_all_5g),
            onClick = {
                onConfirm(
                    unlockAllPrompt to {
                        onSet5gBandLock(
                            effective5gBands.joinToString(","),
                            autoLabel
                        )
                    }
                )
            },
            enabled = !isExecuting && lockCompact != "AUTO",
            filled = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
