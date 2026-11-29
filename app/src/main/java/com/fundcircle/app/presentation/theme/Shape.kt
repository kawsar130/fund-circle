package com.fundcircle.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val Shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    // Material dialogs, date pickers and bottom sheets read this slot. Keep it at the Material
    // dialog radius: a pill-sized value here clips their titles and buttons. For pills use
    // DesignTokens.PillShape.
    extraLarge = RoundedCornerShape(28.dp)
)
