package com.fundcircle.app.presentation.screens.dashboard

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** "Since …" above Home's new entries (spec 6.3). */
class SinceLabelTest {

    private val dhaka = TimeZone.getTimeZone("Asia/Dhaka")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(dhaka).apply { clear(); set(year, month - 1, day, hour, 0) }.timeInMillis

    private val now = at(2026, 11, 30, 10) // Monday

    private fun format(lastVisit: Long) = SinceLabel.format(lastVisit, now, dhaka, Locale.US)

    @Test
    fun sameDay_isEarlierToday() {
        assertThat(format(at(2026, 11, 30, 1))).isEqualTo(UiText.StringResource(R.string.home_since_today))
    }

    @Test
    fun dayBefore_isYesterday() {
        assertThat(format(at(2026, 11, 29, 23))).isEqualTo(UiText.StringResource(R.string.home_since_yesterday))
    }

    @Test
    fun withinTheWeek_isTheWeekday() {
        assertThat(format(at(2026, 11, 26))).isEqualTo(UiText.StringResource(R.string.home_since_day, "Thursday"))
    }

    @Test
    fun aWeekOrMore_isTheDate() {
        assertThat(format(at(2026, 11, 23))).isEqualTo(UiText.StringResource(R.string.home_since_day, "23 Nov"))
    }

    @Test
    fun anotherYear_includesTheYear() {
        assertThat(format(at(2025, 11, 21))).isEqualTo(UiText.StringResource(R.string.home_since_day, "21 Nov 2025"))
    }
}
