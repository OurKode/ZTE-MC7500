package com.example.odumonitor.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Warm monochrome. The canvas is bone, the cards are paper, the ink is charcoal
 * and the hairlines are barely there. Saturated colour is spent only where it
 * carries meaning: signal quality and packet trouble.
 */

// Day: bone canvas, white card, warm grey secondary, ink primary.
val CreamShell = Color(0xFFF7F6F3)
val CreamPlate = Color(0xFFFFFFFF)
val CreamInset = Color(0xFFF1F0EC)
val CreamInk = Color(0xFF111111)
val CreamInk2 = Color(0xFF787774)
val CreamHairline = Color(0xFFE6E4DE)
val CreamHairlineSoft = Color(0xFFF0EFEB)
val CreamAccent = Color(0xFF111111)
val CreamAccentContainer = Color(0xFFF1F0EC)

// Night: the same paper under a lamp, not a blue-grey theme.
val CharcoalShell = Color(0xFF121212)
val CharcoalPlate = Color(0xFF1A1A1A)
val CharcoalInset = Color(0xFF232323)
val CharcoalInk = Color(0xFFF2F1EE)
val CharcoalInk2 = Color(0xFFA3A09A)
val CharcoalHairline = Color(0xFF2E2E2E)
val CharcoalHairlineSoft = Color(0xFF262626)
val CharcoalAccent = Color(0xFFF2F1EE)
val CharcoalAccentContainer = Color(0xFF2A2A2A)

/**
 * Signal semantics. These are the only hues allowed to carry meaning, and each
 * one is a washed pastel container paired with a readable ink.
 */
val SignalExcellent = Color(0xFF9CC79C)
val SignalFair = Color(0xFFE3C173)
val SignalPoor = Color(0xFFE8A9A6)

val SignalExcellentLight = Color(0xFF346538)
val SignalFairLight = Color(0xFF956400)
val SignalPoorLight = Color(0xFF9F2F2D)

val PaleGreen = Color(0xFFEDF3EC)
val PaleGreenInk = Color(0xFF346538)
val PaleYellow = Color(0xFFFBF3DB)
val PaleYellowInk = Color(0xFF956400)
val PaleRed = Color(0xFFFDEBEC)
val PaleRedInk = Color(0xFF9F2F2D)
val PaleBlue = Color(0xFFE1F3FE)
val PaleBlueInk = Color(0xFF1F6C9F)

val PaleGreenNight = Color(0xFF1E2A1F)
val PaleYellowNight = Color(0xFF2E2716)
val PaleRedNight = Color(0xFF2E1B1B)
val PaleBlueNight = Color(0xFF16262F)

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
