package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every modal sheet opens straight to full height, and stays open when its confirmValueChange says so. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SheetStateTest {

    @get:Rule
    val rule = createComposeRule()

    private lateinit var state: SheetState
    private var dismissed = 0

    private fun show(mayHide: Boolean = true) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                state = rememberFullSheetState(confirmValueChange = { it != SheetValue.Hidden || mayHide })
                ModalBottomSheet(onDismissRequest = { dismissed++ }, sheetState = state) {
                    // Short content: a sheet with a half-open stop would rest there.
                    Box(Modifier.fillMaxWidth().height(120.dp).testTag("content")) { Text("Content") }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun opensStraightToFullHeight_withNoHalfOpenStop() {
        show()

        assertThat(state.currentValue).isEqualTo(SheetValue.Expanded)
        assertThat(state.hasPartiallyExpandedState).isFalse()
    }

    @Test
    fun swipeDown_closesTheSheet() {
        show()

        rule.onNodeWithTag("content").performTouchInput { swipeDown() }
        rule.waitForIdle()

        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun swipeDown_whileHidingIsRefused_leavesTheSheetOpen() {
        show(mayHide = false)

        rule.onNodeWithTag("content").performTouchInput { swipeDown() }
        rule.waitForIdle()

        assertThat(dismissed).isEqualTo(0)
        assertThat(state.currentValue).isEqualTo(SheetValue.Expanded)
    }
}
