package com.fundcircle.app.domain.model

/**
 * The date rule for entries: a deposit or expense can never be dated after now. The use cases
 * enforce it, and New entry checks it before saving. The rules allow 5 minutes of clock skew.
 */
object EntryDates {

    /** True when [timestamp] is after [now] (pass `Clock.now()`, never the device clock directly). */
    fun isInFuture(timestamp: Long, now: Long): Boolean = timestamp > now
}
