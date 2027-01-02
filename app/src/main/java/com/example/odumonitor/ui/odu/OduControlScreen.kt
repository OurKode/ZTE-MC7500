package com.example.odumonitor.ui.odu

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
import androidx.compose.material3.MaterialTheme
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

private enum class OduPage {
    HUB,
    SESSION,
    POWER,
    SCHEDULES,
    WATCHDOG,
    ANTENNA
}

@Composable
fun OduControlScreen(
    signalState: OduSignalState,
    horizontalPad: Dp,
    isExecutingCommand: Boolean,
    commandMessage: String?,
    commandSucceeded: Boolean? = null,
    successDialogMessage: String? = null,
    onSetAntennaMode: (String) -> Unit,
    onSetWwanEnabled: (Boolean) -> Unit,
    onReconnectDataSession: () -> Unit,
    onRebootDevice: () -> Unit,
    onPowerOffDevice: () -> Unit,
    onSetWatchdog: (Boolean, String, Int, Int) -> Unit,
    onSetRebootSchedule: (Boolean, String, String?, Int, Int) -> Unit,
    onSetPowerOnOffSchedule: (Boolean, Int, Int, Int, Int) -> Unit,
    onClearMessage: () -> Unit,
    onClearSuccessDialog: () -> Unit,
    onGoToRouterLogin: () -> Unit,
    openSessionRequestId: Int = 0
) {
    var currentPage by rememberSaveable { mutableStateOf(OduPage.HUB) }
    LaunchedEffect(openSessionRequestId) {
        if (openSessionRequestId > 0) {
            currentPage = OduPage.SESSION
        }
    }
    var pendingConfirmation by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val motion = LocalMotionScale.current
    val hasAccess = signalState.isConnected && signalState.isRouterLoggedIn

    BackHandler(enabled = currentPage != OduPage.HUB) {
        currentPage = OduPage.HUB
    }

    pendingConfirmation?.let { (message, action) ->
        OduConfirmationDialog(
            message = message,
            onConfirm = {
                pendingConfirmation = null
                action()
            },
            onDismiss = { pendingConfirmation = null }
        )
    }

    if (successDialogMessage != null) {
        OduSuccessDialog(
            message = successDialogMessage,
            onDismiss = onClearSuccessDialog
        )
    }

    val isErrorDialogVisible = !isExecutingCommand &&
        successDialogMessage == null &&
        !commandMessage.isNullOrBlank() &&
        commandSucceeded == false

    if (isErrorDialogVisible) {
        OduErrorDialog(
            message = commandMessage.orEmpty(),
            onDismiss = onClearMessage
        )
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
            if (!commandMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 10.dp)
                ) {
                    OduStatusBanner(
                        message = commandMessage,
                        executing = isExecutingCommand,
                        isError = !isExecutingCommand && commandSucceeded == false,
                        onDismiss = onClearMessage
                    )
                }
            }

            if (!hasAccess) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPad, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OduAccessGate(
                        isConnected = signalState.isConnected,
                        onGoToRouterLogin = onGoToRouterLogin
                    )
                }
            } else {
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        fadeIn(RetroMotion.enter(motion)).togetherWith(fadeOut(RetroMotion.exit(motion)))
                    },
                    label = "odu-page",
                    modifier = Modifier.weight(1f)
                ) { page ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (page != OduPage.HUB) {
                            val titleRes = when (page) {
                                OduPage.SESSION -> R.string.odu_menu_session
                                OduPage.POWER -> R.string.odu_menu_power
                                OduPage.SCHEDULES -> R.string.odu_menu_schedules
                                OduPage.WATCHDOG -> R.string.odu_menu_watchdog
                                OduPage.ANTENNA -> R.string.odu_menu_antenna
                                OduPage.HUB -> R.string.odu_title
                            }
                            InstrumentSubPageHeader(
                                title = stringResource(titleRes),
                                onBack = { currentPage = OduPage.HUB }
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
                            when (page) {
                                OduPage.HUB -> OduHubContent(
                                    signalState = signalState,
                                    onOpenPage = { currentPage = it }
                                )

                                OduPage.SESSION -> OduSessionPage(
                                    signalState = signalState,
                                    isExecuting = isExecutingCommand,
                                    onSetWwanEnabled = onSetWwanEnabled,
                                    onReconnectDataSession = onReconnectDataSession,
                                    onConfirm = { pendingConfirmation = it }
                                )

                                OduPage.POWER -> OduPowerPage(
                                    isExecuting = isExecutingCommand,
                                    onRebootDevice = onRebootDevice,
                                    onPowerOffDevice = onPowerOffDevice,
                                    onConfirm = { pendingConfirmation = it }
                                )

                                OduPage.SCHEDULES -> OduSchedulesPage(
                                    signalState = signalState,
                                    isExecuting = isExecutingCommand,
                                    onSetRebootSchedule = onSetRebootSchedule,
                                    onSetPowerOnOffSchedule = onSetPowerOnOffSchedule,
                                    onConfirm = { pendingConfirmation = it }
                                )

                                OduPage.WATCHDOG -> OduWatchdogPage(
                                    signalState = signalState,
                                    isExecuting = isExecutingCommand,
                                    onSetWatchdog = onSetWatchdog,
                                    onConfirm = { pendingConfirmation = it }
                                )

                                OduPage.ANTENNA -> OduAntennaPage(
                                    signalState = signalState,
                                    isExecuting = isExecutingCommand,
                                    onSetAntennaMode = onSetAntennaMode,
                                    onConfirm = { pendingConfirmation = it }
                                )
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
private fun OduHubContent(
    signalState: OduSignalState,
    onOpenPage: (OduPage) -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val rawStatus = signalState.wwanConnectStatus?.lowercase().orEmpty()
    val isDown = rawStatus.contains("disconnect")
    val isUp = rawStatus.contains("connect") && !isDown
    val sessionLabel = when {
        isDown -> stringResource(R.string.radio_wwan_down)
        isUp -> stringResource(R.string.radio_wwan_up)
        else -> stringResource(R.string.radio_wwan_unknown)
    }
    val sessionLevel = when {
        isDown -> 2
        isUp -> 0
        else -> null
    }
    val anyScheduleOn = signalState.rebootScheduleEnabled
    val scheduleSubtitle = if (signalState.rebootScheduleEnabled) {
        val hh = signalState.rebootScheduleHour?.padStart(2, '0') ?: "04"
        val mm = signalState.rebootScheduleMin?.padStart(2, '0') ?: "00"
        val modeLabel = if (signalState.rebootScheduleMode == "1") {
            stringResource(R.string.odu_schedule_mode_weekly)
        } else {
            stringResource(R.string.odu_schedule_mode_daily)
        }
        "$modeLabel · $hh:$mm"
    } else {
        stringResource(R.string.odu_menu_schedules_sub)
    }
    val watchdogSubtitle = if (signalState.watchdogEnabled && !signalState.watchdogUrl.isNullOrBlank()) {
        "Ping ${signalState.watchdogUrl}"
    } else {
        stringResource(R.string.odu_menu_watchdog_sub)
    }
    val onText = stringResource(R.string.settings_state_on)
    val offText = stringResource(R.string.settings_state_off)
    val antennaLabel = (signalState.antennaMode ?: "auto").uppercase()

    InstrumentGroupHeader(stringResource(R.string.odu_group_runtime))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column {
            InstrumentMenuRow(
                title = stringResource(R.string.odu_menu_session),
                subtitle = stringResource(R.string.odu_menu_session_sub),
                value = sessionLabel,
                statusLevel = sessionLevel,
                valueColor = if (sessionLevel != null) signalColor(sessionLevel, night) else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onOpenPage(OduPage.SESSION) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.odu_menu_power),
                subtitle = stringResource(R.string.odu_menu_power_sub),
                onClick = { onOpenPage(OduPage.POWER) }
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    InstrumentGroupHeader(stringResource(R.string.odu_group_automation))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column {
            InstrumentMenuRow(
                title = stringResource(R.string.odu_menu_schedules),
                subtitle = scheduleSubtitle,
                value = if (anyScheduleOn) onText else offText,
                statusLevel = if (anyScheduleOn) 0 else null,
                onClick = { onOpenPage(OduPage.SCHEDULES) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.odu_menu_watchdog),
                subtitle = watchdogSubtitle,
                value = if (signalState.watchdogEnabled) onText else offText,
                statusLevel = if (signalState.watchdogEnabled) 0 else null,
                onClick = { onOpenPage(OduPage.WATCHDOG) }
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    InstrumentGroupHeader(stringResource(R.string.odu_group_debug))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        InstrumentMenuRow(
            title = stringResource(R.string.odu_menu_antenna),
            subtitle = stringResource(R.string.odu_menu_antenna_sub),
            value = antennaLabel,
            statusLevel = if (antennaLabel == "AUTO") null else 1,
            onClick = { onOpenPage(OduPage.ANTENNA) }
        )
    }
}
