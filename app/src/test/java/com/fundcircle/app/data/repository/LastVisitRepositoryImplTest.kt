package com.fundcircle.app.data.repository

import com.fundcircle.app.testutil.InMemorySharedPreferences
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LastVisitRepositoryImplTest {

    @Test
    fun lastVisit_isNull_beforeAnyVisit() {
        assertThat(LastVisitRepositoryImpl(InMemorySharedPreferences()).lastVisit("f1", "u1")).isNull()
    }

    @Test
    fun markVisited_isReadBack_acrossInstances() {
        val prefs = InMemorySharedPreferences()
        LastVisitRepositoryImpl(prefs).markVisited("f1", "u1", at = 5_000L)

        assertThat(LastVisitRepositoryImpl(prefs).lastVisit("f1", "u1")).isEqualTo(5_000L)
    }

    @Test
    fun visits_areSeparatePerCircleAndPerUser() {
        val repository = LastVisitRepositoryImpl(InMemorySharedPreferences())
        repository.markVisited("f1", "u1", at = 1L)
        repository.markVisited("f2", "u1", at = 2L)
        repository.markVisited("f1", "u2", at = 3L)

        assertThat(repository.lastVisit("f1", "u1")).isEqualTo(1L)
        assertThat(repository.lastVisit("f2", "u1")).isEqualTo(2L)
        assertThat(repository.lastVisit("f1", "u2")).isEqualTo(3L)
    }
}
