@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.odumonitor.ui.radio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.EditorialDisplay
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentGroupHeader
import com.example.odumonitor.ui.theme.InstrumentMenuRow
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentSubPageHeader
import com.example.odumonitor.ui.theme.InstrumentTag
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleGreenInk
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedInk
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowInk
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.SignalLed
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer
import com.example.odumonitor.util.FrequencyConverter

private enum class RadioSection {
    HUB,
    MODE,
    BAND_4G,
    BAND_5G,
    CELL_LOCK
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioControlScreen(
    signalState: OduSignalState,
    supportedBands: com.example.odumonitor.data.remote.RouterBandCapabilities =
        com.example.odumonitor.data.remote.RouterBandCapabilities(),
    horizontalPad: Dp,
    isExecutingRadioCommand: Boolean,
    radioCommandMessage: String?,
    radioCommandSucceeded: Boolean? = null,
    onSetNetworkSelect: (String) -> Unit,
    onSet4gBandLock: (String, String) -> Unit,
    onSet5gBandLock: (String, String) -> Unit,
    onLock4gCell: (Int, Int) -> Unit,
    onUnlock4gCell: () -> Unit,
    onLock5gCell: (Int, Int, Int) -> Unit,
    onUnlock5gCell: () -> Unit,
    onResetAllLocks: () -> Unit = {},
    onClearRadioMessage: () -> Unit,
    radioSuccessDialogMessage: String? = null,
    onClearRadioSuccessDialog: () -> Unit = {},
    onGoToRouterLogin: () -> Unit
) {
    var pendingConfirmation by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val effective4gBands = remember(supportedBands) {
        supportedBands.lte4gBands.ifEmpty { FrequencyConverter.SUPPORTED_4G_BANDS }
    }
    val effective5gBands = remember(supportedBands) {
        supportedBands.effective5gBands.ifEmpty {
            FrequencyConverter.FULL_5G_BANDS.mapNotNull { it.toIntOrNull() }
        }
    }
    val effective5gBandStrings = remember(effective5gBands) {
        effective5gBands.map { it.toString() }
    }
    val known4gBands = remember(supportedBands) {
        if (supportedBands.lte4gBands.isNotEmpty()) supportedBands.lte4gBands.toSet() else KNOWN_4G_BANDS
    }
    val known5gBands = remember(supportedBands) {
        if (supportedBands.effective5gBands.isNotEmpty()) supportedBands.effective5gBands.toSet() else KNOWN_5G_BANDS
    }

    val live4gBands = remember(signalState.lteBandLock, signalState.lteBand, effective4gBands) {
        active4gBandsFromState(signalState.lteBandLock, signalState.lteBand, effective4gBands)
    }
    var hasEdited4g by rememberSaveable { mutableStateOf(false) }
    var text4g by rememberSaveable { mutableStateOf(live4gBands.joinToString(", ")) }
    val parsed4g = remember(text4g, known4gBands) { parseBandList(text4g, 62, known4gBands) }
    LaunchedEffect(live4gBands) {
        if (!hasEdited4g) {
            text4g = live4gBands.joinToString(", ")
        }
    }

    val live5gBands = remember(signalState.nrBandLock, signalState.nrBand, effective5gBandStrings) {
        active5gBandsFromState(signalState.nrBandLock, signalState.nrBand, effective5gBandStrings)
    }
    var hasEdited5g by rememberSaveable { mutableStateOf(false) }
    var text5g by rememberSaveable { mutableStateOf(live5gBands.joinToString(", ")) }
    val parsed5g = remember(text5g, known5gBands) { parseBandList(text5g, 261, known5gBands) }
    LaunchedEffect(live5gBands) {
        if (!hasEdited5g) {
            text5g = live5gBands.joinToString(", ")
        }
    }

    // Cell locks are momentary: track live serving cell until the user edits a field.
    var hasEdited4gCell by rememberSaveable { mutableStateOf(false) }
    var cell4gPci by remember {
        mutableStateOf(signalState.ltePci.takeIf { it > 0 }?.toString().orEmpty())
    }
    var cell4gEarfcn by remember {
        mutableStateOf(signalState.lteEarfcn?.toString().orEmpty())
    }
    LaunchedEffect(signalState.ltePci, signalState.lteEarfcn) {
        if (!hasEdited4gCell) {
            cell4gPci = signalState.ltePci.takeIf { it > 0 }?.toString().orEmpty()
            cell4gEarfcn = signalState.lteEarfcn?.toString().orEmpty()
        }
    }

    var hasEdited5gCell by rememberSaveable { mutableStateOf(false) }
    var cell5gPci by remember {
        mutableStateOf(signalState.nrPci.takeIf { it > 0 }?.toString().orEmpty())
    }
    var cell5gArfcn by remember {
        mutableStateOf(signalState.nrArfcn?.toString().orEmpty())
    }
    var cell5gBand by remember {
        mutableStateOf(nrBandNumber(signalState.nrBand)?.toString().orEmpty())
    }
    LaunchedEffect(signalState.nrPci, signalState.nrArfcn, signalState.nrBand) {
        if (!hasEdited5gCell) {
            cell5gPci = signalState.nrPci.takeIf { it > 0 }?.toString().orEmpty()
            cell5gArfcn = signalState.nrArfcn?.toString().orEmpty()
            cell5gBand = nrBandNumber(signalState.nrBand)?.toString().orEmpty()
        }
    }

    if (pendingConfirmation != null) {
        val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
        val warnInk = signalColor(1, night)
        val warnBg = signalContainer(1, night)
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.radio_confirm_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = pendingConfirmation!!.first,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(warnBg)
                            .border(1.dp, warnInk.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.radio_confirm_restart_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = warnInk
                        )
                    }
                }
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.radio_apply),
                    onClick = {
                        val action = pendingConfirmation!!.second
                        pendingConfirmation = null
                        action()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = null }) {
                    Text(stringResource(R.string.radio_cancel))
                }
            }
        )
    }

    if (radioSuccessDialogMessage != null) {
        AlertDialog(
            onDismissRequest = onClearRadioSuccessDialog,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.radio_applied_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = radioSuccessDialogMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.radio_ok),
                    onClick = onClearRadioSuccessDialog
                )
            }
        )
    }

    val isErrorDialogVisible = !isExecutingRadioCommand &&
        radioSuccessDialogMessage == null &&
        !radioCommandMessage.isNullOrBlank() &&
        radioCommandSucceeded == false

    if (isErrorDialogVisible) {
        AlertDialog(
            onDismissRequest = onClearRadioMessage,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.radio_failed_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Text(
                    text = radioCommandMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.radio_ok),
                    onClick = onClearRadioMessage
                )
            }
        )
    }

    var activeSection by rememberSaveable { mutableStateOf(RadioSection.HUB) }
    val motion = LocalMotionScale.current
    val hasAccess = signalState.isConnected && signalState.isRouterLoggedIn
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL

    BackHandler(enabled = hasAccess && activeSection != RadioSection.HUB) {
        activeSection = RadioSection.HUB
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
        ) {
            if (!radioCommandMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 10.dp)
                ) {
                    CommandBanner(
                        message = radioCommandMessage,
                        executing = isExecutingRadioCommand,
                        isError = !isExecutingRadioCommand && radioCommandSucceeded == false,
                        onDismiss = onClearRadioMessage
                    )
                }
            }

            if (!hasAccess) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = horizontalPad, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AccessGate(
                        isConnected = signalState.isConnected,
                        onGoToRouterLogin = onGoToRouterLogin
                    )
                    if (signalState.isConnected) {
                        StateSummary(
                            signalState = signalState,
                            supported4gBands = effective4gBands,
                            supported5gBands = effective5gBandStrings
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = activeSection,
                    transitionSpec = {
                        fadeIn(RetroMotion.enter(motion)).togetherWith(fadeOut(RetroMotion.exit(motion)))
                    },
                    label = "radio-section",
                    modifier = Modifier.weight(1f)
                ) { section ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (section != RadioSection.HUB) {
                            val titleRes = when (section) {
                                RadioSection.MODE -> R.string.radio_section_network_mode
                                RadioSection.BAND_4G -> R.string.radio_tab_4g
                                RadioSection.BAND_5G -> R.string.radio_tab_5g
                                RadioSection.CELL_LOCK -> R.string.radio_tab_cell
                                RadioSection.HUB -> R.string.radio_title
                            }
                            InstrumentSubPageHeader(
                                title = stringResource(titleRes),
                                onBack = { activeSection = RadioSection.HUB }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .imePadding()
                                .padding(horizontal = horizontalPad, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (section) {
                                RadioSection.HUB -> {
                                    // Warning sits at the top before any tuning control.
                                    Disclaimer()

                                    val cellLockedCount = listOf(is4gCellLocked(signalState), is5gCellLocked(signalState)).count { it }
                                    val cellValue = if (cellLockedCount > 0) {
                                        stringResource(R.string.radio_cell_locked)
                                    } else {
                                        stringResource(R.string.radio_cell_free)
                                    }

                                    InstrumentGroupHeader(stringResource(R.string.radio_group_tuning))
                                    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                                        Column {
                                            InstrumentMenuRow(
                                                title = stringResource(R.string.radio_state_network),
                                                value = FrequencyConverter.formatBearerModeName(signalState.netSelect),
                                                onClick = { activeSection = RadioSection.MODE }
                                            )
                                            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
                                            InstrumentMenuRow(
                                                title = stringResource(R.string.radio_tab_4g),
                                                value = fourGLockLabel(signalState, effective4gBands),
                                                onClick = { activeSection = RadioSection.BAND_4G }
                                            )
                                            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
                                            InstrumentMenuRow(
                                                title = stringResource(R.string.radio_tab_5g),
                                                value = fiveGLockLabel(signalState, effective5gBandStrings),
                                                onClick = { activeSection = RadioSection.BAND_5G }
                                            )
                                            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
                                            InstrumentMenuRow(
                                                title = stringResource(R.string.radio_tab_cell),
                                                value = cellValue,
                                                statusLevel = if (cellLockedCount > 0) 1 else null,
                                                onClick = { activeSection = RadioSection.CELL_LOCK }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    InstrumentGroupHeader(stringResource(R.string.radio_group_recovery))
                                    val resetPrompt = stringResource(R.string.radio_confirm_reset_all_locks)
                                    val dangerFg = signalColor(2, night)
                                    InstrumentPlate(
                                        modifier = Modifier.fillMaxWidth(),
                                        borderColor = dangerFg.copy(alpha = 0.4f)
                                    ) {
                                        InstrumentMenuRow(
                                            title = stringResource(R.string.radio_reset_all_locks),
                                            titleColor = dangerFg,
                                            enabled = !isExecutingRadioCommand,
                                            showChevron = false,
                                            onClick = { pendingConfirmation = resetPrompt to onResetAllLocks }
                                        )
                                    }
                                }

                                RadioSection.MODE -> {
                                    NetworkModeCard(
                                        signalState = signalState,
                                        isExecuting = isExecutingRadioCommand,
                                        onSetNetworkSelect = onSetNetworkSelect,
                                        onConfirm = { pendingConfirmation = it }
                                    )
                                }

                            RadioSection.BAND_4G -> {
                                BandLockCard4g(
                                    signalState = signalState,
                                    supported4gBands = supportedBands.lte4gBands,
                                    effective4gBands = effective4gBands,
                                    text = text4g,
                                    parsed = parsed4g,
                                    selectedBands = parsed4g.bands.toSet(),
                                    isExecuting = isExecutingRadioCommand,
                                    onTextChange = { raw ->
                                        hasEdited4g = true
                                        text4g = raw
                                    },
                                    onToggleBand = { band ->
                                        val current = parsed4g.bands.toSet()
                                        val updated = if (band in current) current - band else current + band
                                        hasEdited4g = true
                                        text4g = updated.sorted().joinToString(", ")
                                    },
                                    onRemoveBand = { band ->
                                        val updated = parsed4g.bands - band
                                        hasEdited4g = true
                                        text4g = updated.sorted().joinToString(", ")
                                    },
                                    onConfirm = { pendingConfirmation = it },
                                    onSet4gBandLock = { bands, label ->
                                        hasEdited4g = false
                                        onSet4gBandLock(bands, label)
                                    }
                                )
                            }

                            RadioSection.BAND_5G -> {
                                BandLockCard5g(
                                    signalState = signalState,
                                    supported5gBands = supportedBands.effective5gBands,
                                    effective5gBands = effective5gBands,
                                    text = text5g,
                                    parsed = parsed5g,
                                    selectedBands = parsed5g.bands.toSet(),
                                    isExecuting = isExecutingRadioCommand,
                                    onTextChange = { raw ->
                                        hasEdited5g = true
                                        text5g = raw
                                    },
                                    onToggleBand = { band ->
                                        val current = parsed5g.bands.toSet()
                                        val updated = if (band in current) current - band else current + band
                                        hasEdited5g = true
                                        text5g = updated.sorted().joinToString(", ")
                                    },
                                    onRemoveBand = { band ->
                                        val updated = parsed5g.bands - band
                                        hasEdited5g = true
                                        text5g = updated.sorted().joinToString(", ")
                                    },
                                    onConfirm = { pendingConfirmation = it },
                                    onSet5gBandLock = { bands, label ->
                                        hasEdited5g = false
                                        onSet5gBandLock(bands, label)
                                    }
                                )
                            }

                            RadioSection.CELL_LOCK -> {
                                CellLockCard(
                                    signalState = signalState,
                                    isExecuting = isExecutingRadioCommand,
                                    cell4gPci = cell4gPci,
                                    cell4gEarfcn = cell4gEarfcn,
                                    cell5gPci = cell5gPci,
                                    cell5gArfcn = cell5gArfcn,
                                    cell5gBand = cell5gBand,
                                    onCell4gPciChange = {
                                        hasEdited4gCell = true
                                        cell4gPci = it
                                    },
                                    onCell4gEarfcnChange = {
                                        hasEdited4gCell = true
                                        cell4gEarfcn = it
                                    },
                                    onCell5gPciChange = {
                                        hasEdited5gCell = true
                                        cell5gPci = it
                                    },
                                    onCell5gArfcnChange = {
                                        hasEdited5gCell = true
                                        cell5gArfcn = it
                                    },
                                    onCell5gBandChange = {
                                        hasEdited5gCell = true
                                        cell5gBand = it
                                    },
                                    onUseCurrent4g = {
                                        hasEdited4gCell = false
                                        cell4gPci = signalState.ltePci.takeIf { it > 0 }?.toString().orEmpty()
                                        cell4gEarfcn = signalState.lteEarfcn?.toString().orEmpty()
                                    },
                                    onUseCurrent5g = {
                                        hasEdited5gCell = false
                                        cell5gPci = signalState.nrPci.takeIf { it > 0 }?.toString().orEmpty()
                                        cell5gArfcn = signalState.nrArfcn?.toString().orEmpty()
                                        cell5gBand = nrBandNumber(signalState.nrBand)?.toString().orEmpty()
                                    },
                                    onConfirm = { pendingConfirmation = it },
                                    onLock4gCell = onLock4gCell,
                                    onUnlock4gCell = onUnlock4gCell,
                                    onLock5gCell = onLock5gCell,
                                    onUnlock5gCell = onUnlock5gCell
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandBanner(
    message: String,
    executing: Boolean,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val bgColor = when {
        executing -> MaterialTheme.colorScheme.primaryContainer
        isError -> signalContainer(2, night)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = if (isError) {
        signalColor(2, night).copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.outline
    }
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        borderColor = borderColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (executing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                SignalLed(level = if (isError) 2 else 0, size = 6.dp)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!executing) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.radio_close_message),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessGate(
    isConnected: Boolean,
    onGoToRouterLogin: () -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val bgColor = when {
        isConnected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        night -> PaleRedNight
        else -> PaleRed
    }
    val borderColor = if (isConnected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        signalColor(2, night).copy(alpha = 0.4f)
    }
    val titleColor = when {
        isConnected -> MaterialTheme.colorScheme.onPrimaryContainer
        night -> signalColor(2, true)
        else -> PaleRedInk
    }
    val bodyColor = if (isConnected) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        titleColor
    }
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        borderColor = borderColor
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isConnected) Icons.Default.Lock else Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (isConnected) R.string.radio_admin_required_title
                        else R.string.radio_odu_disconnected_title
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor
                )
            }
            Text(
                text = stringResource(
                    if (isConnected) R.string.radio_admin_required_body
                    else R.string.radio_odu_disconnected_body
                ),
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor
            )
            InstrumentButton(
                text = stringResource(R.string.radio_open_router_login),
                onClick = onGoToRouterLogin,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Disclaimer() {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val ink = if (night) signalColor(1, true) else PaleYellowInk
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = if (night) PaleYellowNight else PaleYellow,
        borderColor = ink.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.radio_disclaimer_title),
                style = MaterialTheme.typography.labelLarge,
                color = ink
            )
            Text(
                text = stringResource(R.string.radio_disclaimer_body),
                style = MaterialTheme.typography.bodySmall,
                color = ink
            )
        }
    }
}

@Composable
private fun StateSummary(
    signalState: OduSignalState,
    supported4gBands: List<Int> = FrequencyConverter.SUPPORTED_4G_BANDS,
    supported5gBands: List<String> = FrequencyConverter.FULL_5G_BANDS
) {
    RadioCard(
        title = stringResource(R.string.radio_state_title),
        subtitle = stringResource(R.string.radio_state_subtitle)
    ) {
        SummaryRow(
            label = stringResource(R.string.radio_state_network),
            value = FrequencyConverter.formatBearerModeName(signalState.netSelect)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_4g_lock),
            value = fourGLockLabel(signalState, supported4gBands)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_5g_lock),
            value = fiveGLockLabel(signalState, supported5gBands)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_4g_cell),
            value = if (is4gCellLocked(signalState)) {
                signalState.lockLteCell.orEmpty()
            } else {
                stringResource(R.string.radio_cell_free)
            }
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_5g_cell),
            value = if (is5gCellLocked(signalState)) {
                signalState.lockNrCell.orEmpty()
            } else {
                stringResource(R.string.radio_cell_free)
            }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MonoLabel.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.1f),
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NetworkModeCard(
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
private fun BandLockCard4g(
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
private fun BandLockCard5g(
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

@Composable
private fun CellLockCard(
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

@Composable
private fun RadioCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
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
                    text = title,
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun MicroLabel(text: String) {
    Text(
        text = text,
        style = PlateLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun BandRemovableChip(
    label: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    val fill = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    }
    val fg = if (enabled) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onRemove),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 60.dp)
                .height(34.dp)
                .clip(shape)
                .background(fill, shape)
                .border(
                    1.dp,
                    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    shape
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
            if (enabled) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun StateTag(text: String, level: Int?) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val foreground = when {
        level == 0 && !night -> PaleGreenInk
        level == 1 && !night -> PaleYellowInk
        level == 2 && !night -> PaleRedInk
        level != null -> signalColor(level, night)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (level != null) {
            SignalLed(level = level, size = 6.dp)
        }
        Text(
            text = text,
            style = MonoLabel.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = foreground,
            maxLines = 1
        )
    }
}

@Composable
private fun fourGLockLabel(
    signalState: OduSignalState,
    supportedBands: List<Int> = FrequencyConverter.SUPPORTED_4G_BANDS
): String {
    val bands = FrequencyConverter.parse4gActiveBands(signalState.lteBandLock)
        ?: return stringResource(R.string.radio_state_not_reported)
    val target = supportedBands.ifEmpty { FrequencyConverter.SUPPORTED_4G_BANDS }
    return when {
        bands.isEmpty() -> stringResource(R.string.radio_all_bands_auto)
        bands.containsAll(target) -> stringResource(R.string.radio_all_bands_auto)
        else -> bands.joinToString(", ") { "B$it" }
    }
}

@Composable
private fun fiveGLockLabel(
    signalState: OduSignalState,
    supportedBands: List<String> = FrequencyConverter.FULL_5G_BANDS
): String {
    val raw = signalState.nrBandLock ?: return stringResource(R.string.radio_state_not_reported)
    val bands = FrequencyConverter.parse5gActiveBands(raw)
    val target = supportedBands.ifEmpty { FrequencyConverter.FULL_5G_BANDS }
    return if (bands.isEmpty() || bands.containsAll(target)) {
        stringResource(R.string.radio_all_bands_auto)
    } else {
        bands.joinToString(", ") { "n$it" }
    }
}

private fun is4gCellLocked(signalState: OduSignalState): Boolean = isCellLockActive(signalState.lockLteCell)

private fun is5gCellLocked(signalState: OduSignalState): Boolean = isCellLockActive(signalState.lockNrCell)

private fun parseCellLockNumbers(raw: String?): List<Int> =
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

private fun nrBandNumber(raw: String): Int? {
    val digits = raw.trim().removePrefix("n").removePrefix("N")
    return digits.toIntOrNull()
}
