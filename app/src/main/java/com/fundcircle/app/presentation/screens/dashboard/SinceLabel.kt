package com.fundcircle.app.presentation.screens.dashboard

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The label above Home's new entries: "Since earlier today", "Since yesterday", "Since Thursday"
 * within the week, then "Since 21 Nov" (with the year when it differs). Days are calendar days.
 */
object SinceLabel {

    private const val DAYS_SHOWN_AS_WEEKDAY = 6

    fun format(
        lastVisit: Long,
        now: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): UiText {
        val daysAgo = calendarDaysBetween(lastVisit, now, zone)
        val sameYear = year(lastVisit, zone) == year(now, zone)
        return when {
            daysAgo <= 0 -> UiText.StringResource(R.string.home_since_today)
            daysAgo == 1 -> UiText.StringResource(R.string.home_since_yesterday)
            daysAgo <= DAYS_SHOWN_AS_WEEKDAY -> UiText.StringResource(R.string.home_since_day, pattern("EEEE", zone, locale).format(Date(lastVisit)))
            sameYear -> UiText.StringResource(R.string.home_since_day, pattern("d MMM", zone, locale).format(Date(lastVisit)))
            else -> UiText.StringResource(R.string.home_since_day, pattern("d MMM yyyy", zone, locale).format(Date(lastVisit)))
        }
    }

    private fun startOfDay(timestamp: Long, zone: TimeZone): Calendar = Calendar.getInstance(zone).apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun calendarDaysBetween(from: Long, to: Long, zone: TimeZone): Int {
        val start = startOfDay(from, zone)
        val end = startOfDay(to, zone)
        var days = 0
        while (start.before(end)) { start.add(Calendar.DAY_OF_YEAR, 1); days++ }
        return days
    }

    private fun year(timestamp: Long, zone: TimeZone) = Calendar.getInstance(zone).apply { timeInMillis = timestamp }.get(Calendar.YEAR)

    private fun pattern(pattern: String, zone: TimeZone, locale: Locale) = SimpleDateFormat(pattern, locale).apply { timeZone = zone }
}
