package com.example.odumonitor.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.update.AppUpdateState
import com.example.odumonitor.data.update.ReleaseNotesFormatter
import com.example.odumonitor.ui.theme.EditorialTitle
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.signalColor
import java.util.Locale

@Composable
internal fun AppUpdateDialog(
    updateState: AppUpdateState.Available,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.info
    val headingColor = MaterialTheme.colorScheme.onSurface
    val formattedNotes = remember(info.releaseNotes, headingColor) {
        formatReleaseNotesAnnotated(info.releaseNotes, headingColor)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                onClick = onDownload
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.ota_later_button))
            }
        }
    )
}

@Composable
internal fun AppUpdateCard(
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
    headingColor: Color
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
