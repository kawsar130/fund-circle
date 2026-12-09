package com.fundcircle.app

import android.content.ComponentName
import android.content.pm.ActivityInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The app has one MainActivity, so one navigation back stack. With the standard launch mode, a launch
 * whose intent differs from the one that started the task (adb, another app's "Open") stacks a second
 * MainActivity on top. Signing out then clears only the top copy: the copy underneath keeps the previous
 * account's screens, their cached data and their Firestore listeners, and Back brings them back.
 */
@RunWith(RobolectricTestRunner::class)
class MainActivityLaunchModeTest {

    @Test
    fun mainActivityIsSingleTask() {
        val app = RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        assertThat(info.launchMode).isEqualTo(ActivityInfo.LAUNCH_SINGLE_TASK)
    }
}
