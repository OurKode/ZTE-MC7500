package com.example.odumonitor.ui.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.MonoLabel

@Composable
internal fun CellLockCard(
    signalState: OduSignalState,
    isExecuting: Boolean,
    cell4gPci: String,
    cell4gEarfcn: String,
    cell5gPci: String,
    cell5gArfcn: String,
    cell5gBand: String,
    onCell4gPciChange: (String) -> Unit,
    onCell4gEarfcnChange: (String) -> Unit,
    onCell5gPciChange: (String) -> Unit,
    onCell5gArfcnChange: (String) -> Unit,
    onCell5gBandChange: (String) -> Unit,
    onUseCurrent4g: () -> Unit,
    onUseCurrent5g: () -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit,
    onLock4gCell: (Int, Int) -> Unit,
    onUnlock4gCell: () -> Unit,
    onLock5gCell: (Int, Int, Int) -> Unit,
    onUnlock5gCell: () -> Unit
) {
    RadioCard(
        title = stringResource(R.string.radio_section_cell_lock),
        subtitle = stringResource(R.string.radio_cell_lock_body)
    ) {
        CellLock4g(
            signalState = signalState,
            isExecuting = isExecuting,
            pciText = cell4gPci,
            earfcnText = cell4gEarfcn,
            onPciChange = onCell4gPciChange,
            onEarfcnChange = onCell4gEarfcnChange,
            onUseCurrent = onUseCurrent4g,
            onConfirm = onConfirm,
            onLock = onLock4gCell,
            onUnlock = onUnlock4gCell
        )

        InstrumentDivider()

        CellLock5g(
            signalState = signalState,
            isExecuting = isExecuting,
            pciText = cell5gPci,
            arfcnText = cell5gArfcn,
            bandText = cell5gBand,
            onPciChange = onCell5gPciChange,
            onArfcnChange = onCell5gArfcnChange,
            onBandChange = onCell5gBandChange,
            onUseCurrent = onUseCurrent5g,
            onConfirm = onConfirm,
            onLock = onLock5gCell,
            onUnlock = onUnlock5gCell
        )

        Text(
            text = stringResource(R.string.radio_cell_lock_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CellLock4g(
    signalState: OduSignalState,
    isExecuting: Boolean,
    pciText: String,
    earfcnText: String,
    onPciChange: (String) -> Unit,
    onEarfcnChange: (String) -> Unit,
    onUseCurrent: () -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit,
    onLock: (Int, Int) -> Unit,
    onUnlock: () -> Unit
) {
    val locked = is4gCellLocked(signalState)
    val pci = parsePositiveInt(pciText)
    val earfcn = parsePositiveInt(earfcnText)
    val hasServing = signalState.ltePci > 0 && signalState.lteEarfcn != null
    val pciInvalid = pciText.isNotBlank() && pci == null
    val earfcnInvalid = earfcnText.isNotBlank() && earfcn == null
    val confirmLock = if (pci != null && earfcn != null) {
        stringResource(R.string.radio_confirm_lock_4g_cell, pci, earfcn)
    } else {
        ""
    }
    val confirmUnlock = stringResource(R.string.radio_confirm_unlock_4g_cell)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.radio_cell_4g),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            StateTag(
                text = if (locked) stringResource(R.string.radio_cell_locked) else stringResource(R.string.radio_cell_free),
                level = if (locked) 1 else null
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (hasServing) {
                    stringResource(
                        R.string.radio_serving_4g,
                        signalState.ltePci,
                        signalState.lteEarfcn ?: 0
                    )
                } else {
                    stringResource(R.string.radio_no_serving_cell)
                },
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            InstrumentChip(
                selected = false,
                onClick = onUseCurrent,
                enabled = hasServing && !isExecuting,
                label = stringResource(R.string.radio_use_current_cell),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InstrumentTextField(
                value = pciText,
                onValueChange = onPciChange,
                label = stringResource(R.string.radio_cell_pci),
                keyboardType = KeyboardType.Number,
                enabled = !isExecuting,
                isError = pciInvalid,
                supportingText = when {
                    pciInvalid -> stringResource(R.string.radio_cell_positive_error)
                    pci != null && pci > 1007 -> stringResource(R.string.radio_cell_pci_warning)
                    else -> null
                },
                supportingIsWarning = !pciInvalid && pci != null && pci > 1007,
                modifier = Modifier.weight(1f)
            )
            InstrumentTextField(
                value = earfcnText,
                onValueChange = onEarfcnChange,
                label = stringResource(R.string.radio_cell_earfcn),
                keyboardType = KeyboardType.Number,
                enabled = !isExecuting,
                isError = earfcnInvalid,
                supportingText = when {
                    earfcnInvalid -> stringResource(R.string.radio_cell_positive_error)
                    earfcn != null && earfcn > 65535 -> stringResource(R.string.radio_cell_earfcn_warning)
                    else -> null
                },
                supportingIsWarning = !earfcnInvalid && earfcn != null && earfcn > 65535,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val active4gCell = parseCellLockNumbers(signalState.lockLteCell)
            val isSame4gCell = locked && pci != null && earfcn != null &&
                active4gCell.size >= 2 && active4gCell[0] == pci && active4gCell[1] == earfcn
            InstrumentButton(
                text = stringResource(R.string.radio_lock_cell),
                onClick = {
                    if (pci != null && earfcn != null) {
                        onConfirm(confirmLock to { onLock(pci, earfcn) })
                    }
                },
                enabled = pci != null && earfcn != null && !isSame4gCell && !isExecuting,
                modifier = Modifier.weight(1f)
            )
            InstrumentButton(
                text = stringResource(R.string.radio_unlock),
                onClick = { onConfirm(confirmUnlock to onUnlock) },
                enabled = locked && !isExecuting,
                filled = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CellLock5g(
    signalState: OduSignalState,
    isExecuting: Boolean,
    pciText: String,
    arfcnText: String,
    bandText: String,
    onPciChange: (String) -> Unit,
    onArfcnChange: (String) -> Unit,
    onBandChange: (String) -> Unit,
    onUseCurrent: () -> Unit,
    onConfirm: (Pair<String, () -> Unit>) -> Unit,
    onLock: (Int, Int, Int) -> Unit,
    onUnlock: () -> Unit
) {
    val locked = is5gCellLocked(signalState)
    val pci = parsePositiveInt(pciText)
    val arfcn = parsePositiveInt(arfcnText)
    val band = parsePositiveInt(bandText)
    val servingBand = nrBandNumber(signalState.nrBand)
    val hasServing = signalState.nrPci > 0 && signalState.nrArfcn != null
    val pciInvalid = pciText.isNotBlank() && pci == null
    val arfcnInvalid = arfcnText.isNotBlank() && arfcn == null
    val bandInvalid = bandText.isNotBlank() && band == null
    val confirmLock = if (pci != null && arfcn != null && band != null) {
        stringResource(R.string.radio_confirm_lock_5g_cell, pci, arfcn, band)
    } else {
        ""
    }
    val confirmUnlock = stringResource(R.string.radio_confirm_unlock_5g_cell)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.radio_cell_5g),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            StateTag(
                text = if (locked) stringResource(R.string.radio_cell_locked) else stringResource(R.string.radio_cell_free),
                level = if (locked) 1 else null
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = when {
                    hasServing && servingBand != null -> stringResource(
                        R.string.radio_serving_5g_band,
                        signalState.nrPci,
                        signalState.nrArfcn ?: 0,
                        servingBand
                    )
                    hasServing -> stringResource(
                        R.string.radio_serving_5g,
                        signalState.nrPci,
                        signalState.nrArfcn ?: 0
                    )
                    else -> stringResource(R.string.radio_no_serving_cell)
                },
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            InstrumentChip(
                selected = false,
                onClick = onUseCurrent,
                enabled = hasServing && !isExecuting,
                label = stringResource(R.string.radio_use_current_cell),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InstrumentTextField(
                value = pciText,
                onValueChange = onPciChange,
                label = stringResource(R.string.radio_cell_pci),
                keyboardType = KeyboardType.Number,
                enabled = !isExecuting,
                isError = pciInvalid,
                supportingText = when {
                    pciInvalid -> stringResource(R.string.radio_cell_positive_error)
                    pci != null && pci > 1007 -> stringResource(R.string.radio_cell_pci_warning)
                    else -> null
                },
                supportingIsWarning = !pciInvalid && pci != null && pci > 1007,
                modifier = Modifier.weight(1f)
            )
            InstrumentTextField(
                value = arfcnText,
                onValueChange = onArfcnChange,
                label = stringResource(R.string.radio_cell_arfcn),
                keyboardType = KeyboardType.Number,
                enabled = !isExecuting,
                isError = arfcnInvalid,
                supportingText = when {
                    arfcnInvalid -> stringResource(R.string.radio_cell_positive_error)
                    arfcn != null && arfcn > 3_279_165 -> stringResource(R.string.radio_cell_arfcn_warning)
                    else -> null
                },
                supportingIsWarning = !arfcnInvalid && arfcn != null && arfcn > 3_279_165,
                modifier = Modifier.weight(1.15f)
            )
            InstrumentTextField(
                value = bandText,
                onValueChange = onBandChange,
                label = stringResource(R.string.radio_cell_band),
                keyboardType = KeyboardType.Number,
                enabled = !isExecuting,
                isError = bandInvalid,
                supportingText = when {
                    bandInvalid -> stringResource(R.string.radio_cell_positive_error)
                    band != null && band > 261 -> stringResource(R.string.radio_cell_band_warning)
                    else -> null
                },
                supportingIsWarning = !bandInvalid && band != null && band > 261,
                modifier = Modifier.weight(0.85f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val active5gCell = parseCellLockNumbers(signalState.lockNrCell)
            val isSame5gCell = locked && pci != null && arfcn != null && band != null &&
                active5gCell.size >= 3 && active5gCell[0] == pci && active5gCell[1] == arfcn && active5gCell[2] == band
            InstrumentButton(
                text = stringResource(R.string.radio_lock_cell),
                onClick = {
                    if (pci != null && arfcn != null && band != null) {
                        onConfirm(confirmLock to { onLock(pci, arfcn, band) })
                    }
                },
                enabled = pci != null && arfcn != null && band != null && !isSame5gCell && !isExecuting,
                modifier = Modifier.weight(1f)
            )
            InstrumentButton(
                text = stringResource(R.string.radio_unlock),
                onClick = { onConfirm(confirmUnlock to onUnlock) },
                enabled = locked && !isExecuting,
                filled = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

internal fun is4gCellLocked(signalState: OduSignalState): Boolean = isCellLockActive(signalState.lockLteCell)

internal fun is5gCellLocked(signalState: OduSignalState): Boolean = isCellLockActive(signalState.lockNrCell)

internal fun parseCellLockNumbers(raw: String?): List<Int> =
    raw?.split(",", ";", " ")?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

private fun isCellLockActive(raw: String?): Boolean {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    if (trimmed.equals("auto", ignoreCase = true) || trimmed.equals("none", ignoreCase = true)) {
        return false
    }
    val tokens = trimmed.split(",", ";", " ")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return tokens.any { token ->
        token != "0" && token.toIntOrNull() != 0
    }
}

internal fun nrBandNumber(raw: String): Int? {
    val digits = raw.trim().removePrefix("n").removePrefix("N")
    return digits.toIntOrNull()
}
