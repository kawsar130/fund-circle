package com.fundcircle.app.core.theme

import android.app.UiModeManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** What Android 12+ is told for each Appearance choice; SYSTEM must follow the phone again. */
@RunWith(RobolectricTestRunner::class)
class SystemAppNightModeTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uiModeManager = context.getSystemService(UiModeManager::class.java)

    private fun applied(mode: AppearanceMode): Int {
        SystemAppNightMode(context).apply(mode)
        return shadowOf(uiModeManager).applicationNightMode
    }

    @Test
    fun eachChoice_mapsToTheSystemNightMode() {
        assertThat(applied(AppearanceMode.DARK)).isEqualTo(UiModeManager.MODE_NIGHT_YES)
        assertThat(applied(AppearanceMode.LIGHT)).isEqualTo(UiModeManager.MODE_NIGHT_NO)
        assertThat(applied(AppearanceMode.SYSTEM)).isEqualTo(UiModeManager.MODE_NIGHT_AUTO)
    }
}
