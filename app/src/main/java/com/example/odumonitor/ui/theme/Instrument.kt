package com.example.odumonitor.ui.theme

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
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
    corner: Dp = 14.dp,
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
    val tileColor = MaterialTheme.colorScheme.primary
    val barColor = MaterialTheme.colorScheme.onPrimary
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(tile)
                .clip(RoundedCornerShape(7.dp))
                .background(tileColor),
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
        Text(
            text = "ZTE MC7500",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            letterSpacing = (-0.3).sp
        )
    }
}

/** Status readout: crisp flat monospace label with optional LED dot (no pill bubble). */
@Composable
fun InstrumentTag(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Boolean = false
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val foreground = when {
        accent -> MaterialTheme.colorScheme.primary
        selected -> if (night) SignalExcellent else PaleGreenInk
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier.heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (selected) {
            SignalLed(level = 0, size = 6.dp)
        }
        Text(
            text = text,
            style = MonoLabel.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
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
            .size(36.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (collapsed) "+" else "\u2212",
            style = MonoLabel.copy(fontSize = 19.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

/**
 * The grip that starts a reorder. Placed on the trailing edge beside the
 * accordion toggle so card titles always stay flush with the left content edge.
 */
/** Controls whether Monitor cards show drag handles (enabled only inside live Edit Mode). */
val LocalMonitorEditMode = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Six-dot grip for reordering a Monitor card. Hidden outside Edit Mode so daily reading stays clean.
 */
@Composable
fun InstrumentDragHandle(modifier: Modifier = Modifier) {
    if (!LocalMonitorEditMode.current) return
    Box(
        modifier = modifier.size(width = 32.dp, height = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = stringResource(R.string.card_reorder),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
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
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

/**
 * A quiet tab strip: labels on one baseline, a hairline underneath, and a 2dp
 * rule marking the active item.
 */
@Composable
fun InstrumentTabStrip(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedTextColor = MaterialTheme.colorScheme.primary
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
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelected(index) }
                        )
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = title,
                        style = if (selected) {
                            MaterialTheme.typography.labelLarge.copy(color = selectedTextColor)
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
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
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
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        selected -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        !enabled -> if (night) CharcoalDisabledInk else CreamDisabledInk
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.outline
        else -> if (night) CharcoalControlBorder else CreamControlBorder
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(fill, shape)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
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
    filled: Boolean = true,
    selected: Boolean = false
) {
    val night = LocalRetroSkin.current == RetroSkin.CHARCOAL
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        selected && !filled -> MaterialTheme.colorScheme.primaryContainer
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        filled -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val contentColor = when {
        selected && !filled -> MaterialTheme.colorScheme.onPrimaryContainer
        !enabled -> if (night) CharcoalDisabledInk else CreamDisabledInk
        filled -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        selected && !filled -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.outline
        filled -> MaterialTheme.colorScheme.primary
        else -> if (night) CharcoalControlBorder else CreamControlBorder
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(fill, shape)
            .border(if (selected && !filled) 1.5.dp else 1.dp, borderColor, shape)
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
        else -> if (night) CharcoalControlBorder else CreamControlBorder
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
                    supportingIsWarning -> if (night) signalColor(1, night) else PaleYellowInk
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/**
 * Quiet section heading placed above a grouped hairline menu plate.
 * Uses whitespace above (generous) and tight gap below so grouping comes
 * from proximity rather than nested boxes.
 */
@Composable
fun InstrumentGroupHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = PlateLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 2.dp, top = 6.dp, bottom = 2.dp)
    )
}

/**
 * Single clickable drill-down row inside a hub screen (`>= 56dp` target).
 * One row represents one focused sub-page; the trailing readout shows the
 * live router/app state so users can scan without opening every page.
 */
@Composable
fun InstrumentMenuRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    statusLevel: Int? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true
) {
    val contentAlpha = if (enabled) 1f else 0.48f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (statusLevel != null || !value.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (statusLevel != null) {
                    SignalLed(level = statusLevel, size = 6.dp)
                }
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MonoLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = valueColor.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f * contentAlpha),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Compact header inside a drill-down sub-page providing an explicit Up button
 * alongside Android's system Back gesture.
 */
@Composable
fun InstrumentSubPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backContentDescription: String = stringResource(R.string.action_back)
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = backContentDescription,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = title,
                style = EditorialTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        InstrumentDivider()
    }
}
