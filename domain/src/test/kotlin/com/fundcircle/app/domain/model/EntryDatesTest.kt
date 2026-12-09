package com.fundcircle.app.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EntryDatesTest {

    @Test
    fun isInFuture_onlyWhenTheDateIsAfterNow() {
        val now = 1_700_000_000_000L
        assertThat(EntryDates.isInFuture(now + 1_000L, now)).isTrue()
        assertThat(EntryDates.isInFuture(now, now)).isFalse()
        assertThat(EntryDates.isInFuture(now - 1_000L, now)).isFalse()
    }
}
