package com.example.odumonitor.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.theme.CharcoalAccent
import com.example.odumonitor.ui.theme.CharcoalAccentContainer
import com.example.odumonitor.ui.theme.CharcoalHairline
import com.example.odumonitor.ui.theme.CharcoalInk
import com.example.odumonitor.ui.theme.CharcoalInk2
import com.example.odumonitor.ui.theme.CharcoalInset
import com.example.odumonitor.ui.theme.CharcoalPlate
import com.example.odumonitor.ui.theme.CharcoalShell
import com.example.odumonitor.ui.theme.CreamAccent
import com.example.odumonitor.ui.theme.CreamAccentContainer
import com.example.odumonitor.ui.theme.CreamHairline
import com.example.odumonitor.ui.theme.CreamInk
import com.example.odumonitor.ui.theme.CreamInk2
import com.example.odumonitor.ui.theme.CreamInset
import com.example.odumonitor.ui.theme.CreamPlate
import com.example.odumonitor.ui.theme.CreamShell
import com.example.odumonitor.ui.theme.InstrumentChip
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.LocalRetroSkin
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PaleGreen
import com.example.odumonitor.ui.theme.PaleGreenNight
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.SignalExcellent
import com.example.odumonitor.ui.theme.SignalExcellentLight
import com.example.odumonitor.ui.theme.SignalFair
import com.example.odumonitor.ui.theme.SignalFairLight
import com.example.odumonitor.ui.theme.SignalPoor
import com.example.odumonitor.ui.theme.SignalPoorLight
import com.example.odumonitor.widget.WidgetPacketText
import com.example.odumonitor.widget.WidgetSectionText
import com.example.odumonitor.widget.WidgetText
import com.example.odumonitor.widget.WidgetTrafficText
import com.example.odumonitor.widget.widgetText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PREVIEW_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

private data class PreviewPalette(
    val shell: Color,
    val plate: Color,
    val inset: Color,
    val ink: Color,
    val ink2: Color,
    val hairline: Color,
    val accent: Color,
    val accentContainer: Color,
    val good: Color,
    val goodBg: Color,
    val fair: Color,
    val fairBg: Color,
    val bad: Color,
    val badBg: Color
) {
    fun signalInk(level: Int): Color = when (level) {
        0 -> good
        1 -> fair
        else -> bad
    }

    fun signalBg(level: Int): Color = when (level) {
        0 -> goodBg
        1 -> fairBg
        else -> badBg
    }
}

private fun previewPalette(isDark: Boolean): PreviewPalette = if (isDark) {
    PreviewPalette(
        shell = CharcoalShell,
        plate = CharcoalPlate,
        inset = CharcoalInset,
        ink = CharcoalInk,
        ink2 = CharcoalInk2,
        hairline = CharcoalHairline,
        accent = CharcoalAccent,
        accentContainer = CharcoalAccentContainer,
        good = SignalExcellent,
        goodBg = PaleGreenNight,
        fair = SignalFair,
        fairBg = PaleYellowNight,
        bad = SignalPoor,
        badBg = PaleRedNight
    )
} else {
    PreviewPalette(
        shell = CreamShell,
        plate = CreamPlate,
        inset = CreamInset,
        ink = CreamInk,
        ink2 = CreamInk2,
        hairline = CreamHairline,
        accent = CreamAccent,
        accentContainer = CreamAccentContainer,
        good = SignalExcellentLight,
        goodBg = PaleGreen,
        fair = SignalFairLight,
        fairBg = PaleYellow,
        bad = SignalPoorLight,
        badBg = PaleRed
    )
}

