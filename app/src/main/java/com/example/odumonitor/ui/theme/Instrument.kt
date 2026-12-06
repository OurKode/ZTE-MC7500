package com.example.odumonitor.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RetroSkin

/**
 * A card: one white surface, one hairline, no bevel and no shadow. The border is
 * the only edge the eye needs.
 */
@Composable
fun InstrumentPlate(
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(color, shape)
            .border(1.dp, borderColor, shape)
    ) {
        content()
    }
}

/** Uppercase micro-label above a value. */
@Composable
fun PlateLabelText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text,
        modifier = modifier,
        style = PlateLabel,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun InstrumentDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

/** The three-state indicator, as a dot rather than a coloured word. */
@Composable
fun SignalLed(level: Int, modifier: Modifier = Modifier, size: Dp = 7.dp) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(signalColor(level, night))
    )
}

/**
 * Wordmark: a small ink tile with three ascending bars, the app's core datum
 * drawn as a mark, beside the model name.
 */
@Composable
fun InstrumentWordmark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    barHeight: Dp = 15.dp
) {
    val tile = barHeight * 1.7f
    val barColor = MaterialTheme.colorScheme.surface
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(tile)
                .clip(RoundedCornerShape(6.dp))
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier.size(barHeight * 0.95f)
            ) {
                val gap = size.width * 0.18f
                val barW = (size.width - gap * 2) / 3f
                val heights = listOf(0.45f, 0.7f, 1f)
                heights.forEachIndexed { i, frac ->
                    val bh = size.height * frac
                    drawRect(
                        color = barColor,
                        topLeft = Offset(i * (barW + gap), size.height - bh),
                        size = Size(barW, bh)
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "ZTE MC7500",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = color,
                letterSpacing = (-0.2).sp
            )
            Text(
                text = "ODU MONITOR",
                style = PlateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Status tag. Pill-shaped, small, pastel, uppercase. */
@Composable
fun InstrumentTag(text: String, modifier: Modifier = Modifier, selected: Boolean = false) {
    val shape = RoundedCornerShape(999.dp)
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val background = if (selected) signalContainer(0, night) else MaterialTheme.colorScheme.surfaceVariant
    val foreground = if (selected) signalColor(0, night) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, if (selected) foreground.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outline, shape)
            .heightIn(min = 22.dp)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = UnitLabel.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp
            ),
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The fold control for a card. It follows the accordion convention: a sharp
 * plus to open, a sharp minus to close, no box around it.
 */
@Composable
fun InstrumentCollapseToggle(
    collapsed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(
        if (collapsed) R.string.card_expand else R.string.card_collapse
    )
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = description, onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (collapsed) "+" else "\u2212",
            style = MonoLabel.copy(fontSize = 20.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

/**
 * The grip that starts a reorder. It is deliberately quiet: two dots columns,
 * no border, no fill. The pointer handler arrives from the list owner.
 */
@Composable
fun InstrumentDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = stringResource(R.string.card_reorder),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp)
        )
    }
}

/** One line of secondary readings shown while a card is folded. */
@Composable
fun InstrumentSummaryLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MonoLabel.copy(fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * A flat switch: pill track, circular thumb, ink fill when on. No shadow and no
 * Material state layer, because this is the only control that needs a physical
 * on/off shape.
 */
@Composable
fun InstrumentToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val motion = LocalMotionScale.current
    val trackW = 44.dp
    val trackH = 26.dp
    val inset = 3.dp
    val thumb = trackH - inset * 2
    val travel = trackW - inset * 2 - thumb

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) travel else 0.dp,
        animationSpec = RetroMotion.value(motion),
        label = "toggle-thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = RetroMotion.value(motion),
        label = "toggle-track"
    )

    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .size(trackW, trackH)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(trackColor, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(inset)
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(thumb)
                .clip(CircleShape)
                .background(if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface)
        )
    }
}

/**
 * A quiet tab strip: labels on one baseline, a hairline underneath, and a 2dp
 * ink rule marking the active item. No box, no sliding thumb.
 */
@Composable
fun InstrumentTabStrip(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            items.forEachIndexed { index, title ->
                val selected = index == selectedIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 44.dp)
                        .clickable { onSelected(index) }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = title,
                        style = if (selected) {
                            MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                    )
                }
            }
        }
        InstrumentDivider()
    }
}

@Composable
fun InstrumentSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = EditorialTitle,
        color = MaterialTheme.colorScheme.onSurface
    )
}

/**
 * Selectable band/mode chip. Square-ish, hairline when idle and ink-filled when
 * pressed, because a band selector is a row of keys, not a row of pills.
 */
@Composable
fun InstrumentChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        selected -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(fill, shape)
            .border(
                1.dp,
                if (selected && enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Flat action button: ink fill for the primary path, hairline for the rest. */
@Composable
fun InstrumentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = true
) {
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        filled -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        filled -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(fill, shape)
            .border(
                1.dp,
                if (filled && enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * A flat text field: hairline border, no fill, no floating label. The label
 * sits above the box like the other micro-labels on the page.
 */
@Composable
fun InstrumentTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    supportingIsWarning: Boolean = false
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val shape = RoundedCornerShape(8.dp)
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant
        isError -> signalColor(2, night)
        else -> MaterialTheme.colorScheme.outline
    }
    Column(modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = PlateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(5.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontFeatureSettings = "tnum"
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface, shape)
                .border(1.dp, borderColor, shape)
                .padding(
                    start = 12.dp,
                    end = if (trailingContent != null) 4.dp else 12.dp,
                    top = if (trailingContent != null) 0.dp else 13.dp,
                    bottom = if (trailingContent != null) 0.dp else 13.dp
                ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                    if (trailingContent != null) {
                        Spacer(Modifier.width(8.dp))
                        trailingContent()
                    }
                }
            }
        )
        if (!supportingText.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isError -> signalColor(2, night)
                    supportingIsWarning -> signalColor(1, night)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
