package com.example.odumonitor.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.odumonitor.data.local.AccentPalette
import com.example.odumonitor.data.local.RetroSkin
import com.example.odumonitor.ui.theme.AmberAccentContainerDark
import com.example.odumonitor.ui.theme.AmberAccentContainerLight
import com.example.odumonitor.ui.theme.AmberAccentDark
import com.example.odumonitor.ui.theme.AmberAccentLight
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
import com.example.odumonitor.ui.theme.EmeraldAccentContainerDark
import com.example.odumonitor.ui.theme.EmeraldAccentContainerLight
import com.example.odumonitor.ui.theme.EmeraldAccentDark
import com.example.odumonitor.ui.theme.EmeraldAccentLight
import com.example.odumonitor.ui.theme.OledHairline
import com.example.odumonitor.ui.theme.OledInset
import com.example.odumonitor.ui.theme.OledPlate
import com.example.odumonitor.ui.theme.OledShell
import com.example.odumonitor.ui.theme.PaleBlue
import com.example.odumonitor.ui.theme.PaleBlueInk
import com.example.odumonitor.ui.theme.PaleBlueNight
import com.example.odumonitor.ui.theme.PaleGreen
import com.example.odumonitor.ui.theme.PaleGreenNight
import com.example.odumonitor.ui.theme.PaleRed
import com.example.odumonitor.ui.theme.PaleRedNight
import com.example.odumonitor.ui.theme.PaleYellow
import com.example.odumonitor.ui.theme.PaleYellowNight
import com.example.odumonitor.ui.theme.SignalExcellent
import com.example.odumonitor.ui.theme.SignalExcellentLight
import com.example.odumonitor.ui.theme.SignalFair
import com.example.odumonitor.ui.theme.SignalFairLight
import com.example.odumonitor.ui.theme.SignalPoor
import com.example.odumonitor.ui.theme.SignalPoorLight
import com.example.odumonitor.ui.theme.SlateAccentContainerDark
import com.example.odumonitor.ui.theme.SlateAccentContainerLight
import com.example.odumonitor.ui.theme.SlateAccentDark
import com.example.odumonitor.ui.theme.SlateAccentLight

/**
 * Minimalist widget palette synchronized with the app's RetroSkin setting.
 * Uses warm monochrome surfaces with hairline borders and muted pastel status tags.
 */
data class WidgetColors(
    val shell: ColorProvider,
    val plate: ColorProvider,
    val inset: ColorProvider,
    val ink: ColorProvider,
    val ink2: ColorProvider,
    val hairline: ColorProvider,
    val good: ColorProvider,
    val goodContainer: ColorProvider,
    val fair: ColorProvider,
    val fairContainer: ColorProvider,
    val bad: ColorProvider,
    val badContainer: ColorProvider,
    val info: ColorProvider,
    val infoContainer: ColorProvider,
    val accent: ColorProvider,
    val accentContainer: ColorProvider
) {
    fun signalInk(level: Int): ColorProvider = when (level) {
        0 -> good
        1 -> fair
        else -> bad
    }

    fun signalBg(level: Int): ColorProvider = when (level) {
        0 -> goodContainer
        1 -> fairContainer
        else -> badContainer
    }
}

private fun pair(skin: RetroSkin, day: Color, night: Color, oled: Color = night): ColorProvider = when (skin) {
    RetroSkin.SYSTEM -> ColorProvider(day = day, night = night)
    RetroSkin.CREAM -> ColorProvider(day = day, night = day)
    RetroSkin.CHARCOAL -> ColorProvider(day = night, night = night)
    RetroSkin.OLED -> ColorProvider(day = oled, night = oled)
}

fun widgetColors(skin: RetroSkin, accentPalette: AccentPalette = AccentPalette.OCEAN): WidgetColors {
    val (accentLight, accentDark, containerLight, containerDark) = when (accentPalette) {
        AccentPalette.EMERALD -> listOf(
            EmeraldAccentLight, EmeraldAccentDark,
            EmeraldAccentContainerLight, EmeraldAccentContainerDark
        )
        AccentPalette.AMBER -> listOf(
            AmberAccentLight, AmberAccentDark,
            AmberAccentContainerLight, AmberAccentContainerDark
        )
        AccentPalette.SLATE -> listOf(
            SlateAccentLight, SlateAccentDark,
            SlateAccentContainerLight, SlateAccentContainerDark
        )
        AccentPalette.OCEAN, AccentPalette.DYNAMIC -> listOf(
            CreamAccent, CharcoalAccent,
            CreamAccentContainer, CharcoalAccentContainer
        )
    }
    return WidgetColors(
        shell = pair(skin, CreamShell, CharcoalShell, OledShell),
        plate = pair(skin, CreamPlate, CharcoalPlate, OledPlate),
        inset = pair(skin, CreamInset, CharcoalInset, OledInset),
        ink = pair(skin, CreamInk, CharcoalInk),
        ink2 = pair(skin, CreamInk2, CharcoalInk2),
        hairline = pair(skin, CreamHairline, CharcoalHairline, OledHairline),
        good = pair(skin, SignalExcellentLight, SignalExcellent),
        goodContainer = pair(skin, PaleGreen, PaleGreenNight),
        fair = pair(skin, SignalFairLight, SignalFair),
        fairContainer = pair(skin, PaleYellow, PaleYellowNight),
        bad = pair(skin, SignalPoorLight, SignalPoor),
        badContainer = pair(skin, PaleRed, PaleRedNight),
        info = pair(skin, PaleBlueInk, PaleBlue),
        infoContainer = pair(skin, PaleBlue, PaleBlueNight),
        accent = pair(skin, accentLight, accentDark),
        accentContainer = pair(skin, containerLight, containerDark)
    )
}

fun rsrpLevel(rsrp: Int): Int = when {
    rsrp >= -80 -> 0
    rsrp >= -100 -> 1
    else -> 2
}

/**
 * Simulates a 1dp hairline border in Glance 1.0.0 by wrapping a plate Box inside
 * a hairline-colored outer Box with 1dp padding.
 */
@Composable
internal fun HairlinePlate(
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier,
    outerCorner: Dp = 10.dp,
    innerCorner: Dp = 9.dp,
    innerPadding: Dp = 8.dp,
    background: ColorProvider = colors.plate,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .background(colors.hairline)
            .cornerRadius(outerCorner)
            .padding(1.dp)
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(background)
                .cornerRadius(innerCorner)
                .padding(innerPadding)
        ) {
            content()
        }
    }
}

@Composable
internal fun PastelPill(
    text: String,
    background: ColorProvider,
    foreground: ColorProvider
) {
    Box(
        modifier = GlanceModifier
            .background(background)
            .cornerRadius(999.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = foreground,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
