package com.fundcircle.app.data.repository

import android.content.SharedPreferences
import com.fundcircle.app.core.security.AppPreferences
import com.fundcircle.app.domain.repository.LastVisitRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Stores last visits in plain app preferences: a timestamp is not sensitive. */
@Singleton
class LastVisitRepositoryImpl @Inject constructor(
    @AppPreferences private val prefs: SharedPreferences
) : LastVisitRepository {

    override fun lastVisit(fundId: String, userId: String): Long? {
        val key = key(fundId, userId)
        return if (prefs.contains(key)) prefs.getLong(key, 0L) else null
    }

    override fun markVisited(fundId: String, userId: String, at: Long) {
        prefs.edit().putLong(key(fundId, userId), at).apply()
    }

    private fun key(fundId: String, userId: String) = "last_visit_${userId}_$fundId"
}
