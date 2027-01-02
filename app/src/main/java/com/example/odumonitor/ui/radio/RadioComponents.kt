package com.example.odumonitor.ui.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleGreenInk
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedInk
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowInk
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.SignalLed
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer
import com.example.odumonitor.util.FrequencyConverter

@Composable
internal fun RadioConfirmationDialog(
    prompt: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val warnInk = signalColor(1, night)
    val warnBg = signalContainer(1, night)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.radio_confirm_title),
                style = EditorialTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(warnBg)
                        .border(1.dp, warnInk.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.radio_confirm_restart_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = warnInk
                    )
                }
            }
        },
        confirmButton = {
            InstrumentButton(
                text = stringResource(R.string.radio_apply),
                onClick = onConfirm
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.radio_cancel))
            }
        }
    )
}

@Composable
internal fun RadioSuccessDialog(
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            InstrumentButton(
                text = stringResource(R.string.radio_ok),
                onClick = onDismiss
            )
        }
    )
}

@Composable
internal fun RadioErrorDialog(
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            InstrumentButton(
                text = stringResource(R.string.radio_ok),
                onClick = onDismiss
            )
        }
    )
}

@Composable
internal fun CommandBanner(
    message: String,
    executing: Boolean,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val bgColor = when {
        executing -> MaterialTheme.colorScheme.primaryContainer
        isError -> signalContainer(2, night)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = if (isError) {
        signalColor(2, night).copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.outline
    }
    InstrumentPlate(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        borderColor = borderColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (executing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                SignalLed(level = if (isError) 2 else 0, size = 6.dp)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!executing) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.radio_close_message),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun AccessGate(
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
    val bodyColor = if (isConnected) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        titleColor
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
                    imageVector = if (isConnected) Icons.Default.Lock else ImageVector.vectorResource(R.drawable.ic_wifi_off),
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
                    if (isConnected) R.string.radio_admin_required_body
                    else R.string.radio_odu_disconnected_body
                ),
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor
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
internal fun Disclaimer() {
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
            Text(
                text = stringResource(R.string.radio_disclaimer_title),
                style = MaterialTheme.typography.labelLarge,
                color = ink
            )
            Text(
                text = stringResource(R.string.radio_disclaimer_body),
                style = MaterialTheme.typography.bodySmall,
                color = ink
            )
        }
    }
}

@Composable
internal fun StateSummary(
    signalState: OduSignalState,
    supported4gBands: List<Int> = FrequencyConverter.SUPPORTED_4G_BANDS,
    supported5gBands: List<String> = FrequencyConverter.FULL_5G_BANDS
) {
    RadioCard(
        title = stringResource(R.string.radio_state_title),
        subtitle = stringResource(R.string.radio_state_subtitle)
    ) {
        SummaryRow(
            label = stringResource(R.string.radio_state_network),
            value = FrequencyConverter.formatBearerModeName(signalState.netSelect)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_4g_lock),
            value = fourGLockLabel(signalState, supported4gBands)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_5g_lock),
            value = fiveGLockLabel(signalState, supported5gBands)
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_4g_cell),
            value = if (is4gCellLocked(signalState)) {
                signalState.lockLteCell.orEmpty()
            } else {
                stringResource(R.string.radio_cell_free)
            }
        )
        InstrumentDivider()
        SummaryRow(
            label = stringResource(R.string.radio_state_5g_cell),
            value = if (is5gCellLocked(signalState)) {
                signalState.lockNrCell.orEmpty()
            } else {
                stringResource(R.string.radio_cell_free)
            }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MonoLabel.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.1f),
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun RadioCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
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
                    text = title,
                    style = EditorialTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
internal fun MicroLabel(text: String) {
    Text(
        text = text,
        style = PlateLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun BandRemovableChip(
    label: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    val fill = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    }
    val fg = if (enabled) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onRemove),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 60.dp)
                .height(34.dp)
                .clip(shape)
                .background(fill, shape)
                .border(
                    1.dp,
                    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    shape
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
            if (enabled) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
internal fun StateTag(text: String, level: Int?) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val foreground = when {
        level == 0 && !night -> PaleGreenInk
        level == 1 && !night -> PaleYellowInk
        level == 2 && !night -> PaleRedInk
        level != null -> signalColor(level, night)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (level != null) {
            SignalLed(level = level, size = 6.dp)
        }
        Text(
            text = text,
            style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
            color = foreground,
            maxLines = 1
        )
    }
}

@Composable
internal fun fourGLockLabel(
    signalState: OduSignalState,
    supportedBands: List<Int> = FrequencyConverter.SUPPORTED_4G_BANDS
): String {
    val bands = FrequencyConverter.parse4gActiveBands(signalState.lteBandLock)
        ?: return stringResource(R.string.radio_state_not_reported)
    val target = supportedBands.ifEmpty { FrequencyConverter.SUPPORTED_4G_BANDS }
    return when {
        bands.isEmpty() -> stringResource(R.string.radio_all_bands_auto)
        bands.containsAll(target) -> stringResource(R.string.radio_all_bands_auto)
        else -> bands.joinToString(", ") { "B$it" }
    }
}

@Composable
internal fun fiveGLockLabel(
    signalState: OduSignalState,
    supportedBands: List<String> = FrequencyConverter.FULL_5G_BANDS
): String {
    val raw = signalState.nrBandLock ?: return stringResource(R.string.radio_state_not_reported)
    val bands = FrequencyConverter.parse5gActiveBands(raw)
    val target = supportedBands.ifEmpty { FrequencyConverter.FULL_5G_BANDS }
    return if (bands.isEmpty() || bands.containsAll(target)) {
        stringResource(R.string.radio_all_bands_auto)
    } else {
        bands.joinToString(", ") { "n$it" }
    }
}
