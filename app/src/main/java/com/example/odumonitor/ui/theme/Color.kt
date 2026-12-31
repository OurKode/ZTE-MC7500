package com.example.odumonitor.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Alpine Bulletin palette: glacier-slate canvas, crisp white plates, cool slate hairlines,
 * ocean-blue primary data accent, and semantic RF threshold colors.
 */

// Day: glacier-slate canvas, white card, slate secondary, deep slate ink.
val CreamShell = Color(0xFFF1F5F9)
val CreamPlate = Color(0xFFFFFFFF)
val CreamInset = Color(0xFFF8FAFC)
val CreamInk = Color(0xFF0F172A)
val CreamInk2 = Color(0xFF475569)
val CreamHairline = Color(0xFFCBD5E1)
val CreamHairlineSoft = Color(0xFFE2E8F0)
val CreamControlBorder = Color(0xFF7D8DA1)
val CreamDisabledInk = Color(0xFF526176)
val CreamAccent = Color(0xFF0369A1)
val CreamAccentContainer = Color(0xFFE0F2FE)

// Night: cool-slate dark surfaces tuned for clear contrast.
val CharcoalShell = Color(0xFF0B1120)
val CharcoalPlate = Color(0xFF131C31)
val CharcoalInset = Color(0xFF0F172A)
val CharcoalInk = Color(0xFFF8FAFC)
val CharcoalInk2 = Color(0xFF94A3B8)
val CharcoalHairline = Color(0xFF1E293B)
val CharcoalHairlineSoft = Color(0xFF1E293B)
val CharcoalControlBorder = Color(0xFF5F728B)
val CharcoalDisabledInk = Color(0xFF8395AB)
val CharcoalAccent = Color(0xFF38BDF8)
val CharcoalAccentContainer = Color(0xFF0C2D48)

// OLED: pure black canvas with quiet dark plates and crisp hairlines.
val OledShell = Color(0xFF000000)
val OledPlate = Color(0xFF0A0D14)
val OledInset = Color(0xFF05070B)
val OledHairline = Color(0xFF1F2937)

// Additional WCAG AA-checked accent palettes.
val EmeraldAccentLight = Color(0xFF047857)
val EmeraldAccentContainerLight = Color(0xFFD1FAE5)
val EmeraldAccentDark = Color(0xFF34D399)
val EmeraldAccentContainerDark = Color(0xFF064E3B)

val AmberAccentLight = Color(0xFF92400E)
val AmberAccentContainerLight = Color(0xFFFEF3C7)
val AmberAccentDark = Color(0xFFFBBF24)
val AmberAccentContainerDark = Color(0xFF451A03)

val SlateAccentLight = Color(0xFF334155)
val SlateAccentContainerLight = Color(0xFFE2E8F0)
val SlateAccentDark = Color(0xFFCBD5E1)
val SlateAccentContainerDark = Color(0xFF1E293B)

/**
 * Signal semantics and RF quality thresholds.
 */
val SignalExcellent = Color(0xFF34D399)
val SignalFair = Color(0xFFFBBF24)
val SignalPoor = Color(0xFFF87171)

val SignalExcellentLight = Color(0xFF15803D)
val SignalFairLight = Color(0xFFB45309)
val SignalPoorLight = Color(0xFFB91C1C)

val PaleGreen = Color(0xFFDCFCE7)
val PaleGreenInk = Color(0xFF166534)
val PaleYellow = Color(0xFFFEF3C7)
val PaleYellowInk = Color(0xFF92400E)
val PaleRed = Color(0xFFFEE2E2)
val PaleRedInk = Color(0xFF991B1B)
val PaleBlue = Color(0xFFE0F2FE)
val PaleBlueInk = Color(0xFF0369A1)

val PaleGreenNight = Color(0xFF064E3B)
val PaleYellowNight = Color(0xFF451A03)
val PaleRedNight = Color(0xFF450A0A)
val PaleBlueNight = Color(0xFF0C2D48)

fun signalColor(level: Int, isDark: Boolean): Color = when (level) {
    0 -> if (isDark) SignalExcellent else SignalExcellentLight
    1 -> if (isDark) SignalFair else SignalFairLight
    else -> if (isDark) SignalPoor else SignalPoorLight
}

/** The tinted plate behind a status, not the status ink itself. */
fun signalContainer(level: Int, isDark: Boolean): Color = when (level) {
    0 -> if (isDark) PaleGreenNight else PaleGreen
    1 -> if (isDark) PaleYellowNight else PaleYellow
    else -> if (isDark) PaleRedNight else PaleRed
}

fun getRsrpColor(rsrp: Int, isDark: Boolean = true): Color = when {
    rsrp >= -80 -> if (isDark) SignalExcellent else SignalExcellentLight
    rsrp >= -100 -> if (isDark) SignalFair else SignalFairLight
    else -> if (isDark) SignalPoor else SignalPoorLight
}

fun getSinrColor(sinr: Float, isDark: Boolean = true): Color = when {
    sinr >= 20f -> if (isDark) SignalExcellent else SignalExcellentLight
    sinr >= 10f -> if (isDark) SignalFair else SignalFairLight
    else -> if (isDark) SignalPoor else SignalPoorLight
}

fun getRsrqColor(rsrq: Int, isDark: Boolean = true): Color = when {
    rsrq >= -10 -> if (isDark) SignalExcellent else SignalExcellentLight
    rsrq >= -15 -> if (isDark) SignalFair else SignalFairLight
    else -> if (isDark) SignalPoor else SignalPoorLight
}
