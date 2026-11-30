package com.fundcircle.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Spacing, sizes and shapes from spec section 4.3. */
class RedesignTokensTest {

    @Test
    fun spacingAndSizes_matchSpec() {
        with(DesignTokens) {
            assertThat(ScreenEdge).isEqualTo(20.dp)
            assertThat(PanelInset).isEqualTo(12.dp)
            assertThat(PanelLabelStart).isEqualTo(28.dp)
            assertThat(RowPaddingHorizontal).isEqualTo(14.dp)
            assertThat(RowPaddingVertical).isEqualTo(10.dp)
            assertThat(RowGap).isEqualTo(12.dp)
            assertThat(RowDividerInsetWithAvatar).isEqualTo(58.dp)
            assertThat(AvatarSize).isEqualTo(32.dp)
            assertThat(StackAvatarSize).isEqualTo(30.dp)
            assertThat(StackAvatarOverlap).isEqualTo(9.dp)
            assertThat(RoundIconButtonSize).isEqualTo(40.dp)
            assertThat(ChipHeight).isEqualTo(34.dp)
            assertThat(PrimaryButtonHeight).isEqualTo(52.dp)
        }
    }

    @Test
    fun shapes_matchSpec() {
        assertThat(DesignTokens.PanelShape).isEqualTo(RoundedCornerShape(18.dp))
        assertThat(DesignTokens.SheetShape).isEqualTo(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    }
}
