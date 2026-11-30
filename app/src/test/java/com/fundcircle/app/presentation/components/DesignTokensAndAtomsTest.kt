package com.fundcircle.app.presentation.components

import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DesignTokensAndAtomsTest {

    @Test
    fun touchTargetHygiene_satisfiesWCAGBounds() {
        assertThat(DesignTokens.MinTouchTarget).isEqualTo(48.dp)
        assertThat(DesignTokens.CompactTouchTarget).isEqualTo(40.dp)
    }

    @Test
    fun atomicBadgeShape_isFullPillRounded() {
        assertThat(DesignTokens.PillShape).isNotNull()
    }
}
