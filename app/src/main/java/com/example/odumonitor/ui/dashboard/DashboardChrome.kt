package com.example.odumonitor.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.DashboardNavTab
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleGreenInk
import com.example.odumonitor.ui.theme.SignalLed
import com.example.odumonitor.ui.theme.UnitLabel
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.util.FrequencyConverter

@Composable
internal fun DashboardTopBar(
    activeTab: DashboardNavTab,
    signal: OduSignalState,
    routerHost: String,
    pollingIntervalMs: Long,
    onPollingIntervalSelected: (Long) -> Unit,
    hasPendingUpdate: Boolean,
    isRouterLoggedIn: Boolean,
    isConnected: Boolean,
    isRefreshing: Boolean,
    isEditingMonitor: Boolean = false,
    onToggleEditMonitor: () -> Unit = {},
    onRefresh: () -> Unit,
    horizontalPad: Dp
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val level = if (isConnected) 0 else 2
    val nextInterval = when (pollingIntervalMs) {
        1000L -> 3000L
        3000L -> 5000L
        else -> 1000L
    }
    val intervalLabel = "${pollingIntervalMs / 1000}s"
    val guestTag = stringResource(R.string.traffic_state_guest)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = horizontalPad, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (activeTab) {
                DashboardNavTab.MONITOR -> {
                    SignalLed(level = level, size = 7.dp)
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isConnected) signal.provider else "ZTE MC7500",
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isConnected) {
                                val base = "${signal.connectionType} \u00B7 ${signal.signalBar}/5"
                                if (isRouterLoggedIn) base else "$base \u00B7 $guestTag"
                            } else {
                                routerHost
                            },
                            style = MonoLabel,
                            color = if (isConnected) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                signalColor(2, night)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DashboardNavTab.RADIO -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.radio_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            Text(
                                text = if (isRouterLoggedIn) {
                                    FrequencyConverter.formatBearerModeName(signal.netSelect)
                                } else {
                                    guestTag
                                },
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                DashboardNavTab.ODU -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.odu_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            val sub = when {
                                !isRouterLoggedIn -> guestTag
                                signal.deviceUptimeSeconds != null ->
                                    "${stringResource(R.string.metric_uptime)} ${FrequencyConverter.formatUptime(signal.deviceUptimeSeconds)}"
                                else -> stringResource(R.string.settings_badge_admin)
                            }
                            Text(
                                text = sub,
                                style = MonoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                DashboardNavTab.SETTINGS -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = EditorialTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        when {
                            hasPendingUpdate -> Text(
                                text = stringResource(R.string.settings_badge_update),
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            isRouterLoggedIn -> Text(
                                text = stringResource(R.string.settings_badge_admin),
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = if (!night) PaleGreenInk else signalColor(0, night)
                            )
                            isConnected -> Text(
                                text = guestTag,
                                style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (activeTab == DashboardNavTab.MONITOR) {
                IconButton(
                    onClick = onToggleEditMonitor,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isEditingMonitor) Icons.Default.Check else ImageVector.vectorResource(R.drawable.ic_tune),
                        contentDescription = stringResource(
                            if (isEditingMonitor) R.string.monitor_edit_done else R.string.monitor_edit_action
                        ),
                        tint = if (isEditingMonitor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (activeTab == DashboardNavTab.MONITOR && isConnected && !isEditingMonitor) {
                val intervalShape = RoundedCornerShape(8.dp)
                Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(intervalShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, intervalShape)
                        .clickable { onPollingIntervalSelected(nextInterval) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = intervalLabel,
                        style = MonoLabel.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            if (activeTab != DashboardNavTab.SETTINGS) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.size(44.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        InstrumentDivider()
    }
}

@Composable
internal fun BottomNavigationBar(
    activeTab: DashboardNavTab,
    monitorLabel: String,
    radioLabel: String,
    oduLabel: String,
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val selectedText = MaterialTheme.colorScheme.primary
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = selectedText,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val items = listOf(
        Triple(DashboardNavTab.MONITOR, ImageVector.vectorResource(R.drawable.ic_signal_cellular_alt), monitorLabel),
        Triple(DashboardNavTab.RADIO, ImageVector.vectorResource(R.drawable.ic_settings_input_antenna), radioLabel),
        Triple(DashboardNavTab.ODU, ImageVector.vectorResource(R.drawable.ic_router), oduLabel),
        Triple(DashboardNavTab.SETTINGS, ImageVector.vectorResource(R.drawable.ic_tune), settingsLabel)
    )

    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        InstrumentDivider()
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = activeTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.ordinal) },
                    icon = { Icon(imageVector = icon, contentDescription = null) },
                    label = {
                        Text(
                            text = label,
                            style = UnitLabel.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors
                )
            }
        }
    }
}

@Composable
internal fun SideNavigationRail(
    activeTab: DashboardNavTab,
    monitorLabel: String,
    radioLabel: String,
    oduLabel: String,
    settingsLabel: String,
    onSelectTab: (Int) -> Unit
) {
    val selectedText = MaterialTheme.colorScheme.primary
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = selectedText,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val items = listOf(
        Triple(DashboardNavTab.MONITOR, ImageVector.vectorResource(R.drawable.ic_signal_cellular_alt), monitorLabel),
        Triple(DashboardNavTab.RADIO, ImageVector.vectorResource(R.drawable.ic_settings_input_antenna), radioLabel),
        Triple(DashboardNavTab.ODU, ImageVector.vectorResource(R.drawable.ic_router), oduLabel),
        Triple(DashboardNavTab.SETTINGS, ImageVector.vectorResource(R.drawable.ic_tune), settingsLabel)
    )

    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(Modifier.height(16.dp))
        items.forEach { (tab, icon, label) ->
            val selected = activeTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab.ordinal) },
                icon = { Icon(imageVector = icon, contentDescription = null) },
                label = {
                    Text(
                        text = label,
                        style = UnitLabel.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
