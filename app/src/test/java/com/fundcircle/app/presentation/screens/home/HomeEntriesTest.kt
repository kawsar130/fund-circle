package com.fundcircle.app.presentation.screens.home

import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.testutil.aTransactionItem
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HomeEntriesTest {

    private fun entry(id: String, createdAt: Long, reversedAt: Long? = null, timestamp: Long = createdAt) = aTransactionItem(
        id = id, fundId = "f1", isExpense = false, title = id, amount = 1L, timestamp = timestamp,
        paymentMethod = PaymentMethod.CASH, isReversed = reversedAt != null, createdAt = createdAt, reversedAt = reversedAt
    )

    private val lastVisit = 1_000L

    @Test
    fun build_withoutLastVisit_marksNothingNew() {
        val recent = listOf(entry("a", 2_000L), entry("b", 500L))
        val result = HomeEntriesBuilder.build(recent = recent, changed = listOf(entry("a", 2_000L)), lastVisit = null)

        assertThat(result.sinceLastVisit).isEmpty()
        assertThat(result.hasMoreSinceLastVisit).isFalse()
        assertThat(result.earlier).isEqualTo(recent)
    }

    @Test
    fun build_entryCreatedAfterVisit_isNew() {
        val result = HomeEntriesBuilder.build(recent = emptyList(), changed = listOf(entry("a", 1_500L)), lastVisit = lastVisit)
        assertThat(result.sinceLastVisit.map { it.id }).containsExactly("a")
    }

    @Test
    fun build_reversalOfOldEntry_isNew() {
        val old = entry("old", createdAt = 10L, reversedAt = 2_000L)
        val result = HomeEntriesBuilder.build(recent = emptyList(), changed = listOf(old), lastVisit = lastVisit)
        assertThat(result.sinceLastVisit.map { it.id }).containsExactly("old")
    }

    @Test
    fun build_ignoresChangesBeforeTheVisit() {
        val result = HomeEntriesBuilder.build(recent = emptyList(), changed = listOf(entry("a", 900L)), lastVisit = lastVisit)
        assertThat(result.sinceLastVisit).isEmpty()
    }

    @Test
    fun build_newEntriesNeverRepeatInEarlier() {
        val fresh = entry("fresh", 1_500L)
        val older = entry("older", 500L)
        val result = HomeEntriesBuilder.build(recent = listOf(fresh, older), changed = listOf(fresh), lastVisit = lastVisit)

        assertThat(result.sinceLastVisit.map { it.id }).containsExactly("fresh")
        assertThat(result.earlier.map { it.id }).containsExactly("older")
    }

    @Test
    fun build_moreThanTen_capsAndFlagsMore() {
        val changed = (1..12).map { entry("n$it", 1_000L + it) }
        val recent = changed.takeLast(5)
        val result = HomeEntriesBuilder.build(recent = recent, changed = changed, lastVisit = lastVisit)

        assertThat(HomeEntriesBuilder.MAX_NEW).isEqualTo(10)
        assertThat(result.sinceLastVisit).hasSize(10)
        assertThat(result.hasMoreSinceLastVisit).isTrue()
        assertThat(result.earlier).isEmpty()
    }

    @Test
    fun build_sortsNewByLatestChange() {
        val reversedLate = entry("r", createdAt = 100L, reversedAt = 3_000L)
        val createdMid = entry("c", createdAt = 2_000L)
        val result = HomeEntriesBuilder.build(recent = emptyList(), changed = listOf(createdMid, reversedLate), lastVisit = lastVisit)
        assertThat(result.sinceLastVisit.map { it.id }).containsExactly("r", "c").inOrder()
    }

    @Test
    fun build_newRecentEntryOutsideTheCappedChangedList_isNotShownAsEarlier() {
        // The repository returns at most MAX_NEW + 1 changes, ranked by change time. Eleven later
        // reversals fill it; a deposit saved after the visit but changed earlier is left out of it.
        val reversals = (1..11).map { entry("r$it", createdAt = 10L + it, reversedAt = 5_000L + it) }
        val savedAfterVisit = entry("today", createdAt = 1_200L, timestamp = 9_999L)
        val recent = listOf(savedAfterVisit, entry("old", 500L))

        val result = HomeEntriesBuilder.build(recent = recent, changed = reversals, lastVisit = lastVisit)

        assertThat(result.earlier.map { it.id }).containsExactly("old")
        assertThat(result.hasMoreSinceLastVisit).isTrue()
    }
}
