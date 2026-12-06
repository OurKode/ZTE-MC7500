package com.example.odumonitor.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.odumonitor.R

/**
 * Two voices, one page. Barlow carries the interface and every number: it was
 * drawn for small stamped labels and holds tabular figures, so a value ticking
 * from 17.8 to 18.1 does not shift the glyphs beside it. The serif is reserved
 * for card and page titles, where it gives the dashboard an editorial spine
 * instead of another wall of UI type.
 */
val InstrumentFamily = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

private val EditorialFamily = FontFamily.Serif
private val MonoFamily = FontFamily.Monospace

private val tnum = "tnum"

private fun base(
    size: Int,
    weight: FontWeight,
    lineHeight: Int,
    tracking: Float = 0f,
    tabular: Boolean = false,
    family: FontFamily = InstrumentFamily
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    fontFeatureSettings = if (tabular) tnum else null,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )
)

/** The number you walk over to the screen to read. */
val HeroNumeral = base(42, FontWeight.SemiBold, 46, tracking = -0.8f, tabular = true)

/** Secondary reading, same anatomy one rank down. */
val SubNumeral = base(24, FontWeight.SemiBold, 28, tabular = true)

/** Page and card titles. Editorial, tight, never uppercase. */
val EditorialDisplay = base(34, FontWeight.Normal, 39, tracking = -0.7f, family = EditorialFamily)
val EditorialTitle = base(21, FontWeight.Medium, 27, tracking = -0.3f, family = EditorialFamily)

/** Uppercase micro-label above a value. */
val PlateLabel = base(10, FontWeight.SemiBold, 12, tracking = 1.1f)

/** Value inside a metric grid. */
val GridValue = base(13, FontWeight.Medium, 17, tabular = true)

/** Single metric readout inside a bento cell. */
val MetricValue = base(20, FontWeight.SemiBold, 24, tracking = -0.3f, tabular = true)

/** Unit or qualifier riding beside a number. */
val UnitLabel = base(10, FontWeight.Normal, 13, tracking = 0.2f)

/** Addresses, IDs and axis ticks. */
val MonoLabel = base(10, FontWeight.Medium, 13, tracking = 0.4f, family = MonoFamily)

val RetroTypography = Typography(
    displayLarge = HeroNumeral,
    displayMedium = base(36, FontWeight.SemiBold, 40, tracking = -0.6f, tabular = true),
    displaySmall = EditorialDisplay,
    headlineLarge = EditorialDisplay,
    headlineMedium = EditorialTitle,
    headlineSmall = base(17, FontWeight.SemiBold, 22, tracking = -0.2f),
    titleLarge = base(16, FontWeight.SemiBold, 21, tracking = -0.1f),
    titleMedium = base(13, FontWeight.SemiBold, 18, tabular = true),
    titleSmall = base(12, FontWeight.Medium, 16),
    bodyLarge = base(14, FontWeight.Normal, 21),
    bodyMedium = base(13, FontWeight.Normal, 19),
    bodySmall = base(12, FontWeight.Normal, 18),
    labelLarge = base(12, FontWeight.SemiBold, 16, tracking = 0.3f),
    labelMedium = PlateLabel,
    labelSmall = UnitLabel
)
