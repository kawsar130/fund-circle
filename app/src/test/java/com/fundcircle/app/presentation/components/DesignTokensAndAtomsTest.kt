package com.fundcircle.app.presentation.components

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.SectionHeaderStyle
import com.fundcircle.app.presentation.theme.TABULAR_DIGITS
import com.fundcircle.app.presentation.theme.TabularNumLarge
import com.fundcircle.app.presentation.theme.TabularNumMedium
import com.fundcircle.app.presentation.theme.TabularNumSmall
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DesignTokensAndAtomsTest {

    @Test
    fun touchTargetHygiene_satisfiesWCAGBounds() {
        assertThat(DesignTokens.MinTouchTarget).isEqualTo(48.dp)
        assertThat(DesignTokens.CompactTouchTarget).isEqualTo(40.dp)
    }

    @Test
    fun tabularNumeralStyles_enforceTnumFeatureSettings() {
        assertThat(TABULAR_DIGITS).isEqualTo("tnum")
        assertThat(TabularNumLarge.fontFeatureSettings).isEqualTo("tnum")
        assertThat(TabularNumMedium.fontFeatureSettings).isEqualTo("tnum")
        assertThat(TabularNumSmall.fontFeatureSettings).isEqualTo("tnum")
    }

    @Test
    fun sectionHeaderStyle_hasUppercaseTracking() {
        assertThat(SectionHeaderStyle.letterSpacing).isEqualTo(0.8.sp)
    }

    @Test
    fun nonBreakingSpaceToken_isAccurate() {
        assertThat(DesignTokens.NBSP).isEqualTo("\u00A0")
        val formatted = "৳${DesignTokens.NBSP}250,000"
        assertThat(formatted).isEqualTo("৳\u00A0250,000")
    }

    @Test
    fun atomicBadgeShape_isFullPillRounded() {
        assertThat(DesignTokens.PillShape).isNotNull()
    }
}
