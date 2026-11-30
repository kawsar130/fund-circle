package com.fundcircle.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object DesignTokens {
    // Touch Target Hygiene (Invariant 7)
    val MinTouchTarget = 48.dp
    val CompactTouchTarget = 40.dp

    // Spacing Grid
    val Spacing2 = 2.dp
    val Spacing4 = 4.dp
    val Spacing6 = 6.dp
    val Spacing8 = 8.dp
    val Spacing10 = 10.dp
    val Spacing12 = 12.dp
    val Spacing16 = 16.dp
    val Spacing20 = 20.dp
    val Spacing24 = 24.dp
    val Spacing32 = 32.dp

    // Shape Foundations
    val PillShape = RoundedCornerShape(9999.dp)
    val CardShape = RoundedCornerShape(16.dp)
    val HeroCardShape = RoundedCornerShape(24.dp)
    val InputShape = RoundedCornerShape(12.dp)
    val DialogShape = RoundedCornerShape(20.dp)

    // Direction C layout (docs/Design_Tokens.md, section 3)
    val ScreenEdge = 20.dp
    val PanelInset = 12.dp
    val PanelShape = RoundedCornerShape(18.dp)
    val PanelLabelStart = 28.dp
    val RowPaddingHorizontal = 14.dp
    val RowPaddingVertical = 10.dp
    val RowGap = 12.dp
    val RowDividerInsetWithAvatar = 58.dp
    val AvatarSize = 32.dp
    val StackAvatarSize = 30.dp
    val StackAvatarOverlap = 9.dp
    val RoundIconButtonSize = 40.dp
    val ChipHeight = 34.dp
    val PrimaryButtonHeight = 52.dp
    val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    // Currency Formatting (Non-breaking space: \u00A0)
    const val NBSP = "\u00A0"
}
