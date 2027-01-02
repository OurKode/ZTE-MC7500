package com.example.odumonitor.ui.odu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedInk
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowInk
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.signalColor

@Composable
internal fun OduConfirmationDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                onClick = onConfirm
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

@Composable
internal fun OduSuccessDialog(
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
internal fun OduErrorDialog(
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
internal fun OduWarningPlate(title: String, body: String) {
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
internal fun OduAccessGate(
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
internal fun OduStatusBanner(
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
