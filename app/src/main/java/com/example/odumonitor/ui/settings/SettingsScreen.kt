package com.example.odumonitor.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.ui.common.formatBytes
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentGroupHeader
import com.example.odumonitor.ui.theme.InstrumentMenuRow
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentSubPageHeader
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.RetroMotion
import com.example.odumonitor.ui.theme.signalColor

enum class SettingsSection {
    HUB,
    ROUTER,
    DISPLAY,
    WIDGET,
    NOTIFICATIONS,
    STORAGE,
    DIAGNOSTICS,
    UPDATE
}

@Composable
fun SettingsScreen(
    horizontalPad: Dp,
    config: WidgetConfig,
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    routerCreds: RouterCredentials,
    notifConfig: NotificationConfig,
    historyRetention: HistoryRetention = HistoryRetention.TWENTY_FOUR_HOURS,
    saveHistoryToStorage: Boolean = true,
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
    onSaveHistoryToStorageChanged: (Boolean) -> Unit = {},
    onClearHistory: () -> Unit = {},
    appUpdateState: AppUpdateState = AppUpdateState.Idle,
    onCheckForAppUpdate: () -> Unit = {},
    onDownloadAppUpdate: () -> Unit = {},
    onCancelAppUpdate: () -> Unit = {},
    onInstallAppUpdate: (String) -> Unit = {},
    showUpdateDialog: Boolean = false,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateDialog: () -> Unit = {},
    onCustomizeMonitor: () -> Unit = {},
    activeMonitorPreset: MonitorPreset = MonitorPreset.DAILY,
    canSelectCustomPreset: Boolean = false,
    onSelectMonitorPreset: (MonitorPreset) -> Unit = {},
    selectedSection: SettingsSection? = null,
    onSelectSection: ((SettingsSection) -> Unit)? = null
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val motion = LocalMotionScale.current

    var localSection by rememberSaveable { mutableStateOf(SettingsSection.HUB) }
    val activeSection = selectedSection ?: localSection
    val setSection: (SettingsSection) -> Unit = { next ->
        localSection = next
        onSelectSection?.invoke(next)
    }

    BackHandler(enabled = activeSection != SettingsSection.HUB) {
        setSection(SettingsSection.HUB)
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
        AppUpdateDialog(
            updateState = appUpdateState,
            onDownload = onDownloadAppUpdate,
            onDismiss = onDismissUpdateDialog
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
            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    fadeIn(RetroMotion.enter(motion)).togetherWith(fadeOut(RetroMotion.exit(motion)))
                },
                label = "settings-section",
                modifier = Modifier.weight(1f)
            ) { section ->
                Column(modifier = Modifier.fillMaxSize()) {
                    if (section != SettingsSection.HUB) {
                        val titleRes = when (section) {
                            SettingsSection.ROUTER -> R.string.settings_tab_router
                            SettingsSection.DISPLAY -> R.string.settings_tab_display
                            SettingsSection.WIDGET -> R.string.settings_tab_widget
                            SettingsSection.NOTIFICATIONS -> R.string.settings_menu_notifications
                            SettingsSection.STORAGE -> R.string.settings_menu_storage
                            SettingsSection.DIAGNOSTICS -> R.string.settings_menu_diagnostics
                            SettingsSection.UPDATE -> R.string.settings_menu_update
                            SettingsSection.HUB -> R.string.settings_title
                        }
                        InstrumentSubPageHeader(
                            title = stringResource(titleRes),
                            onBack = { setSection(SettingsSection.HUB) }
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
                            SettingsSection.HUB -> {
                                SettingsHubContent(
                                    isDark = isDark,
                                    isRouterLoggedIn = isRouterLoggedIn,
                                    notifConfig = notifConfig,
                                    widgetConfig = config,
                                    storageStats = storageStats,
                                    appUpdateState = appUpdateState,
                                    onOpenSection = setSection
                                )
                            }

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
                                    onAppearanceConfigChanged = onAppearanceConfigChanged,
                                    activeMonitorPreset = activeMonitorPreset,
                                    canSelectCustomPreset = canSelectCustomPreset,
                                    onSelectMonitorPreset = onSelectMonitorPreset,
                                    onCustomizeMonitor = onCustomizeMonitor
                                )
                            }

                            SettingsSection.WIDGET -> {
                                WidgetSection(
                                    config = config,
                                    signalState = signalState,
                                    onConfigChanged = onConfigChanged
                                )
                            }

                            SettingsSection.NOTIFICATIONS -> {
                                NotificationsSection(
                                    notifConfig = notifConfig,
                                    onNotificationConfigChanged = onNotificationConfigChanged
                                )
                            }

                            SettingsSection.STORAGE -> {
                                StorageSection(
                                    isDark = isDark,
                                    historyRetention = historyRetention,
                                    saveHistoryToStorage = saveHistoryToStorage,
                                    storageStats = storageStats,
                                    onHistoryRetentionChanged = onHistoryRetentionChanged,
                                    onSaveHistoryToStorageChanged = onSaveHistoryToStorageChanged,
                                    onRequestClearHistory = { confirmClearHistory = true }
                                )
                            }

                            SettingsSection.DIAGNOSTICS -> {
                                DiagnosticsSection(
                                    signalState = signalState,
                                    supportedBands = supportedBands,
                                    storageStats = storageStats
                                )
                            }

                            SettingsSection.UPDATE -> {
                                AppUpdateCard(
                                    isDark = isDark,
                                    updateState = appUpdateState,
                                    onCheck = onCheckForAppUpdate,
                                    onOpenDetails = onOpenUpdateDialog,
                                    onDownload = onDownloadAppUpdate,
                                    onCancel = onCancelAppUpdate,
                                    onInstall = onInstallAppUpdate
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

@Composable
private fun SettingsHubContent(
    isDark: Boolean,
    isRouterLoggedIn: Boolean,
    notifConfig: NotificationConfig,
    widgetConfig: WidgetConfig,
    storageStats: StorageStats,
    appUpdateState: AppUpdateState,
    onOpenSection: (SettingsSection) -> Unit
) {
    val authText = if (isRouterLoggedIn) {
        stringResource(R.string.settings_badge_admin)
    } else {
        stringResource(R.string.traffic_state_guest)
    }
    val hasUpdate = appUpdateState is AppUpdateState.Available || appUpdateState is AppUpdateState.ReadyToInstall
    val updateValue = if (hasUpdate) {
        stringResource(R.string.settings_badge_update)
    } else {
        "v${BuildConfig.VERSION_NAME}"
    }
    val onText = stringResource(R.string.settings_state_on)
    val offText = stringResource(R.string.settings_state_off)

    InstrumentGroupHeader(stringResource(R.string.settings_group_access))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        InstrumentMenuRow(
            title = stringResource(R.string.settings_tab_router),
            subtitle = stringResource(R.string.settings_router_credentials_title),
            value = authText,
            statusLevel = if (isRouterLoggedIn) 0 else null,
            valueColor = if (isRouterLoggedIn) signalColor(0, isDark) else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = { onOpenSection(SettingsSection.ROUTER) }
        )
    }

    Spacer(Modifier.height(4.dp))
    InstrumentGroupHeader(stringResource(R.string.settings_group_experience))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column {
            InstrumentMenuRow(
                title = stringResource(R.string.settings_tab_display),
                onClick = { onOpenSection(SettingsSection.DISPLAY) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            val intervalLabel = when (widgetConfig.updateIntervalMinutes) {
                15 -> stringResource(R.string.settings_interval_15)
                30 -> stringResource(R.string.settings_interval_30)
                60 -> stringResource(R.string.settings_interval_60)
                180 -> stringResource(R.string.settings_interval_180)
                360 -> stringResource(R.string.settings_interval_360)
                else -> stringResource(R.string.settings_interval_manual)
            }
            InstrumentMenuRow(
                title = stringResource(R.string.settings_tab_widget),
                value = intervalLabel,
                onClick = { onOpenSection(SettingsSection.WIDGET) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.settings_menu_notifications),
                value = if (notifConfig.isServiceEnabled) onText else offText,
                statusLevel = if (notifConfig.isServiceEnabled) 0 else null,
                onClick = { onOpenSection(SettingsSection.NOTIFICATIONS) }
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    InstrumentGroupHeader(stringResource(R.string.settings_group_data))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column {
            InstrumentMenuRow(
                title = stringResource(R.string.settings_menu_storage),
                value = formatBytes(storageStats.sizeBytes),
                onClick = { onOpenSection(SettingsSection.STORAGE) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.settings_menu_diagnostics),
                onClick = { onOpenSection(SettingsSection.DIAGNOSTICS) }
            )
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.settings_menu_update),
                value = updateValue,
                valueColor = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onOpenSection(SettingsSection.UPDATE) }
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
            .padding(top = 8.dp, bottom = 8.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun SectionPlateHeader(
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
internal fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    scopeTag: String? = null,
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                }
            )
            if (!scopeTag.isNullOrBlank()) {
                Text(
                    text = scopeTag.uppercase(),
                    style = MonoLabel,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        InstrumentToggle(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}
