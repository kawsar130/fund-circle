package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WriteRejectionNoticeTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aRefusedChange_staysOnScreenUntilOk_thenTheNextOneShows() {
        val queue = mutableListOf(R.string.write_rejected_deposit, R.string.write_rejected_leave)
        var current by mutableStateOf<UiText?>(UiText.StringResource(queue.first()))
        rule.setContent {
            FundCircleTheme {
                WriteRejectionNotice(
                    notice = current,
                    onDismiss = {
                        queue.removeAt(0)
                        current = queue.firstOrNull()?.let { UiText.StringResource(it) }
                    }
                )
            }
        }

        rule.onNodeWithText(rule.activity.getString(R.string.write_rejected_deposit)).assertExists()
        rule.mainClock.advanceTimeBy(15_000)
        rule.onNodeWithText(rule.activity.getString(R.string.write_rejected_deposit)).assertExists()

        rule.onNodeWithText(rule.activity.getString(R.string.write_rejected_ok)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(rule.activity.getString(R.string.write_rejected_leave)).assertExists()
        assertThat(queue).containsExactly(R.string.write_rejected_leave)
    }

    @Test
    fun nothingRefused_showsNothing() {
        rule.setContent { FundCircleTheme { WriteRejectionNotice(notice = null, onDismiss = {}) } }

        rule.onNodeWithText(rule.activity.getString(R.string.write_rejected_ok)).assertDoesNotExist()
    }
}
