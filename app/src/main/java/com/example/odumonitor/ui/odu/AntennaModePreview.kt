package com.example.odumonitor.ui.odu

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.ui.theme.LocalMotionScale
import com.example.odumonitor.ui.theme.MonoLabel
import com.example.odumonitor.ui.theme.PlateLabel
import com.example.odumonitor.ui.theme.RetroMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Top-down radiation pattern preview for the ZTE MC7500 (G5 Plus) hybrid antenna array:
 * - auto: omnidirectional base ring + adaptive front directional lobe (default AI Antenna mode)
 * - front_directional: high-gain narrow beam toward the front face
 * - rear_directional: wider beam toward the rear face
 * - omni: uniform 360-degree reception pattern
 *
 * Wave pulse loops continuously by owner request while still honoring LocalMotionScale == 0f
 * (Android Remove Animations / Battery Saver).
 */
@Composable
fun AntennaModePreview(
    mode: String,
    activeMode: String,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScale.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val insetBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    val pulseProgress = if (motion > 0f) {
        val transition = rememberInfiniteTransition(label = "antenna-wave")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "antenna-pulse"
        )
        value
    } else {
        0f
    }

    val normalized = mode.lowercase()
    val targetFrontReach = when (normalized) {
        "front_directional" -> 1.0f
        "auto" -> 0.88f
        "omni" -> 0.66f
        else -> 0.24f
    }
    val targetRearReach = when (normalized) {
        "rear_directional" -> 0.92f
        "omni" -> 0.66f
        "auto" -> 0.46f
        else -> 0.18f
    }
    val targetSideReach = when (normalized) {
        "omni" -> 0.66f
        "rear_directional" -> 0.56f
        "auto" -> 0.52f
        else -> 0.22f
    }

    val frontReach by animateFloatAsState(
        targetValue = targetFrontReach,
        animationSpec = RetroMotion.value(motion),
        label = "antenna-front"
    )
    val rearReach by animateFloatAsState(
        targetValue = targetRearReach,
        animationSpec = RetroMotion.value(motion),
        label = "antenna-rear"
    )
    val sideReach by animateFloatAsState(
        targetValue = targetSideReach,
        animationSpec = RetroMotion.value(motion),
        label = "antenna-side"
    )

    val modeDescRes = when (normalized) {
        "front_directional" -> R.string.odu_antenna_desc_front
        "rear_directional" -> R.string.odu_antenna_desc_rear
        "omni" -> R.string.odu_antenna_desc_omni
        else -> R.string.odu_antenna_desc_auto
    }
    val modeTitleRes = when (normalized) {
        "front_directional" -> R.string.radio_ant_front
        "rear_directional" -> R.string.radio_ant_rear
        "omni" -> R.string.radio_ant_omni
        else -> R.string.radio_ant_auto
    }
    val modeTitle = stringResource(modeTitleRes)
    val modeDesc = stringResource(modeDescRes)
    val frontLabel = stringResource(R.string.odu_antenna_front_label)
    val rearLabel = stringResource(R.string.odu_antenna_rear_label)
    val isActiveOnRouter = activeMode.equals(normalized, ignoreCase = true)

    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(insetBg, shape)
            .border(1.dp, hairline, shape)
            .semantics { contentDescription = "$modeTitle. $modeDesc" }
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = frontLabel,
                style = PlateLabel,
                color = if (normalized == "front_directional" || normalized == "auto") primary else muted
            )
            if (isActiveOnRouter) {
                Text(
                    text = stringResource(R.string.odu_antenna_active_badge),
                    style = MonoLabel,
                    color = primary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(176.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = minOf(size.width, size.height) * 0.46f

                // Reference range rings
                listOf(0.38f, 0.68f, 1.0f).forEach { fraction ->
                    drawCircle(
                        color = hairline.copy(alpha = 0.7f),
                        radius = maxR * fraction,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Crosshair axes
                drawLine(
                    color = hairline.copy(alpha = 0.45f),
                    start = Offset(center.x, center.y - maxR),
                    end = Offset(center.x, center.y + maxR),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = hairline.copy(alpha = 0.45f),
                    start = Offset(center.x - maxR, center.y),
                    end = Offset(center.x + maxR, center.y),
                    strokeWidth = 1.dp.toPx()
                )

                // In Auto mode, illustrate the MC7500's omnidirectional base array alongside the directional lobe.
                if (normalized == "auto") {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    drawCircle(
                        color = primary.copy(alpha = 0.42f),
                        radius = maxR * 0.66f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
                    )
                }

                // Dual staggered wave rings looping smoothly along the active radiation envelope
                if (motion > 0f) {
                    listOf(pulseProgress, (pulseProgress + 0.5f) % 1f).forEach { wave ->
                        val alpha = (1f - wave) * 0.48f
                        drawBeamPath(
                            center = center,
                            maxR = maxR * (0.28f + 0.72f * wave),
                            front = frontReach,
                            rear = rearReach,
                            side = sideReach,
                            fill = Color.Transparent,
                            stroke = primary.copy(alpha = alpha),
                            strokeWidth = 1.75.dp.toPx()
                        )
                    }
                }

                // Steady radiation lobe
                drawBeamPath(
                    center = center,
                    maxR = maxR,
                    front = frontReach,
                    rear = rearReach,
                    side = sideReach,
                    fill = primary.copy(alpha = 0.20f),
                    stroke = primary,
                    strokeWidth = 2.dp.toPx()
                )

                // Center ODU housing (front face points UP)
                val unitW = 24.dp.toPx()
                val unitH = 14.dp.toPx()
                val topLeft = Offset(center.x - unitW / 2f, center.y - unitH / 2f)
                drawRoundRect(
                    color = onSurface,
                    topLeft = topLeft,
                    size = Size(unitW, unitH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                // Front face indicator stripe
                drawLine(
                    color = primary,
                    start = Offset(center.x - 6.dp.toPx(), topLeft.y + 3.dp.toPx()),
                    end = Offset(center.x + 6.dp.toPx(), topLeft.y + 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Text(
            text = rearLabel,
            style = PlateLabel,
            color = if (normalized == "rear_directional") primary else muted
        )

        Text(
            text = modeDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun DrawScope.drawBeamPath(
    center: Offset,
    maxR: Float,
    front: Float,
    rear: Float,
    side: Float,
    fill: Color,
    stroke: Color,
    strokeWidth: Float
) {
    val steps = 72
    val path = Path()
    for (i in 0..steps) {
        val theta = (i.toDouble() / steps) * 2.0 * PI
        val sinT = sin(theta).toFloat()
        val cosT = cos(theta).toFloat()
        val frontWeight = (-sinT).coerceAtLeast(0f)
        val rearWeight = sinT.coerceAtLeast(0f)
        val sideWeight = cosT * cosT
        val f = frontWeight * frontWeight
        val r = rearWeight * rearWeight
        val radius = maxR * (front * f + rear * r + side * sideWeight).coerceIn(0.15f, 1.0f)
        val x = center.x + cosT * radius
        val y = center.y + sinT * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    if (fill != Color.Transparent) {
        drawPath(path = path, color = fill)
    }
    drawPath(path = path, color = stroke, style = Stroke(width = strokeWidth))
}
