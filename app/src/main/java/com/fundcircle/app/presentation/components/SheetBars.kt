package com.fundcircle.app.presentation.components

import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.fundcircle.app.presentation.theme.LocalFundCircleDarkTheme

/**
 * Call inside a bottom sheet's content. The sheet has its own window, whose bar icons Material 3 sets
 * once, from the phone's mode. This sets them from the app's Appearance instead, and again whenever it
 * changes while the sheet is open (the screen recomposes rather than restarting).
 */
@Composable
fun SheetBarsFollowTheme() {
    val view = LocalView.current
    val lightIcons = !LocalFundCircleDarkTheme.current
    SideEffect {
        val window = view.sheetWindow() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (controller.isAppearanceLightStatusBars != lightIcons) controller.isAppearanceLightStatusBars = lightIcons
        if (controller.isAppearanceLightNavigationBars != lightIcons) controller.isAppearanceLightNavigationBars = lightIcons
    }
}

/** The window of the dialog this view is drawn in, or null outside one. */
private fun View.sheetWindow(): Window? =
    generateSequence(parent) { it.parent }.firstNotNullOfOrNull { (it as? DialogWindowProvider)?.window }
