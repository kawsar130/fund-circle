package com.fundcircle.app.presentation.screens.dashboard

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AnimatedSnackbarLiftTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun liftNow(): Float = rule.onNodeWithTag("lift").getUnclippedBoundsInRoot().let { it.bottom - it.top }.value

    @Test
    fun whenTheFloatingButtonAppears_theSnackbarGlidesUp_ratherThanJumping() {
        var shows by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.testTag("lift").width(10.dp).height(animatedSnackbarLift(shows))) }
        rule.mainClock.advanceTimeByFrame()
        val full = HomeLayout.snackbarLift(showsFloatingButton = true).value

        shows = true
        // With the clock paused, the write reaches Compose only once the snapshot is applied.
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(100)
        val partWay = liftNow()
        rule.mainClock.advanceTimeBy(300)

        assertThat(partWay).isGreaterThan(0f)
        assertThat(partWay).isLessThan(full)
        assertThat(liftNow()).isEqualTo(full)
    }
}
