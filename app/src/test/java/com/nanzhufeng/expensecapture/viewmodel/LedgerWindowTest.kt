package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.LedgerPage
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerWindowTest {
    @Test
    fun initialAndBidirectionalPagesKeepStableNewestFirstOrder() {
        var window = LedgerWindow.fromPage(page(300 downTo 251))

        window = window.merge(page(250 downTo 201), LedgerPageDirection.OLDER)
        window = window.merge(page(350 downTo 301), LedgerPageDirection.NEWER)

        assertEquals((350 downTo 201).map(Int::toLong), window.items.map(ExpenseEntity::id))
        assertEquals(LedgerCursor(350, 350), window.newerCursor)
        assertEquals(LedgerCursor(201, 201), window.olderCursor)
    }

    @Test
    fun duplicateRowsAndUnstableSameTimestampOrderAreRejected() {
        val initial = LedgerWindow.fromPage(page(100 downTo 51))

        assertTrue(
            runCatching {
                initial.merge(page(listOf(51L, 50L, 49L)), LedgerPageDirection.OLDER)
            }.exceptionOrNull() is LedgerWindowInvariantViolation
        )
        assertTrue(
            runCatching {
                LedgerWindow.fromPage(page(listOf(9L, 10L), sharedTimestamp = 500L))
            }.exceptionOrNull() is LedgerWindowInvariantViolation
        )
    }

    @Test
    fun exceedingThreeHundredRowsEvictsTheFarEdgeInBrowseDirection() {
        var window = LedgerWindow.fromPage(page(600 downTo 551), maxItems = 300)
        for (start in listOf(550, 500, 450, 400, 350, 300)) {
            window = window.merge(page(start downTo start - 49), LedgerPageDirection.OLDER)
        }

        assertEquals(300, window.items.size)
        assertEquals(550L, window.items.first().id)
        assertEquals(251L, window.items.last().id)
        assertFalse(window.newerEndReached)

        window = window.merge(page(600 downTo 551), LedgerPageDirection.NEWER)

        assertEquals(300, window.items.size)
        assertEquals(600L, window.items.first().id)
        assertEquals(301L, window.items.last().id)
        assertFalse(window.olderEndReached)
    }

    private fun page(
        ids: IntProgression,
        endReached: Boolean = false
    ): LedgerPage = page(ids.map(Int::toLong), endReached = endReached)

    private fun page(
        ids: List<Long>,
        endReached: Boolean = false,
        sharedTimestamp: Long? = null
    ): LedgerPage {
        val items = ids.map { id -> expense(id, sharedTimestamp ?: id) }
        return LedgerPage(
            items = items,
            newerCursor = items.firstOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            olderCursor = items.lastOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            requestedEndReached = endReached
        )
    }

    private fun expense(id: Long, timestamp: Long) = ExpenseEntity(
        id = id,
        amount = id.toDouble(),
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "测试",
        l1Category = L1Category.FOOD,
        region = Region.CN,
        timestamp = timestamp,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "row-$id"
    )
}
