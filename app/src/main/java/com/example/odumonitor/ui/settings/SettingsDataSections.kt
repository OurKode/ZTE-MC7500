package com.example.odumonitor.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.NotificationConfig
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.ui.common.DiagnosticsFormatter
import com.example.odumonitor.ui.common.formatBytes
import com.example.odumonitor.ui.common.formatCount
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentToggle
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabelText
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer

@Composable
internal fun NotificationsSection(
    notifConfig: NotificationConfig,
    onNotificationConfigChanged: (NotificationConfig) -> Unit
) {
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
}

@Composable
internal fun StorageSection(
    isDark: Boolean,
    historyRetention: HistoryRetention,
    saveHistoryToStorage: Boolean,
    storageStats: StorageStats,
    onHistoryRetentionChanged: (HistoryRetention) -> Unit,
    onSaveHistoryToStorageChanged: (Boolean) -> Unit,
    onRequestClearHistory: () -> Unit
) {
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_storage_title),
                description = stringResource(R.string.settings_storage_desc)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Switch) {
                        onSaveHistoryToStorageChanged(!saveHistoryToStorage)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_save_history_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (saveHistoryToStorage) {
                                R.string.settings_save_history_on_desc
                            } else {
                                R.string.settings_save_history_off_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InstrumentToggle(
                    checked = saveHistoryToStorage,
                    onCheckedChange = onSaveHistoryToStorageChanged
                )
            }

            InstrumentDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlateLabelText(stringResource(R.string.settings_retention_title).uppercase())
                Text(
                    text = stringResource(
                        if (saveHistoryToStorage) {
                            R.string.settings_retention_desc
                        } else {
                            R.string.settings_retention_paused_desc
                        }
                    ),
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
                            enabled = saveHistoryToStorage,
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
                    imageVector = ImageVector.vectorResource(R.drawable.ic_delete_outline),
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
}

@Composable
internal fun DiagnosticsSection(
    signalState: OduSignalState,
    supportedBands: RouterBandCapabilities,
    storageStats: StorageStats
) {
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
}
