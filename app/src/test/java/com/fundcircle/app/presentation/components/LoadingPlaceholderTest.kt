package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.fundcircle.app.presentation.theme.FundCircleTheme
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

        rule.onNodeWithTag(LOADING_PLACEHOLDER_TAG).assertDoesNotExist()
    }

    @Test
    fun showsThePlaceholderAfterHalfASecond() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FundCircleTheme { LoadingPlaceholder() } }

        rule.mainClock.advanceTimeBy(600)

        rule.onNodeWithTag(LOADING_PLACEHOLDER_TAG).assertExists()
    }
}
