package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.LedgerPage
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection

class LedgerWindowInvariantViolation(message: String) : IllegalStateException(message)

class LedgerWindow private constructor(
    val items: List<ExpenseEntity>,
    val newerCursor: LedgerCursor?,
    val olderCursor: LedgerCursor?,
    val newerEndReached: Boolean,
    val olderEndReached: Boolean,
    val maxItems: Int
) {
    fun merge(page: LedgerPage, direction: LedgerPageDirection): LedgerWindow {
        validatePage(page)
        if (page.items.isEmpty()) {
            return when (direction) {
                LedgerPageDirection.OLDER -> LedgerWindow(
                    items, newerCursor, olderCursor, newerEndReached, page.requestedEndReached, maxItems
                )
                LedgerPageDirection.NEWER -> LedgerWindow(
                    items, newerCursor, olderCursor, page.requestedEndReached, olderEndReached, maxItems
                )
            }
        }
        if (items.isEmpty()) return fromPage(page, maxItems)

        val existingIds = items.asSequence().map(ExpenseEntity::id).toHashSet()
        if (page.items.any { it.id in existingIds }) {
            throw LedgerWindowInvariantViolation("Ledger page overlaps the current window")
        }
        when (direction) {
            LedgerPageDirection.OLDER -> if (!isNewer(items.last(), page.items.first())) {
                throw LedgerWindowInvariantViolation("Older ledger page is not strictly after the current cursor")
            }
            LedgerPageDirection.NEWER -> if (!isNewer(page.items.last(), items.first())) {
                throw LedgerWindowInvariantViolation("Newer ledger page is not strictly before the current cursor")
            }
        }

        val combined = when (direction) {
            LedgerPageDirection.OLDER -> items + page.items
            LedgerPageDirection.NEWER -> page.items + items
        }
        val overflow = (combined.size - maxItems).coerceAtLeast(0)
        val visible = when (direction) {
            LedgerPageDirection.OLDER -> combined.drop(overflow)
            LedgerPageDirection.NEWER -> combined.dropLast(overflow)
        }
        return LedgerWindow(
            items = visible,
            newerCursor = visible.firstOrNull()?.toCursor(),
            olderCursor = visible.lastOrNull()?.toCursor(),
            newerEndReached = when (direction) {
                LedgerPageDirection.OLDER -> if (overflow > 0) false else newerEndReached
                LedgerPageDirection.NEWER -> page.requestedEndReached
            },
            olderEndReached = when (direction) {
                LedgerPageDirection.OLDER -> page.requestedEndReached
                LedgerPageDirection.NEWER -> if (overflow > 0) false else olderEndReached
            },
            maxItems = maxItems
        )
    }

    companion object {
        const val DEFAULT_MAX_ITEMS = 300

        fun empty(maxItems: Int = DEFAULT_MAX_ITEMS): LedgerWindow {
            require(maxItems > 0)
            return LedgerWindow(emptyList(), null, null, false, false, maxItems)
        }

        fun fromPage(
            page: LedgerPage,
            maxItems: Int = DEFAULT_MAX_ITEMS,
            newerEndReached: Boolean = true
        ): LedgerWindow {
            require(maxItems > 0)
            validatePage(page)
            if (page.items.size > maxItems) {
                throw LedgerWindowInvariantViolation("Initial ledger page exceeds the window limit")
            }
            return LedgerWindow(
                items = page.items,
                newerCursor = page.items.firstOrNull()?.toCursor(),
                olderCursor = page.items.lastOrNull()?.toCursor(),
                newerEndReached = newerEndReached,
                olderEndReached = page.requestedEndReached,
                maxItems = maxItems
            )
        }

        private fun validatePage(page: LedgerPage) {
            if (page.items.map(ExpenseEntity::id).toSet().size != page.items.size) {
                throw LedgerWindowInvariantViolation("Ledger page contains duplicate ids")
            }
            if (!page.items.zipWithNext().all { (newer, older) -> isNewer(newer, older) }) {
                throw LedgerWindowInvariantViolation("Ledger page order must be timestamp DESC, id DESC")
            }
            val expectedNewer = page.items.firstOrNull()?.toCursor()
            val expectedOlder = page.items.lastOrNull()?.toCursor()
            if (page.newerCursor != expectedNewer || page.olderCursor != expectedOlder) {
                throw LedgerWindowInvariantViolation("Ledger page cursors do not match visible rows")
            }
        }

        private fun isNewer(left: ExpenseEntity, right: ExpenseEntity): Boolean =
            left.timestamp > right.timestamp || (left.timestamp == right.timestamp && left.id > right.id)

        private fun ExpenseEntity.toCursor(): LedgerCursor = LedgerCursor(timestamp, id)
    }
}
