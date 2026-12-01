package com.fundcircle.app.presentation.screens.dashboard

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens

/** Layout numbers for Home that depend on the device (Android 15 draws edge to edge). */
object HomeLayout {

    /** The floating button's gap above the navigation bar. */
    val FloatingButtonGap = 24.dp
    private val BreathingRoom = 16.dp
    private val ListEnd = 24.dp
    private val SnackbarGap = 8.dp

    /** Bottom padding so the last row clears the navigation bar and, when shown, the floating button. */
    fun listBottomPadding(navigationBar: Dp, showsFloatingButton: Boolean): Dp =
        if (showsFloatingButton) navigationBar + FloatingButtonGap + DesignTokens.PrimaryButtonHeight + BreathingRoom
        else navigationBar + ListEnd

    /** How far a snackbar rises above the navigation bar so it never covers the floating button. */
    fun snackbarLift(showsFloatingButton: Boolean): Dp =
        if (showsFloatingButton) FloatingButtonGap + DesignTokens.PrimaryButtonHeight + SnackbarGap else 0.dp
}
