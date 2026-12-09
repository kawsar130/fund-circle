package com.fundcircle.app.presentation.theme

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import com.fundcircle.app.MainActivity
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
class FundCircleThemeTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun windowBackground(): Int = (rule.activity.window.decorView.background as ColorDrawable).color

    @Test
    fun switchingTheme_recoloursTheWindowBackground() {
        var dark by mutableStateOf(true)
        rule.setContent { FundCircleTheme(darkTheme = dark) {} }
        rule.waitForIdle()
        assertThat(windowBackground()).isEqualTo(DarkColorScheme.background.toArgb())

        // Written on the UI thread and applied at once, so Compose sees it without depending on when
        // the global snapshot's apply notifications happen to run in a long test run.
        rule.runOnUiThread {
            dark = false
            Snapshot.sendApplyNotifications()
        }
        rule.waitForIdle()

        assertThat(windowBackground()).isEqualTo(LightColorScheme.background.toArgb())
    }

    @Test
    fun switchingTheme_flipsTheSystemBarIcons_andLeavesContrastToTheTheme() {
        var dark by mutableStateOf(true)
        rule.setContent { FundCircleTheme(darkTheme = dark) {} }
        rule.waitForIdle()
        val window = rule.activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertThat(bars.isAppearanceLightStatusBars).isFalse()
        assertThat(bars.isAppearanceLightNavigationBars).isFalse()
        assertThat(window.isNavigationBarContrastEnforced).isFalse()

        rule.runOnUiThread {
            dark = false
            Snapshot.sendApplyNotifications()
        }
        rule.waitForIdle()

        assertThat(bars.isAppearanceLightStatusBars).isTrue()
        assertThat(bars.isAppearanceLightNavigationBars).isTrue()
        assertThat(window.isNavigationBarContrastEnforced).isFalse()
    }

    @Test
    fun belowAndroid10_theNavigationBarKeepsAScrim_thatFollowsTheTheme() {
        // Robolectric here has only the Android 14 runtime, so the choice is tested as a function.
        assertThat(navigationBarScrim(dark = false, sdkInt = 28)).isEqualTo(LightNavigationScrim)
        assertThat(navigationBarScrim(dark = true, sdkInt = 28)).isEqualTo(DarkNavigationScrim)
        assertThat(navigationBarScrim(dark = false, sdkInt = 29)).isNull()
        assertThat(LightNavigationScrim).isNotEqualTo(0)
        assertThat(DarkNavigationScrim).isNotEqualTo(0)
    }

    @Test
    fun mainActivity_handlesAppearanceChangesItself_insteadOfRestarting() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)

        assertThat(info.configChanges and ActivityInfo.CONFIG_UI_MODE).isNotEqualTo(0)
    }
}
