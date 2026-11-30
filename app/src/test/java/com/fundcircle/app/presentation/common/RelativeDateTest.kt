package com.fundcircle.app.presentation.common

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Dates read "Today", "Yesterday", "24 Nov", then "24 Nov 2025" for other years (spec section 7). */
class RelativeDateTest {

    private val dhaka = TimeZone.getTimeZone("Asia/Dhaka")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(dhaka).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private fun format(timestamp: Long, now: Long) = RelativeDate.format(timestamp, now, dhaka, Locale.US)

    private val now = at(2026, 11, 30, 10, 0)

    @Test
    fun sameCalendarDay_isToday_evenAtMidnight() {
        assertThat(format(at(2026, 11, 30, 0, 0), now)).isEqualTo(UiText.StringResource(R.string.date_today))
    }

    @Test
    fun previousCalendarDay_isYesterday_evenOneMinuteBeforeMidnight() {
        assertThat(format(at(2026, 11, 29, 23, 59), now)).isEqualTo(UiText.StringResource(R.string.date_yesterday))
    }

    @Test
    fun earlierThisYear_isDayAndMonth() {
        assertThat(format(at(2026, 11, 24), now)).isEqualTo(UiText.DynamicString("24 Nov"))
    }

    @Test
    fun anotherYear_includesTheYear() {
        assertThat(format(at(2025, 11, 24), now)).isEqualTo(UiText.DynamicString("24 Nov 2025"))
    }

    @Test
    fun acrossNewYear_lastDayOfTheYearIsYesterday_andOlderDatesShowTheirYear() {
        val newYear = at(2027, 1, 1, 8, 0)
        assertThat(format(at(2026, 12, 31, 22, 0), newYear)).isEqualTo(UiText.StringResource(R.string.date_yesterday))
        assertThat(format(at(2026, 12, 24), newYear)).isEqualTo(UiText.DynamicString("24 Dec 2026"))
    }

    @Test
    fun laterThanNow_sameDay_isToday() {
        assertThat(format(at(2026, 11, 30, 18, 0), now)).isEqualTo(UiText.StringResource(R.string.date_today))
    }

    @Test
    fun laterThanNow_nextDay_isItsDate_notTomorrow() {
        assertThat(format(at(2026, 12, 1, 9, 0), now)).isEqualTo(UiText.DynamicString("1 Dec"))
    }
}
