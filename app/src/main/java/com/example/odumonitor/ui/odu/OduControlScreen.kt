package com.example.odumonitor.ui.odu

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentGroupHeader
import com.example.odumonitor.ui.theme.InstrumentMenuRow
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentSubPageHeader
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedInk
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowInk
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.SignalLed
import com.example.odumonitor.ui.theme.getRsrpColor
import com.example.odumonitor.ui.theme.getRsrqColor
import com.example.odumonitor.ui.theme.getSinrColor
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer
import com.example.odumonitor.util.FrequencyConverter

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
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_odu_confirm_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.settings_odu_confirm_apply),
                    onClick = {
                        pendingConfirmation = null
                        action()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    if (successDialogMessage != null) {
        AlertDialog(
            onDismissRequest = onClearSuccessDialog,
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
                    text = successDialogMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.radio_ok),
                    onClick = onClearSuccessDialog
                )
            }
        )
    }

    val isErrorDialogVisible = !isExecutingCommand &&
        successDialogMessage == null &&
        !commandMessage.isNullOrBlank() &&
        commandSucceeded == false

    if (isErrorDialogVisible) {
        AlertDialog(
            onDismissRequest = onClearMessage,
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
                    text = commandMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.radio_ok),
                    onClick = onClearMessage
                )
            }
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

@Composable
private fun OduSessionPage(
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
private fun OduPowerPage(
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
private fun OduSchedulesPage(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OduWatchdogPage(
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

@Composable
private fun OduAntennaPage(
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

@Composable
private fun OduWarningPlate(title: String, body: String) {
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
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = ink)
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = ink)
        }
    }
}

@Composable
private fun OduAccessGate(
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
                    if (isConnected) R.string.odu_admin_required_body
                    else R.string.radio_odu_disconnected_body
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (isConnected) MaterialTheme.colorScheme.onSurfaceVariant else titleColor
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
private fun OduStatusBanner(
    message: String,
    executing: Boolean,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val bg = when {
        isError -> if (night) PaleRedNight else PaleRed
        executing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val border = when {
        isError -> signalColor(2, night).copy(alpha = 0.45f)
        executing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline
    }
    val ink = if (isError) signalColor(2, night) else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (executing) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 1.5.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!executing) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.radio_close_message),
                    tint = ink,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
