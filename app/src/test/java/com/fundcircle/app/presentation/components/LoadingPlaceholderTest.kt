package com.fundcircle.app.presentation.components

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.fundcircle.app.R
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
class LoadingPlaceholderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsNothingForTheFirstHalfSecond() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FundCircleTheme { LoadingPlaceholder() } }

        rule.mainClock.advanceTimeBy(400)

        // The (empty, silent) node is already there so that gaining "Loading" is an announced change.
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.common_loading)).assertDoesNotExist()
    }

    @Test
    fun showsThePlaceholderAfterHalfASecond() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FundCircleTheme { LoadingPlaceholder() } }

        rule.mainClock.advanceTimeBy(600)

        rule.onNodeWithContentDescription(rule.activity.getString(R.string.common_loading)).assertExists()
    }

    @Test
    fun thePlaceholder_isAnnouncedWhenItAppears() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FundCircleTheme { LoadingPlaceholder() } }
        rule.mainClock.advanceTimeBy(100)
        val before = rule.onNodeWithTag(LOADING_PLACEHOLDER_TAG).fetchSemanticsNode().id
        rule.mainClock.advanceTimeBy(500)

        val id = rule.onNodeWithTag(LOADING_PLACEHOLDER_TAG).fetchSemanticsNode().id
        // The same node TalkBack already knows changes, so the change is announced.
        assertThat(id).isEqualTo(before)
        fun find(view: View): View? = when {
            view.javaClass.simpleName == "AndroidComposeView" -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        val info = find(rule.activity.window.decorView)!!.accessibilityNodeProvider!!.createAccessibilityNodeInfo(id)!!
        assertThat(info.liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        assertThat(info.contentDescription?.toString()).isEqualTo(rule.activity.getString(R.string.common_loading))
    }
}
