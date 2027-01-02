package com.example.odumonitor.ui.theme

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize

/**
 * Shared motion curve and durations for state changes only. Ambient loops are avoided
 * because the dashboard already polls the router every few seconds.
 */
object RetroMotion {
    val Easing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    const val ENTER_MS = 220
    const val EXIT_MS = 160
    const val SHEET_MS = 240
    const val VALUE_MS = 140
    const val STAGGER_MS = 40
    const val STAGGER_MAX = 5
    const val CHART_REVEAL_MS = 600
    const val ALERT_PULSE_MS = 600

    fun enter(scale: Float) = tween<Float>(durationMillis = (ENTER_MS * scale).toInt(), easing = Easing)
    fun exit(scale: Float) = tween<Float>(durationMillis = (EXIT_MS * scale).toInt(), easing = Easing)
    fun sheet(scale: Float) = tween<Float>(durationMillis = (SHEET_MS * scale).toInt(), easing = Easing)

    /** Generic so the same value-change curve can drive Dp, Color and Float alike. */
    fun <T> value(scale: Float) = tween<T>(durationMillis = (VALUE_MS * scale).toInt(), easing = Easing)

    /** Non-bouncy layout fold/expand curve for card containers. */
    fun layout(scale: Float) = tween<IntSize>(durationMillis = (SHEET_MS * scale).toInt(), easing = Easing)
}

/** Returns 0f when system animations are disabled or power-save mode is active. */
@Composable
fun rememberMotionScale(): Float {
    val context = LocalContext.current
    return remember(context) {
        val systemScale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        val batterySaver = runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
        if (systemScale == 0f || batterySaver) 0f else 1f
    }
}
