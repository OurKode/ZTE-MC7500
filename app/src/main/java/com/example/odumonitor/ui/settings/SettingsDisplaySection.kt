package com.example.odumonitor.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.AccentPalette
import com.example.odumonitor.data.local.AppLanguage
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.DisplayDensity
import com.example.odumonitor.data.local.MonitorPreset
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.ui.theme.AmberAccentDark
import com.example.odumonitor.ui.theme.AmberAccentLight
import com.example.odumonitor.ui.theme.CharcoalAccent
import com.example.odumonitor.ui.theme.CreamAccent
import com.example.odumonitor.ui.theme.EmeraldAccentDark
import com.example.odumonitor.ui.theme.EmeraldAccentLight
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentGroupHeader
import com.example.odumonitor.ui.theme.InstrumentMenuRow
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.PlateLabelText
import com.example.odumonitor.ui.theme.SlateAccentDark
import com.example.odumonitor.ui.theme.SlateAccentLight

@Composable
internal fun DisplaySection(
    appearanceConfig: AppearanceConfig,
    onAppearanceConfigChanged: (AppearanceConfig) -> Unit,
    activeMonitorPreset: MonitorPreset,
    canSelectCustomPreset: Boolean,
    onSelectMonitorPreset: (MonitorPreset) -> Unit,
    onCustomizeMonitor: () -> Unit
) {
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL

    InstrumentGroupHeader(stringResource(R.string.settings_appearance_title))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlateLabelText(stringResource(R.string.settings_skin_label).uppercase())
                val skins = listOf(
                    RetroSkin.SYSTEM to stringResource(R.string.settings_skin_system),
                    RetroSkin.CREAM to stringResource(R.string.settings_skin_cream),
                    RetroSkin.CHARCOAL to stringResource(R.string.settings_skin_charcoal),
                    RetroSkin.OLED to stringResource(R.string.settings_skin_oled)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    skins.chunked(2).forEach { rowSkins ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSkins.forEach { (skin, label) ->
                                InstrumentChip(
                                    selected = appearanceConfig.skin == skin,
                                    onClick = { onAppearanceConfigChanged(appearanceConfig.copy(skin = skin)) },
                                    label = label,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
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

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlateLabelText(stringResource(R.string.settings_accent_label).uppercase())
                val accents = buildList {
                    add(Triple(AccentPalette.OCEAN, stringResource(R.string.settings_accent_ocean), if (isDark) CharcoalAccent else CreamAccent))
                    add(Triple(AccentPalette.EMERALD, stringResource(R.string.settings_accent_emerald), if (isDark) EmeraldAccentDark else EmeraldAccentLight))
                    add(Triple(AccentPalette.AMBER, stringResource(R.string.settings_accent_amber), if (isDark) AmberAccentDark else AmberAccentLight))
                    add(Triple(AccentPalette.SLATE, stringResource(R.string.settings_accent_slate), if (isDark) SlateAccentDark else SlateAccentLight))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(Triple(AccentPalette.DYNAMIC, stringResource(R.string.settings_accent_dynamic), MaterialTheme.colorScheme.tertiary))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    accents.forEach { (palette, label, swatchColor) ->
                        val selected = appearanceConfig.accentPalette == palette
                        val isDynamic = palette == AccentPalette.DYNAMIC
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onAppearanceConfigChanged(appearanceConfig.copy(accentPalette = palette))
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                                    .background(
                                        color = if (isDynamic) MaterialTheme.colorScheme.surfaceContainerHigh else swatchColor,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    selected -> Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (isDynamic) MaterialTheme.colorScheme.onSurface else if (isDark) Color(0xFF0B1120) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    isDynamic -> Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ic_palette),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (appearanceConfig.accentPalette == AccentPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        text = stringResource(R.string.settings_accent_dynamic_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    InstrumentGroupHeader(stringResource(R.string.settings_density_label))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val densities = listOf(
                    DisplayDensity.COMPACT to stringResource(R.string.settings_density_compact),
                    DisplayDensity.NORMAL to stringResource(R.string.settings_density_normal),
                    DisplayDensity.LARGE to stringResource(R.string.settings_density_large)
                )
                densities.forEach { (density, label) ->
                    InstrumentChip(
                        selected = appearanceConfig.displayDensity == density,
                        onClick = { onAppearanceConfigChanged(appearanceConfig.copy(displayDensity = density)) },
                        label = label,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            InstrumentDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    }

    InstrumentGroupHeader(stringResource(R.string.monitor_preset_title))
    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        var presetMenuExpanded by remember { mutableStateOf(false) }
        val activePresetLabel = stringResource(
            when (activeMonitorPreset) {
                MonitorPreset.COMPACT -> R.string.monitor_preset_compact
                MonitorPreset.DAILY -> R.string.monitor_preset_daily
                MonitorPreset.ANTENNA_ALIGN -> R.string.monitor_preset_antenna
                MonitorPreset.DIAGNOSTIC -> R.string.monitor_preset_diagnostic
                MonitorPreset.CUSTOM -> R.string.monitor_preset_custom
            }
        )
        val presets = buildList {
            add(MonitorPreset.COMPACT to stringResource(R.string.monitor_preset_compact))
            add(MonitorPreset.DAILY to stringResource(R.string.monitor_preset_daily))
            add(MonitorPreset.ANTENNA_ALIGN to stringResource(R.string.monitor_preset_antenna))
            add(MonitorPreset.DIAGNOSTIC to stringResource(R.string.monitor_preset_diagnostic))
            if (canSelectCustomPreset) {
                add(MonitorPreset.CUSTOM to stringResource(R.string.monitor_preset_custom))
            }
        }
        Column {
            Box {
                InstrumentMenuRow(
                    title = stringResource(R.string.monitor_preset_title),
                    value = activePresetLabel,
                    onClick = { presetMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = presetMenuExpanded,
                    onDismissRequest = { presetMenuExpanded = false }
                ) {
                    presets.forEach { (preset, label) ->
                        val selected = activeMonitorPreset == preset
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                presetMenuExpanded = false
                                onSelectMonitorPreset(preset)
                            }
                        )
                    }
                }
            }
            InstrumentDivider(Modifier.padding(horizontal = 16.dp))
            InstrumentMenuRow(
                title = stringResource(R.string.settings_customize_monitor_btn),
                onClick = onCustomizeMonitor
            )
        }
    }
}
