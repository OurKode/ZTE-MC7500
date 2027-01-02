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
 * Typography uses Barlow with tabular figures (`tnum`) so live numeric updates do not
 * shift layout, paired with monospace for addresses, IDs, and axis ticks.
 */
val InstrumentFamily = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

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

val HeroNumeral = base(30, FontWeight.Bold, 34, tracking = -0.8f, tabular = true)

val SubNumeral = base(22, FontWeight.SemiBold, 26, tabular = true)

val EditorialDisplay = base(26, FontWeight.Bold, 31, tracking = -0.5f)
val EditorialTitle = base(17, FontWeight.SemiBold, 22, tracking = -0.2f)

val PlateLabel = base(10, FontWeight.SemiBold, 12, tracking = 1.1f)

val GridValue = base(13, FontWeight.Medium, 17, tabular = true)

val MetricValue = base(20, FontWeight.SemiBold, 24, tracking = -0.3f, tabular = true)

val UnitLabel = base(10, FontWeight.Normal, 13, tracking = 0.2f)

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
