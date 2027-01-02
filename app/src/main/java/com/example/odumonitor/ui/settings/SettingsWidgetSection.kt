package com.example.odumonitor.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.PlateLabelText

@Composable
internal fun WidgetSection(
    config: WidgetConfig,
    signalState: OduSignalState,
    onConfigChanged: (WidgetConfig) -> Unit
) {
    var previewDetailed by rememberSaveable { mutableStateOf(true) }
    val detailedBadge = stringResource(R.string.settings_widget_scope_detailed)

    WidgetPreviewCard(
        config = config,
        signalState = signalState,
        showDetailed = previewDetailed,
        onSelectDetailed = { previewDetailed = it }
    )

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
                    scopeTag = detailedBadge,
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
                    scopeTag = detailedBadge,
                    checked = config.showTrafficGateway,
                    onCheckedChange = { onConfigChanged(config.copy(showTrafficGateway = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_packets),
                    scopeTag = detailedBadge,
                    checked = config.showPacketIntegrity,
                    onCheckedChange = { onConfigChanged(config.copy(showPacketIntegrity = it)) }
                )
                SettingsToggleRow(
                    label = stringResource(R.string.settings_widget_show_timestamp),
                    scopeTag = detailedBadge,
                    checked = config.showTimestamp,
                    onCheckedChange = { onConfigChanged(config.copy(showTimestamp = it)) }
                )
            }
        }
    }
}
