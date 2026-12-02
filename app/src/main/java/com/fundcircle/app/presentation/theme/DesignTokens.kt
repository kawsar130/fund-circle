package com.fundcircle.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object DesignTokens {
    // Touch Target Hygiene (Invariant 7)
    val MinTouchTarget = 48.dp
    val CompactTouchTarget = 40.dp

    // Spacing Grid
    val Spacing12 = 12.dp
    val Spacing16 = 16.dp
    val Spacing24 = 24.dp

    // Direction C layout (docs/Design_Tokens.md, section 3)
    val ScreenEdge = 20.dp
    val PanelInset = 12.dp
    val PanelCorner = 18.dp
    val PanelShape = RoundedCornerShape(PanelCorner)
    val PanelLabelStart = 28.dp
    val RowPaddingHorizontal = 14.dp
    val RowPaddingVertical = 10.dp

    // Loading placeholder lines (spec 10: quiet loading)
    val PlaceholderLineHeight = 18.dp
    val PlaceholderLineRadius = 4.dp
    val PlaceholderLinePadding = 15.dp
    val RowGap = 12.dp
    val RowDividerInsetWithAvatar = 58.dp
    val AvatarSize = 32.dp
    val StackAvatarSize = 30.dp
    val StackAvatarOverlap = 9.dp
    val RoundIconButtonSize = 40.dp
    val ChipHeight = 34.dp
    val PrimaryButtonHeight = 52.dp
    val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}
