package com.fundcircle.app.domain.repository

/**
 * When a member last left a circle's Home, kept on this device only. Home marks entries saved or
 * reversed after this time as new.
 */
interface LastVisitRepository {
    /** The stored time in epoch milliseconds, or null before the first visit on this device. */
    fun lastVisit(fundId: String, userId: String): Long?

    fun markVisited(fundId: String, userId: String, at: Long)
}
