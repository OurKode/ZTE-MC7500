package com.example.odumonitor.ui.settings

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.ui.theme.EditorialDisplay
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabelText
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    horizontalPad: Dp,
    config: WidgetConfig,
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    routerCreds: RouterCredentials,
    notifConfig: NotificationConfig,
    historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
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
    onClearHistory: () -> Unit = {}
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL

    var hostInput by remember(routerCreds) { mutableStateOf(routerCreds.host) }
    var usernameInput by remember(routerCreds) { mutableStateOf(routerCreds.username) }
    var passwordInput by remember(routerCreds) { mutableStateOf(routerCreds.password) }
    var isLoginEnabled by remember(routerCreds) { mutableStateOf(routerCreds.isLoginEnabled) }
    var showPassword by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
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

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = horizontalPad, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = EditorialDisplay,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. Router access
            InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_router_credentials_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_router_credentials_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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
                                modifier = Modifier.size(44.dp)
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
                            val newCreds = RouterCredentials(
                                host = hostInput,
                                username = usernameInput,
                                password = passwordInput,
                                isLoginEnabled = true
                            )
                            onTestLogin(newCreds)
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

                    InstrumentDivider()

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

            // 2. Appearance & theme
            InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_appearance_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_appearance_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    }

                    InstrumentDivider()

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
                            onCheckedChange = { onAppearanceConfigChanged(appearanceConfig.copy(showCarrierAggregationCard = it)) }
                        )
                    }
                }
            }

            // 3. Home screen widget
            InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_widget_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_widget_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                            label = stringResource(R.string.settings_widget_show_pci),
                            checked = config.showPciTower,
                            onCheckedChange = { onConfigChanged(config.copy(showPciTower = it)) }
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
                            label = stringResource(R.string.settings_widget_show_timestamp),
                            checked = config.showTimestamp,
                            onCheckedChange = { onConfigChanged(config.copy(showTimestamp = it)) }
                        )
                        SettingsToggleRow(
                            label = stringResource(R.string.settings_widget_show_packets),
                            checked = config.showPacketIntegrity,
                            onCheckedChange = { onConfigChanged(config.copy(showPacketIntegrity = it)) }
                        )
                        SettingsToggleRow(
                            label = stringResource(R.string.settings_widget_show_traffic),
                            checked = config.showTrafficGateway,
                            onCheckedChange = { onConfigChanged(config.copy(showTrafficGateway = it)) }
                        )
                    }

                    InstrumentDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlateLabelText(stringResource(R.string.settings_sync_interval_title).uppercase())
                        val intervals = listOf(
                            15 to stringResource(R.string.settings_interval_15),
                            30 to stringResource(R.string.settings_interval_30),
                            60 to stringResource(R.string.settings_interval_60),
                            180 to stringResource(R.string.settings_interval_180),
                            360 to stringResource(R.string.settings_interval_360),
                            -1 to stringResource(R.string.settings_interval_manual)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            intervals.forEach { (minutes, label) ->
                                InstrumentChip(
                                    selected = config.updateIntervalMinutes == minutes,
                                    onClick = { onConfigChanged(config.copy(updateIntervalMinutes = minutes)) },
                                    label = label
                                )
                            }
                        }
                    }
                }
            }

            // 4. Notifications & chart history
            InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_notifications_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_notifications_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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

                    InstrumentDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlateLabelText(stringResource(R.string.settings_retention_title).uppercase())
                        Text(
                            text = stringResource(R.string.settings_retention_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryRetention.entries.forEach { retentionOption ->
                                val label = when (retentionOption) {
                                    HistoryRetention.TWENTY_FOUR_HOURS -> stringResource(R.string.settings_retention_24h)
                                    HistoryRetention.ONE_WEEK -> stringResource(R.string.settings_retention_week)
                                    HistoryRetention.ONE_MONTH -> stringResource(R.string.settings_retention_month)
                                    HistoryRetention.ONE_YEAR -> stringResource(R.string.settings_retention_year)
                                    HistoryRetention.MANUAL -> stringResource(R.string.settings_retention_manual)
                                }
                                InstrumentChip(
                                    selected = historyRetention == retentionOption,
                                    onClick = { onHistoryRetentionChanged(retentionOption) },
                                    label = label
                                )
                            }
                        }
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
                            .clickable { confirmClearHistory = true }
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

            Text(
                text = stringResource(
                    R.string.settings_footer_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                ),
                style = MonoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp, bottom = 12.dp)
            )
        }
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
