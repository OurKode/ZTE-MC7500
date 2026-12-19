package com.example.odumonitor.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.RetroSkin

/**
 * Day: warm bone canvas, white paper cards, near-black ink. Primary is ink, so
 * every selected control is a quiet typographic statement rather than a colour.
 */
private val CreamScheme = lightColorScheme(
    primary = CreamAccent,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = CreamAccentContainer,
    onPrimaryContainer = PaleBlueInk,
    secondary = CreamInk2,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CreamInset,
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
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = CreamHairline,
    outlineVariant = CreamHairlineSoft,
    error = SignalPoorLight,
    onError = Color(0xFFFFFFFF),
    errorContainer = PaleRed,
    onErrorContainer = PaleRedInk,
    inverseSurface = CreamInk,
    inverseOnSurface = CreamPlate
)

private val CharcoalScheme = darkColorScheme(
    primary = CharcoalAccent,
    onPrimary = Color(0xFF082F49),
    primaryContainer = CharcoalAccentContainer,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = CharcoalInk2,
    onSecondary = Color(0xFF0B1120),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = CharcoalInk,
    tertiary = CharcoalAccent,
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = PaleBlueNight,
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = CharcoalShell,
    onBackground = CharcoalInk,
    surface = CharcoalPlate,
    onSurface = CharcoalInk,
    surfaceVariant = CharcoalInset,
    onSurfaceVariant = CharcoalInk2,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = Color(0xFF0F172A),
    surfaceContainer = Color(0xFF131C31),
    surfaceContainerHigh = Color(0xFF1E293B),
    surfaceContainerHighest = Color(0xFF334155),
    outline = CharcoalHairline,
    outlineVariant = CharcoalHairlineSoft,
    error = SignalPoor,
    onError = Color(0xFF450A0A),
    errorContainer = PaleRedNight,
    onErrorContainer = SignalPoor,
    inverseSurface = CharcoalInk,
    inverseOnSurface = CharcoalShell
)

private val MinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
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
        DisposableEffect(darkTheme) {
            val activity = view.context as? ComponentActivity
            activity?.enableEdgeToEdge(
                statusBarStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                },
                navigationBarStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
            )
            onDispose {}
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
