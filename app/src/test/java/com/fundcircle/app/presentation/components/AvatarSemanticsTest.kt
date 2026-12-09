package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class AvatarSemanticsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun avatarInitials_areNotReadOut() {
        rule.setContent { FundCircleTheme { Avatar(initials = "KA") } }

        rule.onNodeWithText("KA").assertDoesNotExist()
    }

    @Test
    fun avatarStackInitials_areNotReadOut() {
        rule.setContent { FundCircleTheme { AvatarStack(initials = listOf("NA", "RU")) } }

        rule.onNodeWithText("NA").assertDoesNotExist()
        rule.onNodeWithText("RU").assertDoesNotExist()
    }
}
