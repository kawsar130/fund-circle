package com.fundcircle.app.core.common

import com.fundcircle.app.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class UiTextTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun nestedUiTextArgument_resolves() {
        val text = UiText.StringResource(R.string.entry_fact_date_time, UiText.StringResource(R.string.date_today), "15:45")
        assertThat(text.asString(context)).isEqualTo("Today at 15:45")
    }

    @Test
    fun plainArguments_stillWork() {
        assertThat(UiText.StringResource(R.string.entry_summary_deposit, "Nasrin Akter").asString(context)).isEqualTo("Deposit from Nasrin Akter")
    }
}
