package com.example.odumonitor.ui.settings

import android.os.Build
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppLanguage
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.data.update.ReleaseNotesFormatter
import com.example.odumonitor.ui.common.DiagnosticsFormatter
import com.example.odumonitor.ui.common.formatBytes
import com.example.odumonitor.ui.common.formatCount
import com.example.odumonitor.ui.theme.EditorialDisplay
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTabStrip
import com.example.odumonitor.ui.theme.InstrumentTag
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabelText
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer
import java.util.Locale

enum class SettingsSection {
    ROUTER,
    DISPLAY,
    WIDGET,
    SYSTEM
}

@Composable
fun SettingsScreen(
    horizontalPad: Dp,
    config: WidgetConfig,
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    routerCreds: RouterCredentials,
    notifConfig: NotificationConfig,
    historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
    storageStats: StorageStats = StorageStats(),
    signalState: OduSignalState = OduSignalState(),
    supportedBands: RouterBandCapabilities = RouterBandCapabilities(),
    isTestingLogin: Boolean,
    loginStatusMessage: String?,
    loginStatusSuccess: Boolean? = null,
    isRouterLoggedIn: Boolean = false,
    onConfigChanged: (WidgetConfig) -> Unit,
    onAppearanceConfigChanged: (AppearanceConfig) -> Unit = {},
    onRouterCredentialsChanged: (RouterCredentials) -> Unit,
    onTestLogin: (RouterCredentials) -> Unit,
    onForgetCertificatePin: () -> Unit = {},
    onNotificationConfigChanged: (NotificationConfig) -> Unit,
    onHistoryRetentionChanged: (HistoryRetention) -> Unit = {},
    onClearHistory: () -> Unit = {},
    appUpdateState: AppUpdateState = AppUpdateState.Idle,
    onCheckForAppUpdate: () -> Unit = {},
    onDownloadAppUpdate: () -> Unit = {},
    onCancelAppUpdate: () -> Unit = {},
    onInstallAppUpdate: (String) -> Unit = {},
    showUpdateDialog: Boolean = false,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateDialog: () -> Unit = {},
    selectedSection: SettingsSection? = null,
    onSelectSection: ((SettingsSection) -> Unit)? = null
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current

    var localSection by rememberSaveable { mutableStateOf(SettingsSection.ROUTER) }
    val activeSection = selectedSection ?: localSection
    val setSection: (SettingsSection) -> Unit = { next ->
        localSection = next
        onSelectSection?.invoke(next)
    }

    var confirmClearHistory by remember { mutableStateOf(false) }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_clear_history_confirm_title),
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_clear_history_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.settings_clear_history_confirm_action),
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            }
        )
    }

    if (showUpdateDialog && appUpdateState is AppUpdateState.Available) {
        val info = appUpdateState.info
        val headingColor = MaterialTheme.colorScheme.onSurface
        val formattedNotes = remember(info.releaseNotes, headingColor) {
            formatReleaseNotesAnnotated(info.releaseNotes, headingColor)
        }
        AlertDialog(
            onDismissRequest = onDismissUpdateDialog,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.ota_dialog_title, info.versionName),
                        style = EditorialTitle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (info.assetSizeBytes > 0L) {
                        Text(
                            text = formatMegabytes(info.assetSizeBytes),
                            style = MonoLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                if (info.releaseNotes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = formattedNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                InstrumentButton(
                    text = stringResource(R.string.ota_download_button),
                    onClick = onDownloadAppUpdate
                )
            },
            dismissButton = {
                TextButton(onClick = onDismissUpdateDialog) {
                    Text(stringResource(R.string.ota_later_button))
                }
            }
        )
    }

    val tabItems = listOf(
        stringResource(R.string.settings_tab_router),
        stringResource(R.string.settings_tab_display),
        stringResource(R.string.settings_tab_widget),
        stringResource(R.string.settings_tab_system)
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
        ) {
            // Pinned section tabs directly under the compact top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = horizontalPad, end = horizontalPad, top = 2.dp)
            ) {
                InstrumentTabStrip(
                    items = tabItems,
                    selectedIndex = activeSection.ordinal,
                    onSelected = { idx ->
                        SettingsSection.entries.getOrNull(idx)?.let(setSection)
                    }
                )
            }

            // Scrollable content for the selected section
            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    fadeIn(RetroMotion.enter(motion)).togetherWith(fadeOut(RetroMotion.exit(motion)))
                },
                label = "settings-section",
                modifier = Modifier.weight(1f)
            ) { section ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = horizontalPad, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (section) {
                        SettingsSection.ROUTER -> {
                            RouterAccessSection(
                                isDark = isDark,
                                routerCreds = routerCreds,
                                isTestingLogin = isTestingLogin,
                                loginStatusMessage = loginStatusMessage,
                                loginStatusSuccess = loginStatusSuccess,
                                isRouterLoggedIn = isRouterLoggedIn,
                                onRouterCredentialsChanged = onRouterCredentialsChanged,
                                onTestLogin = onTestLogin,
                                onForgetCertificatePin = onForgetCertificatePin
                            )
                        }

                        SettingsSection.DISPLAY -> {
                            DisplaySection(
                                appearanceConfig = appearanceConfig,
                                onAppearanceConfigChanged = onAppearanceConfigChanged
                            )
                        }

                        SettingsSection.WIDGET -> {
                            WidgetSection(
                                config = config,
                                onConfigChanged = onConfigChanged
                            )
                        }

                        SettingsSection.SYSTEM -> {
                            SystemSection(
                                isDark = isDark,
                                notifConfig = notifConfig,
                                historyRetention = historyRetention,
                                storageStats = storageStats,
                                signalState = signalState,
                                supportedBands = supportedBands,
                                appUpdateState = appUpdateState,
                                onNotificationConfigChanged = onNotificationConfigChanged,
                                onHistoryRetentionChanged = onHistoryRetentionChanged,
                                onRequestClearHistory = { confirmClearHistory = true },
                                onCheckForAppUpdate = onCheckForAppUpdate,
                                onDownloadAppUpdate = onDownloadAppUpdate,
                                onCancelAppUpdate = onCancelAppUpdate,
                                onInstallAppUpdate = onInstallAppUpdate,
                                onOpenUpdateDialog = onOpenUpdateDialog
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouterAccessSection(
    isDark: Boolean,
    routerCreds: RouterCredentials,
    isTestingLogin: Boolean,
    loginStatusMessage: String?,
    loginStatusSuccess: Boolean?,
    isRouterLoggedIn: Boolean,
    onRouterCredentialsChanged: (RouterCredentials) -> Unit,
    onTestLogin: (RouterCredentials) -> Unit,
    onForgetCertificatePin: () -> Unit
) {
    var hostInput by remember(routerCreds) { mutableStateOf(routerCreds.host) }
    var usernameInput by remember(routerCreds) { mutableStateOf(routerCreds.username) }
    var passwordInput by remember(routerCreds) { mutableStateOf(routerCreds.password) }
    var isLoginEnabled by remember(routerCreds) { mutableStateOf(routerCreds.isLoginEnabled) }
    var showPassword by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableStateOf(0) }
    var wasTestingLogin by remember { mutableStateOf(false) }

    LaunchedEffect(isTestingLogin, loginStatusSuccess) {
        if (wasTestingLogin && !isTestingLogin && loginStatusSuccess == false) {
            cooldownSeconds = 3
            while (cooldownSeconds > 0) {
                kotlinx.coroutines.delay(1000L)
                cooldownSeconds--
            }
        }
        wasTestingLogin = isTestingLogin
    }

    val isDirty = hostInput.trim() != routerCreds.host.trim() ||
        usernameInput.trim() != routerCreds.username.trim() ||
        passwordInput != routerCreds.password ||
        !routerCreds.isLoginEnabled
    val canSubmitLogin = !isTestingLogin && cooldownSeconds == 0 && (isDirty || !isRouterLoggedIn)

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_router_credentials_title),
                description = stringResource(R.string.settings_router_credentials_desc)
            )

            SettingsToggleRow(
                label = stringResource(R.string.settings_auto_login),
                checked = isLoginEnabled,
                onCheckedChange = {
                    isLoginEnabled = it
                    onRouterCredentialsChanged(
                        routerCreds.copy(
                            host = hostInput,
                            username = usernameInput,
                            password = passwordInput,
                            isLoginEnabled = it
                        )
                    )
                }
            )

            InstrumentDivider()

            InstrumentTextField(
                value = hostInput,
                onValueChange = { hostInput = it },
                label = stringResource(R.string.settings_router_host).uppercase()
            )

            InstrumentTextField(
                value = usernameInput,
                onValueChange = { usernameInput = it },
                label = stringResource(R.string.settings_username).uppercase()
            )

            InstrumentTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = stringResource(R.string.settings_password).uppercase(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingContent = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(
                                if (showPassword) R.string.settings_hide_password else R.string.settings_show_password
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )

            InstrumentButton(
                text = when {
                    isTestingLogin -> stringResource(R.string.settings_authenticating)
                    cooldownSeconds > 0 -> stringResource(R.string.settings_login_cooldown, cooldownSeconds)
                    !isDirty && isRouterLoggedIn -> stringResource(R.string.settings_signed_in)
                    else -> stringResource(R.string.settings_save_and_test_login)
                },
                enabled = canSubmitLogin,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    isLoginEnabled = true
                    onTestLogin(
                        RouterCredentials(
                            host = hostInput,
                            username = usernameInput,
                            password = passwordInput,
                            isLoginEnabled = true
                        )
                    )
                }
            )

            if (loginStatusMessage != null) {
                val level = if (loginStatusSuccess == true) 0 else 2
                val bannerShape = RoundedCornerShape(8.dp)
                val bannerFg = signalColor(level, isDark)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(bannerShape)
                        .background(signalContainer(level, isDark), bannerShape)
                        .border(1.dp, bannerFg.copy(alpha = 0.25f), bannerShape)
                        .padding(12.dp)
                ) {
                    Text(
                        text = loginStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = bannerFg,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_tls_title),
                description = stringResource(R.string.settings_tls_desc)
            )
            InstrumentButton(
                text = stringResource(R.string.settings_forget_certificate),
                filled = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = onForgetCertificatePin
            )
            Text(
                text = stringResource(R.string.settings_forget_certificate_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DisplaySection(
    appearanceConfig: AppearanceConfig,
    onAppearanceConfigChanged: (AppearanceConfig) -> Unit
) {
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_appearance_title),
                description = stringResource(R.string.settings_appearance_desc)
            )

            PlateLabelText(stringResource(R.string.settings_skin_label).uppercase())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val skins = listOf(
                    RetroSkin.SYSTEM to stringResource(R.string.settings_skin_system),
                    RetroSkin.CREAM to stringResource(R.string.settings_skin_cream),
                    RetroSkin.CHARCOAL to stringResource(R.string.settings_skin_charcoal)
                )
                skins.forEach { (skin, label) ->
                    InstrumentChip(
                        selected = appearanceConfig.skin == skin,
                        onClick = { onAppearanceConfigChanged(appearanceConfig.copy(skin = skin)) },
                        label = label,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (appearanceConfig.skin == RetroSkin.SYSTEM) {
                Text(
                    text = stringResource(R.string.settings_skin_system_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            InstrumentDivider()

            PlateLabelText(stringResource(R.string.settings_language_label).uppercase())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val languages = listOf(
                    AppLanguage.SYSTEM to stringResource(R.string.settings_language_system),
                    AppLanguage.INDONESIAN to stringResource(R.string.settings_language_id),
                    AppLanguage.ENGLISH to stringResource(R.string.settings_language_en)
                )
                languages.forEach { (language, label) ->
                    InstrumentChip(
                        selected = appearanceConfig.language == language,
                        onClick = { onAppearanceConfigChanged(appearanceConfig.copy(language = language)) },
                        label = label,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlateLabelText(stringResource(R.string.settings_chart_elements_title).uppercase())
                Spacer(Modifier.height(2.dp))
                SettingsToggleRow(
                    label = stringResource(R.string.settings_chart_traffic),
                    checked = appearanceConfig.showTrafficChart,
                    onCheckedChange = { onAppearanceConfigChanged(appearanceConfig.copy(showTrafficChart = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_chart_5g),
                    checked = appearanceConfig.show5gChart,
                    onCheckedChange = { onAppearanceConfigChanged(appearanceConfig.copy(show5gChart = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_chart_4g),
                    checked = appearanceConfig.show4gChart,
                    onCheckedChange = { onAppearanceConfigChanged(appearanceConfig.copy(show4gChart = it)) }
                )
            }

            InstrumentDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlateLabelText(stringResource(R.string.settings_modules_title).uppercase())
                Spacer(Modifier.height(2.dp))
                SettingsToggleRow(
                    label = stringResource(R.string.settings_ca_card),
                    checked = appearanceConfig.showCarrierAggregationCard,
                    onCheckedChange = {
                        onAppearanceConfigChanged(appearanceConfig.copy(showCarrierAggregationCard = it))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetSection(
    config: WidgetConfig,
    onConfigChanged: (WidgetConfig) -> Unit
) {
    // Sync cadence first: highest-impact control on this tab
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlateLabelText(stringResource(R.string.settings_sync_interval_title).uppercase())
            val intervals = listOf(
                15 to stringResource(R.string.settings_interval_15),
                30 to stringResource(R.string.settings_interval_30),
                60 to stringResource(R.string.settings_interval_60),
                180 to stringResource(R.string.settings_interval_180),
                360 to stringResource(R.string.settings_interval_360),
                -1 to stringResource(R.string.settings_interval_manual)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                intervals.chunked(3).forEach { rowIntervals ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowIntervals.forEach { (minutes, label) ->
                            InstrumentChip(
                                selected = config.updateIntervalMinutes == minutes,
                                onClick = { onConfigChanged(config.copy(updateIntervalMinutes = minutes)) },
                                label = label,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowIntervals.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_widget_title),
                description = stringResource(R.string.settings_widget_desc)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PlateLabelText(stringResource(R.string.settings_widget_group_signal).uppercase())
                Spacer(Modifier.height(2.dp))
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_5g),
                    checked = config.show5g,
                    onCheckedChange = { onConfigChanged(config.copy(show5g = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_4g),
                    checked = config.show4g,
                    onCheckedChange = { onConfigChanged(config.copy(show4g = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_provider),
                    checked = config.showProviderStatus,
                    onCheckedChange = { onConfigChanged(config.copy(showProviderStatus = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_band),
                    checked = config.showBandInfo,
                    onCheckedChange = { onConfigChanged(config.copy(showBandInfo = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_sinr),
                    checked = config.showSinrRsrq,
                    onCheckedChange = { onConfigChanged(config.copy(showSinrRsrq = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_pci),
                    checked = config.showPciTower,
                    onCheckedChange = { onConfigChanged(config.copy(showPciTower = it)) }
                )
            }

            InstrumentDivider()

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PlateLabelText(stringResource(R.string.settings_widget_group_traffic).uppercase())
                Spacer(Modifier.height(2.dp))
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_traffic),
                    checked = config.showTrafficGateway,
                    onCheckedChange = { onConfigChanged(config.copy(showTrafficGateway = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_packets),
                    checked = config.showPacketIntegrity,
                    onCheckedChange = { onConfigChanged(config.copy(showPacketIntegrity = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_timestamp),
                    checked = config.showTimestamp,
                    onCheckedChange = { onConfigChanged(config.copy(showTimestamp = it)) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemSection(
    isDark: Boolean,
    notifConfig: NotificationConfig,
    historyRetention: HistoryRetention,
    storageStats: StorageStats,
    signalState: OduSignalState,
    supportedBands: RouterBandCapabilities,
    appUpdateState: AppUpdateState,
    onNotificationConfigChanged: (NotificationConfig) -> Unit,
    onHistoryRetentionChanged: (HistoryRetention) -> Unit,
    onRequestClearHistory: () -> Unit,
    onCheckForAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onCancelAppUpdate: () -> Unit,
    onInstallAppUpdate: (String) -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    AppUpdateCard(
        isDark = isDark,
        updateState = appUpdateState,
        onCheck = onCheckForAppUpdate,
        onOpenDetails = onOpenUpdateDialog,
        onDownload = onDownloadAppUpdate,
        onCancel = onCancelAppUpdate,
        onInstall = onInstallAppUpdate
    )

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_notifications_title),
                description = stringResource(R.string.settings_notifications_desc)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsToggleRow(
                    label = stringResource(R.string.settings_notif_service),
                    checked = notifConfig.isServiceEnabled,
                    onCheckedChange = { onNotificationConfigChanged(notifConfig.copy(isServiceEnabled = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_notif_band),
                    checked = notifConfig.notifyBandChange,
                    enabled = notifConfig.isServiceEnabled,
                    onCheckedChange = { onNotificationConfigChanged(notifConfig.copy(notifyBandChange = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_notif_wan_ip),
                    checked = notifConfig.notifyWanIpChange,
                    enabled = notifConfig.isServiceEnabled,
                    onCheckedChange = { onNotificationConfigChanged(notifConfig.copy(notifyWanIpChange = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_notif_offline),
                    checked = notifConfig.notifyOduOffline,
                    enabled = notifConfig.isServiceEnabled,
                    onCheckedChange = { onNotificationConfigChanged(notifConfig.copy(notifyOduOffline = it)) }
                )
            }
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_storage_title),
                description = stringResource(R.string.settings_storage_desc)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlateLabelText(stringResource(R.string.settings_retention_title).uppercase())
                Text(
                    text = stringResource(R.string.settings_retention_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val retentionOptions = listOf(
                    HistoryRetention.ONE_HOUR to stringResource(R.string.settings_retention_1h),
                    HistoryRetention.SIX_HOURS to stringResource(R.string.settings_retention_6h),
                    HistoryRetention.TWENTY_FOUR_HOURS to stringResource(R.string.settings_retention_24h)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    retentionOptions.forEach { (retentionOption, label) ->
                        InstrumentChip(
                            selected = historyRetention == retentionOption,
                            onClick = { onHistoryRetentionChanged(retentionOption) },
                            label = label,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.settings_storage_stats,
                        formatBytes(storageStats.sizeBytes),
                        formatCount(storageStats.sampleCount)
                    ),
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            InstrumentDivider()

            val dangerFg = signalColor(2, isDark)
            val dangerBg = signalContainer(2, isDark)
            val dangerShape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(dangerShape)
                    .background(dangerBg, dangerShape)
                    .border(1.dp, dangerFg.copy(alpha = 0.45f), dangerShape)
                    .clickable(onClick = onRequestClearHistory)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = dangerFg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_clear_history),
                    style = MaterialTheme.typography.labelLarge,
                    color = dangerFg
                )
            }
        }
    }

    val clipboardManager = LocalClipboardManager.current
    var diagnosticsCopied by remember { mutableStateOf(false) }
    val fwVersion = signalState.softwareVersion?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.settings_firmware_unknown)

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_diagnostics_title),
                description = stringResource(R.string.settings_diagnostics_desc)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlateLabelText(stringResource(R.string.settings_firmware_label))
                Text(
                    text = fwVersion,
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val deviceMeta = listOfNotNull(
                    signalState.modelName?.takeIf { it.isNotBlank() },
                    signalState.hardwareVersion?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (deviceMeta.isNotEmpty()) {
                    Text(
                        text = deviceMeta,
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            InstrumentButton(
                text = stringResource(
                    if (diagnosticsCopied) R.string.settings_diagnostics_copied
                    else R.string.settings_copy_diagnostics
                ),
                onClick = {
                    val report = DiagnosticsFormatter.build(
                        appVersion = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE,
                        androidSdk = Build.VERSION.SDK_INT,
                        deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                        signal = signalState,
                        supportedBands = supportedBands,
                        storageStats = storageStats
                    )
                    clipboardManager.setText(AnnotatedString(report))
                    diagnosticsCopied = true
                },
                filled = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Text(
        text = stringResource(
            R.string.settings_footer_version,
            BuildConfig.VERSION_NAME,
            BuildConfig.VERSION_CODE
        ),
        style = MonoLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

@Composable
private fun SectionPlateHeader(
    title: String,
    description: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = EditorialTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            },
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        InstrumentToggle(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun AppUpdateCard(
    isDark: Boolean,
    updateState: AppUpdateState,
    onCheck: () -> Unit,
    onOpenDetails: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onInstall: (String) -> Unit
) {
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.ota_title),
                description = stringResource(R.string.ota_desc)
            )

            when (updateState) {
                is AppUpdateState.Idle -> {
                    Text(
                        text = stringResource(R.string.ota_current_version, BuildConfig.VERSION_NAME),
                        style = MonoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    InstrumentButton(
                        text = stringResource(R.string.ota_check_button),
                        filled = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCheck
                    )
                }

                is AppUpdateState.Checking -> {
                    Text(
                        text = stringResource(R.string.ota_checking),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is AppUpdateState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.ota_up_to_date, updateState.currentVersion),
                        style = MaterialTheme.typography.bodySmall,
                        color = signalColor(0, isDark),
                        fontWeight = FontWeight.Medium
                    )
                    InstrumentButton(
                        text = stringResource(R.string.ota_check_button),
                        filled = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCheck
                    )
                }

                is AppUpdateState.Available -> {
                    val info = updateState.info
                    val headerText = if (info.assetSizeBytes > 0L) {
                        stringResource(
                            R.string.ota_available_size,
                            info.versionName,
                            formatMegabytes(info.assetSizeBytes)
                        )
                    } else {
                        stringResource(R.string.ota_available, info.versionName)
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    InstrumentButton(
                        text = stringResource(R.string.ota_view_details_button),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenDetails
                    )
                }

                is AppUpdateState.Downloading -> {
                    val targetProgress = (updateState.progressPercent / 100f).coerceIn(0f, 1f)
                    Text(
                        text = stringResource(
                            R.string.ota_downloading,
                            updateState.info.versionName,
                            updateState.progressPercent
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    if (updateState.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { targetProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${formatMegabytes(updateState.downloadedBytes)} / ${formatMegabytes(updateState.totalBytes)}",
                            style = MonoLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    InstrumentButton(
                        text = stringResource(R.string.ota_cancel_button),
                        filled = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCancel
                    )
                }

                is AppUpdateState.ReadyToInstall -> {
                    Text(
                        text = stringResource(R.string.ota_ready, updateState.info.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = signalColor(0, isDark),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.ota_ready_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    InstrumentButton(
                        text = stringResource(R.string.ota_install_button),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onInstall(updateState.apkFilePath) }
                    )
                }

                is AppUpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = signalColor(2, isDark),
                        fontWeight = FontWeight.Medium
                    )
                    InstrumentButton(
                        text = if (updateState.info != null) {
                            stringResource(R.string.ota_retry_button)
                        } else {
                            stringResource(R.string.ota_check_button)
                        },
                        filled = updateState.info != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (updateState.info != null) onDownload() else onCheck() }
                    )
                }
            }
        }
    }
}

private fun formatReleaseNotesAnnotated(
    markdown: String,
    headingColor: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    val blocks = ReleaseNotesFormatter.parse(markdown)
    blocks.forEachIndexed { index, block ->
        if (index > 0) append(if (block.isHeading) "\n\n" else "\n")
        if (block.isHeading) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = headingColor)) {
                block.segments.forEach { append(it.text) }
            }
        } else {
            block.segments.forEach { seg ->
                when {
                    seg.bold -> withStyle(
                        SpanStyle(fontWeight = FontWeight.SemiBold, color = headingColor)
                    ) { append(seg.text) }
                    seg.code -> withStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace)
                    ) { append(seg.text) }
                    else -> append(seg.text)
                }
            }
        }
    }
}

private fun formatMegabytes(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
