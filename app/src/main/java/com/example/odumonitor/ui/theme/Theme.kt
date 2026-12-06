package com.example.odumonitor.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.RetroSkin

/**
 * Day: warm bone canvas, white paper cards, near-black ink. Primary is ink, so
 * every selected control is a quiet typographic statement rather than a colour.
 */
private val CreamScheme = lightColorScheme(
    primary = CreamInk,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = CreamInset,
    onPrimaryContainer = CreamInk,
    secondary = CreamInk2,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1F0EC),
    onSecondaryContainer = CreamInk,
    tertiary = PaleBlueInk,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = PaleBlue,
    onTertiaryContainer = PaleBlueInk,
    background = CreamShell,
    onBackground = CreamInk,
    surface = CreamPlate,
    onSurface = CreamInk,
    surfaceVariant = CreamInset,
    onSurfaceVariant = CreamInk2,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF8),
    surfaceContainer = Color(0xFFF5F4F1),
    surfaceContainerHigh = Color(0xFFF1F0EC),
    surfaceContainerHighest = Color(0xFFEAE9E5),
    outline = CreamHairline,
    outlineVariant = CreamHairlineSoft,
    error = SignalPoorLight,
    onError = Color(0xFFFFFFFF),
    errorContainer = PaleRed,
    onErrorContainer = PaleRedInk,
    inverseSurface = CreamInk,
    inverseOnSurface = CreamPlate
)

/**
 * Night: the same paper under a lamp. Warm near-black, off-white ink, no cold
 * blue-grey surfaces.
 */
private val CharcoalScheme = darkColorScheme(
    primary = CharcoalInk,
    onPrimary = Color(0xFF111111),
    primaryContainer = CharcoalInset,
    onPrimaryContainer = CharcoalInk,
    secondary = CharcoalInk2,
    onSecondary = Color(0xFF111111),
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = CharcoalInk,
    tertiary = PaleBlue,
    onTertiary = Color(0xFF10232F),
    tertiaryContainer = PaleBlueNight,
    onTertiaryContainer = PaleBlue,
    background = CharcoalShell,
    onBackground = CharcoalInk,
    surface = CharcoalPlate,
    onSurface = CharcoalInk,
    surfaceVariant = CharcoalInset,
    onSurfaceVariant = CharcoalInk2,
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF252525),
    surfaceContainerHighest = Color(0xFF2E2E2E),
    outline = CharcoalHairline,
    outlineVariant = CharcoalHairlineSoft,
    error = SignalPoor,
    onError = Color(0xFF2A0A08),
    errorContainer = PaleRedNight,
    onErrorContainer = SignalPoor,
    inverseSurface = CharcoalInk,
    inverseOnSurface = CharcoalShell
)

/**
 * Cards break at 12dp, controls at 6dp. Nothing is a pill except a status tag,
 * where the shape is the signal.
 */
private val MinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

val LocalRetroSkin = staticCompositionLocalOf { RetroSkin.CREAM }
val LocalMotionScale = staticCompositionLocalOf { 1f }

@Composable
fun OduMonitorTheme(
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    darkTheme: Boolean = when (appearanceConfig.skin) {
        RetroSkin.SYSTEM -> isSystemInDarkTheme()
        RetroSkin.CHARCOAL -> true
        RetroSkin.CREAM -> false
    },
    content: @Composable () -> Unit
) {
    val motionScale = rememberMotionScale()
    val colorScheme = if (darkTheme) CharcoalScheme else CreamScheme
    val effectiveSkin = if (darkTheme) RetroSkin.CHARCOAL else RetroSkin.CREAM
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalRetroSkin provides effectiveSkin,
        LocalMotionScale provides motionScale
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetroTypography,
            shapes = MinimalShapes,
            content = content
        )
    }
}
