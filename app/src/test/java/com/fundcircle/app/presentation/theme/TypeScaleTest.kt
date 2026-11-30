package com.fundcircle.app.presentation.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Direction C's type scale (spec section 4.2; line heights from docs/Design_Tokens.md). */
class TypeScaleTest {

    private fun assertStyle(
        style: TextStyle,
        size: TextUnit,
        lineHeight: TextUnit,
        weight: FontWeight,
        family: FontFamily = AnekBangla
    ) {
        assertThat(style.fontSize).isEqualTo(size)
        assertThat(style.lineHeight).isEqualTo(lineHeight)
        assertThat(style.fontWeight).isEqualTo(weight)
        assertThat(style.fontFamily).isEqualTo(family)
        assertThat(style.fontFeatureSettings).isEqualTo("tnum")
    }

    @Test
    fun balance_matchesSpec() {
        assertStyle(FundCircleType.balance, 68.sp, 74.sp, FontWeight.SemiBold, AnekBanglaNarrow)
        assertThat(FundCircleType.balance.letterSpacing).isEqualTo((-0.02).em)
    }

    @Test
    fun entryAmount_matchesSpec() {
        assertStyle(FundCircleType.entryAmount, 62.sp, 66.sp, FontWeight.SemiBold, AnekBanglaNarrow)
        assertThat(FundCircleType.entryAmount.letterSpacing).isEqualTo((-0.02).em)
    }

    @Test
    fun scale_sizesAndWeights() {
        with(FundCircleType) {
            assertStyle(screenTitle, 32.sp, 38.sp, FontWeight.SemiBold, AnekBanglaTitle)
            assertStyle(barTitle, 16.sp, 22.sp, FontWeight.SemiBold)
            assertStyle(rowTitle, 17.sp, 22.sp, FontWeight.Medium)
            assertStyle(fieldText, 17.sp, 22.sp, FontWeight.Normal)
            assertStyle(rowAmount, 17.sp, 22.sp, FontWeight.Medium)
            assertStyle(rowDetail, 14.sp, 19.sp, FontWeight.Normal)
            assertStyle(label, 14.sp, 19.sp, FontWeight.Medium)
            assertStyle(heroLabel, 15.sp, 20.sp, FontWeight.Normal)
            assertStyle(button, 16.sp, 20.sp, FontWeight.SemiBold)
            assertStyle(avatarInitials, 11.sp, 14.sp, FontWeight.SemiBold)
        }
    }

    @Test
    fun materialSlots_useAnekBangla() {
        with(Typography) {
            listOf(
                displayLarge, displayMedium, displaySmall, headlineLarge, headlineMedium, headlineSmall,
                titleLarge, titleMedium, titleSmall, bodyLarge, bodyMedium, bodySmall,
                labelLarge, labelMedium, labelSmall
            ).forEach { assertThat(it.fontFamily).isEqualTo(AnekBangla) }
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun oldScreenStyles_keepTheirSize_onAnekBangla() {
        assertThat(TabularNumLarge.fontSize).isEqualTo(32.sp)
        assertThat(TabularNumMedium.fontSize).isEqualTo(20.sp)
        assertThat(TabularNumSmall.fontSize).isEqualTo(14.sp)
        assertThat(SectionHeaderStyle.fontSize).isEqualTo(11.sp)
        assertThat(BadgeTextStyle.fontSize).isEqualTo(11.sp)
        listOf(TabularNumLarge, TabularNumMedium, TabularNumSmall, SectionHeaderStyle, BadgeTextStyle)
            .forEach { assertThat(it.fontFamily).isEqualTo(AnekBangla) }
    }
}
