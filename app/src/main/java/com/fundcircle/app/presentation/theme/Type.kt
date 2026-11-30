package com.fundcircle.app.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

const val TABULAR_DIGITS = "tnum"

private fun style(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight,
    family: FontFamily = AnekBangla,
    letterSpacing: TextUnit = TextUnit.Unspecified
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
    fontFeatureSettings = TABULAR_DIGITS
)

/**
 * Direction C's type scale (docs/Design_Tokens.md, section 2). New components use these styles;
 * colours are applied by the component, not the style.
 */
object FundCircleType {
    /** The circle balance on Home. */
    val balance = style(68.sp, 74.sp, FontWeight.SemiBold, AnekBanglaNarrow, (-0.02).em)

    /** The amount being typed on the New entry sheet. */
    val entryAmount = style(62.sp, 66.sp, FontWeight.SemiBold, AnekBanglaNarrow, (-0.02).em)

    /** Large title on pushed screens such as Activity. */
    val screenTitle = style(32.sp, 38.sp, FontWeight.SemiBold, AnekBanglaTitle)

    /** Centred title in the top bar. */
    val barTitle = style(16.sp, 22.sp, FontWeight.SemiBold)

    val rowTitle = style(17.sp, 22.sp, FontWeight.Medium)
    val fieldText = style(17.sp, 22.sp, FontWeight.Normal)
    val rowAmount = style(17.sp, 22.sp, FontWeight.Medium)
    val rowDetail = style(14.sp, 19.sp, FontWeight.Normal)

    /** Panel labels and chips. */
    val label = style(14.sp, 19.sp, FontWeight.Medium)

    /** The label and one-line summary around the balance. */
    val heroLabel = style(15.sp, 20.sp, FontWeight.Normal)

    val button = style(16.sp, 20.sp, FontWeight.SemiBold)
    val avatarInitials = style(11.sp, 14.sp, FontWeight.SemiBold)
}

private val MaterialDefaults = Typography()

/**
 * Material slots keep their earlier sizes so screens not yet rebuilt keep their layout; they switch
 * to Anek Bangla. Rebuilt screens use [FundCircleType] instead.
 */
val Typography = Typography(
    displayLarge = MaterialDefaults.displayLarge.copy(fontFamily = AnekBangla),
    displayMedium = MaterialDefaults.displayMedium.copy(fontFamily = AnekBangla),
    displaySmall = MaterialDefaults.displaySmall.copy(fontFamily = AnekBangla),
    headlineLarge = style(32.sp, 40.sp, FontWeight.Bold),
    headlineMedium = style(28.sp, 36.sp, FontWeight.SemiBold),
    headlineSmall = style(24.sp, 32.sp, FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = style(14.sp, 20.sp, FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = AnekBangla, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
)

// Styles used by screens not yet rebuilt. Each rebuilt screen moves to FundCircleType.

@Deprecated("Old screens only; removed in PR 5. Use FundCircleType.")
val TabularNumLarge = style(32.sp, 40.sp, FontWeight.Bold)

@Deprecated("Old screens only; removed in PR 5. Use FundCircleType.")
val TabularNumMedium = style(20.sp, 26.sp, FontWeight.SemiBold)

@Deprecated("Old screens only; removed in PR 5. Use FundCircleType.")
val TabularNumSmall = style(14.sp, 20.sp, FontWeight.SemiBold)

@Deprecated("Old screens only; removed in PR 5. Use FundCircleType.")
val SectionHeaderStyle = TextStyle(
    fontFamily = AnekBangla,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.8.sp
)

@Deprecated("Old screens only; removed in PR 5. Use FundCircleType.")
val BadgeTextStyle = TextStyle(
    fontFamily = AnekBangla,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.3.sp
)
