package com.fundcircle.app.presentation.components

import android.app.Dialog
import androidx.activity.ComponentActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** A sheet's own window takes its bar icons from the app's Appearance, also when it changes while open. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SheetBarsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var dark by mutableStateOf(true)

    private fun show() {
        rule.setContent {
            FundCircleTheme(darkTheme = dark) {
                ModalBottomSheet(onDismissRequest = {}) {
                    SheetBarsFollowTheme()
                    Text("Sheet")
                }
            }
        }
        rule.waitForIdle()
    }

    private fun sheetHasLightIcons(): Pair<Boolean, Boolean> {
        val dialog: Dialog = ShadowDialog.getLatestDialog()
        val window = dialog.window!!
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        return controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars
    }

    @Test
    fun aSheet_inTheDarkTheme_hasLightIcons() {
        // The phone is in light mode here, which is what the sheet would otherwise follow.
        dark = true
        show()

        assertThat(sheetHasLightIcons()).isEqualTo(false to false)
    }

    @Test
    fun aSheet_followsAThemeChange_whileOpen() {
        dark = false
        show()
        assertThat(sheetHasLightIcons()).isEqualTo(true to true)

        // Appearance switched to Dark while the sheet is open; the activity isn't recreated.
        dark = true
        rule.waitForIdle()

        assertThat(sheetHasLightIcons()).isEqualTo(false to false)
    }
}
