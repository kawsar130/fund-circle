package com.fundcircle.app.presentation.common

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Short dates for lists: "Today", "Yesterday", then "24 Nov" this year and "24 Nov 2025" for other
 * years. Days are calendar days in [zone]. A date later than now (a phone clock behind the server)
 * is never called "Tomorrow": it shows as Today when it is the same day, otherwise as its date.
 */
object RelativeDate {

    fun format(
        timestamp: Long,
        now: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): UiText {
        val day = calendar(timestamp, zone)
        val today = calendar(now, zone)
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

        return when {
            sameDay(day, today) -> UiText.StringResource(R.string.date_today)
            sameDay(day, yesterday) -> UiText.StringResource(R.string.date_yesterday)
            day.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> UiText.DynamicString(pattern("d MMM", zone, locale).format(Date(timestamp)))
            else -> UiText.DynamicString(pattern("d MMM yyyy", zone, locale).format(Date(timestamp)))
        }
    }

    private fun calendar(timestamp: Long, zone: TimeZone): Calendar =
        Calendar.getInstance(zone).apply { timeInMillis = timestamp }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun pattern(pattern: String, zone: TimeZone, locale: Locale) =
        SimpleDateFormat(pattern, locale).apply { timeZone = zone }
}