/** Mirrors OduCompactWidget and OduDetailedWidget using live signalState via widgetText(). */
@Composable
fun WidgetPreviewCard(
    config: WidgetConfig,
    signalState: OduSignalState,
    showDetailed: Boolean,
    onSelectDetailed: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val palette = remember(isDark) { previewPalette(isDark) }
    val text = remember(context, signalState, config, showDetailed) {
        widgetText(context, signalState, config, detailed = showDetailed)
    }
    val stateLabelRes = when {
        !signalState.isConnected -> R.string.settings_widget_preview_offline
        !signalState.isRouterLoggedIn -> R.string.settings_widget_preview_guest
        else -> R.string.settings_widget_preview_live
    }
    val stateColor = when {
        !signalState.isConnected -> palette.bad
        !signalState.isRouterLoggedIn -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> palette.good
    }

    InstrumentPlate(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_widget_preview_title),
                    style = PlateLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(stateLabelRes),
                    style = MonoLabel,
                    color = stateColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InstrumentChip(
                    selected = !showDetailed,
                    onClick = { onSelectDetailed(false) },
                    label = stringResource(R.string.settings_widget_preview_compact),
                    modifier = Modifier.weight(1f)
                )
                InstrumentChip(
                    selected = showDetailed,
                    onClick = { onSelectDetailed(true) },
                    label = stringResource(R.string.settings_widget_preview_detailed),
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showDetailed) {
                    DetailedWidgetPreview(
                        config = config,
                        signal = signalState,
                        widgetText = text,
                        palette = palette,
                        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
                    )
                } else {
                    CompactWidgetPreview(
                        signal = signalState,
                        widgetText = text,
                        palette = palette,
                        modifier = Modifier.width(210.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactWidgetPreview(
    signal: OduSignalState,
    widgetText: WidgetText,
    palette: PreviewPalette,
    modifier: Modifier = Modifier
) {
    val shellShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shellShape)
            .background(palette.shell, shellShape)
            .border(1.dp, palette.hairline, shellShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(if (signal.isConnected) palette.good else palette.bad, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = widgetText.status,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (signal.isConnected) palette.ink else palette.bad,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "\u21bb",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
        if (!signal.isConnected) {
            PreviewOfflineCard(
                headline = widgetText.offlineHeadline,
                detail = widgetText.offlineDetail,
                palette = palette
            )
        } else {
            widgetText.fiveG?.let { PreviewCompactSignalCard(it, isFiveG = true, palette = palette) }
            widgetText.fourG?.let { PreviewCompactSignalCard(it, isFiveG = false, palette = palette) }
        }
    }
}

@Composable
private fun PreviewOfflineCard(
    headline: String,
    detail: String,
    palette: PreviewPalette
) {
    val cardShape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.inset, cardShape)
            .border(1.dp, palette.hairline, cardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = headline,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = palette.bad,
            maxLines = 1
        )
        Text(
            text = detail,
            fontSize = 9.sp,
            color = palette.ink2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PreviewCompactSignalCard(
    section: WidgetSectionText,
    isFiveG: Boolean,
    palette: PreviewPalette
) {
    val cardShape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.plate, cardShape)
            .border(1.dp, palette.hairline, cardShape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = section.title,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink2
            )
            section.band?.let { band ->
                Spacer(Modifier.width(5.dp))
                PreviewPill(
                    text = band,
                    background = if (isFiveG) palette.accentContainer else palette.inset,
                    foreground = if (isFiveG) palette.accent else palette.ink2
                )
            }
            Spacer(Modifier.weight(1f))
            section.rsrpLevel?.let { level ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(palette.signalInk(level), CircleShape)
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = section.rsrpNumber,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink
            )
            Spacer(Modifier.width(3.dp))
            Text(text = section.rsrpUnit, fontSize = 9.sp, color = palette.ink2)
        }
        section.compactMeta?.let { meta ->
            Text(
                text = meta,
                fontSize = 9.sp,
                color = palette.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailedWidgetPreview(
    config: WidgetConfig,
    signal: OduSignalState,
    widgetText: WidgetText,
    palette: PreviewPalette,
    modifier: Modifier = Modifier
) {
    val shellShape = RoundedCornerShape(16.dp)
    val locale = Locale.getDefault()
    val zoneId = ZoneId.systemDefault()
    val timeText = remember(signal.lastUpdated, locale, zoneId) {
        PREVIEW_TIME_FORMATTER
            .withLocale(locale)
            .withZone(zoneId)
            .format(Instant.ofEpochMilli(signal.lastUpdated))
    }
    Column(
        modifier = modifier
            .clip(shellShape)
            .background(palette.shell, shellShape)
            .border(1.dp, palette.hairline, shellShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (config.showProviderStatus) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (signal.isConnected) palette.good else palette.bad, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = widgetText.status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (signal.isConnected) palette.ink else palette.bad,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (config.showTimestamp) {
                Text(text = timeText, fontSize = 10.sp, color = palette.ink2)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = "\u21bb",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))

        if (!signal.isConnected) {
            PreviewOfflineCard(
                headline = widgetText.offlineHeadline,
                detail = widgetText.offlineDetail,
                palette = palette
            )
        } else {
            if (widgetText.fiveG != null || widgetText.fourG != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    widgetText.fiveG?.let {
                        PreviewDetailedSignalCard(
                            section = it,
                            isFiveG = true,
                            palette = palette,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    widgetText.fourG?.let {
                        PreviewDetailedSignalCard(
                            section = it,
                            isFiveG = false,
                            palette = palette,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            if (widgetText.packets != null || widgetText.traffic != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    widgetText.packets?.let {
                        PreviewPacketCard(
                            packets = it,
                            palette = palette,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    widgetText.traffic?.let {
                        PreviewTrafficCard(
                            traffic = it,
                            palette = palette,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewDetailedSignalCard(
    section: WidgetSectionText,
    isFiveG: Boolean,
    palette: PreviewPalette,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.plate, shape)
            .border(1.dp, palette.hairline, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = section.title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink2
            )
            Spacer(Modifier.weight(1f))
            section.band?.let { band ->
                PreviewPill(
                    text = band,
                    background = if (isFiveG) palette.accentContainer else palette.inset,
                    foreground = if (isFiveG) palette.accent else palette.ink2
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = section.rsrpNumber,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink
            )
            Spacer(Modifier.width(3.dp))
            Text(text = section.rsrpUnit, fontSize = 10.sp, color = palette.ink2)
            Spacer(Modifier.weight(1f))
            section.rsrpLevel?.let { level ->
                Box(modifier = Modifier.size(7.dp).background(palette.signalInk(level), CircleShape))
            }
        }
        val qualityLine = listOfNotNull(
            section.snr?.removeSuffix(" dB"),
            section.rsrq?.removeSuffix(" dB")
        ).distinct().joinToString(" · ")
        if (qualityLine.isNotEmpty()) {
            Text(
                text = qualityLine,
                fontSize = 9.sp,
                color = palette.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        section.pci?.let { pci ->
            Text(text = pci, fontSize = 9.sp, color = palette.ink2, maxLines = 1)
        }
    }
}

@Composable
private fun PreviewPacketCard(
    packets: WidgetPacketText,
    palette: PreviewPalette,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val sev = packets.severity
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.plate, shape)
            .border(1.dp, palette.hairline, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = packets.title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink2
            )
            Spacer(Modifier.weight(1f))
            PreviewPill(
                text = packets.badge,
                background = if (sev != null) palette.signalBg(sev) else palette.inset,
                foreground = if (sev != null) palette.signalInk(sev) else palette.ink2
            )
        }
        Text(
            text = packets.lossValue,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = palette.ink
        )
        val summaryLine = if (packets.errorLine.isNotEmpty()) {
            "${packets.dropLine} · ${packets.errorLine}"
        } else {
            packets.dropLine
        }
        Text(text = summaryLine, fontSize = 9.sp, color = palette.ink2, maxLines = 1)
        packets.splitLine?.let { split ->
            Text(text = split, fontSize = 9.sp, color = palette.ink2, maxLines = 1)
        }
    }
}

@Composable
private fun PreviewTrafficCard(
    traffic: WidgetTrafficText,
    palette: PreviewPalette,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.plate, shape)
            .border(1.dp, palette.hairline, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = traffic.title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink2
            )
            Spacer(Modifier.weight(1f))
            PreviewPill(
                text = traffic.quotaBadge,
                background = palette.inset,
                foreground = palette.ink2
            )
        }
        Text(
            text = "\u2193 ${traffic.dlSpeed}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.accent,
            maxLines = 1
        )
        Text(
            text = "\u2191 ${traffic.ulSpeed}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = palette.ink2,
            maxLines = 1
        )
        val footer = if (traffic.thermalLine != null) {
            "${traffic.gatewayLine} · ${traffic.thermalLine}"
        } else {
            traffic.gatewayLine
        }
        Text(
            text = footer,
            fontSize = 9.sp,
            color = palette.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PreviewPill(
    text: String,
    background: Color,
    foreground: Color
) {
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = foreground,
            maxLines = 1
        )
    }
}
