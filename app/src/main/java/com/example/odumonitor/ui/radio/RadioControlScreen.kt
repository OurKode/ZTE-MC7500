package com.example.odumonitor.ui.radio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentGroupHeader
import com.example.odumonitor.ui.theme.InstrumentMenuRow
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentSubPageHeader
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.util.FrequencyConverter

private enum class RadioSection {
    HUB,
    MODE,
    BAND_4G,
    BAND_5G,
    CELL_LOCK
}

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

    pendingConfirmation?.let { (prompt, action) ->
        RadioConfirmationDialog(
            prompt = prompt,
            onConfirm = {
                pendingConfirmation = null
                action()
            },
            onDismiss = { pendingConfirmation = null }
        )
    }

    if (radioSuccessDialogMessage != null) {
        RadioSuccessDialog(
            message = radioSuccessDialogMessage,
            onDismiss = onClearRadioSuccessDialog
        )
    }

    val isErrorDialogVisible = !isExecutingRadioCommand &&
        radioSuccessDialogMessage == null &&
        !radioCommandMessage.isNullOrBlank() &&
        radioCommandSucceeded == false

    if (isErrorDialogVisible) {
        RadioErrorDialog(
            message = radioCommandMessage.orEmpty(),
            onDismiss = onClearRadioMessage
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
