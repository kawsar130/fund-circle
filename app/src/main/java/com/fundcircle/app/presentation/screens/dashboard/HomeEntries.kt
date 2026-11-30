package com.fundcircle.app.presentation.screens.dashboard

import com.fundcircle.app.domain.model.TransactionItem

/** Home's two lists: what changed since the last visit, and the rest of the recent entries. */
data class HomeEntries(
    val sinceLastVisit: List<TransactionItem> = emptyList(),
    val hasMoreSinceLastVisit: Boolean = false,
    val earlier: List<TransactionItem> = emptyList()
)

object HomeEntriesBuilder {

    /** At most this many new entries show on Home; the rest are in Activity. */
    const val MAX_NEW = 10

    /**
     * An entry is new when it was saved or reversed after [lastVisit]. Without a last visit
     * (first open on this device) nothing is new. New entries sort by their latest change and never
     * appear again under "Earlier", even when more than [MAX_NEW] exist.
     */
    fun build(recent: List<TransactionItem>, changed: List<TransactionItem>, lastVisit: Long?): HomeEntries {
        if (lastVisit == null) return HomeEntries(earlier = recent)

        // Recent entries count too: the changed list is capped, so a new entry can be missing from it.
        val new = (changed + recent)
            .filter { it.createdAt > lastVisit || (it.voidedAt ?: 0L) > lastVisit }
            .distinctBy { it.isExpense to it.id }
            .sortedWith(compareByDescending<TransactionItem> { maxOf(it.createdAt, it.voidedAt ?: 0L) }.thenByDescending { it.id })
        val newKeys = new.map { it.isExpense to it.id }.toSet()

        return HomeEntries(
            sinceLastVisit = new.take(MAX_NEW),
            hasMoreSinceLastVisit = new.size > MAX_NEW,
            earlier = recent.filterNot { (it.isExpense to it.id) in newKeys }
        )
    }
}
