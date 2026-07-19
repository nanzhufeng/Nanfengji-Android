package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerAmountFact
import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSourceStatusRow
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomLedgerQueryRepositoryTest {
    @Test
    fun olderPageTrimsLookaheadAndReturnsStableBoundaryCursors() = runTest {
        val data = FakeLedgerQueryDataSource().apply {
            pageRows = listOf(expense(5L, 500L), expense(4L, 400L), expense(3L, 300L))
        }
        val repository = RoomLedgerQueryRepository(data, UnconfinedTestDispatcher(testScheduler))

        val page = repository.observePage(LedgerQuery(), LedgerPageRequest(limit = 2)).first()

        assertEquals(listOf(5L, 4L), page.items.map { it.id })
        assertEquals(LedgerCursor(500L, 5L), page.newerCursor)
        assertEquals(LedgerCursor(400L, 4L), page.olderCursor)
        assertFalse(page.requestedEndReached)
    }

    @Test
    fun newerPageRestoresNewestFirstAfterAscendingDatabaseScan() = runTest {
        val data = FakeLedgerQueryDataSource().apply {
            pageRows = listOf(expense(2L, 200L), expense(3L, 300L), expense(4L, 400L))
        }
        val repository = RoomLedgerQueryRepository(data, UnconfinedTestDispatcher(testScheduler))

        val page = repository.observePage(
            LedgerQuery(),
            LedgerPageRequest(
                limit = 2,
                anchor = LedgerCursor(100L, 1L),
                direction = LedgerPageDirection.NEWER
            )
        ).first()

        assertEquals(listOf(3L, 2L), page.items.map { it.id })
        assertEquals(LedgerCursor(300L, 3L), page.newerCursor)
        assertEquals(LedgerCursor(200L, 2L), page.olderCursor)
        assertFalse(page.requestedEndReached)
    }

    @Test
    fun effectiveCategoryPageFiltersFactsBeforeMaterializingOnlyMatchingRows() = runTest {
        val foodStored = categoryFact(id = 5L, stored = L1Category.FOOD, l2 = "正餐", raw = "")
        val foodInferred = categoryFact(id = 4L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "奶茶")
        val transport = categoryFact(id = 3L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "滴滴打车")
        val data = FakeLedgerQueryDataSource().apply {
            categoryFacts = listOf(foodStored, foodInferred, transport)
            rowsById = listOf(expense(5L, 500L), expense(4L, 400L), expense(3L, 300L))
        }
        val repository = RoomLedgerQueryRepository(data, UnconfinedTestDispatcher(testScheduler))

        val page = repository.observePage(
            LedgerQuery(effectiveCategory = L1Category.FOOD),
            LedgerPageRequest(limit = 50)
        ).first()

        assertEquals(listOf(5L, 4L), data.lastMaterializedIds)
        assertEquals(listOf(5L, 4L), page.items.map { it.id })
        assertTrue(page.requestedEndReached)
    }

    @Test
    fun summaryUsesTheLockedRateCarriedByEachRawRow() = runTest {
        val data = FakeLedgerQueryDataSource().apply {
            summaryRows = listOf(
                LedgerSummaryRow(
                    Region.CN, EventType.EXPENSE, true, 10.0, 1,
                    currencyCode = "CNY", cnyRate = 1.0, rateStatus = RateStatus.RESOLVED
                ),
                LedgerSummaryRow(
                    Region.HK, EventType.EXPENSE, true, 10.0, 1,
                    currencyCode = "HKD", cnyRate = 0.85, rateStatus = RateStatus.RESOLVED
                )
            )
        }
        val repository = RoomLedgerQueryRepository(data, UnconfinedTestDispatcher(testScheduler))

        val summary = repository.observeSummary(LedgerQuery()).first()

        assertEquals(18.5, summary.spendingCny, 0.000_001)
        assertEquals(2, summary.recordCount)
    }

    @Test
    fun sourceStatusesDoNotMaterializeExpenses() = runTest {
        val data = FakeLedgerQueryDataSource().apply {
            sourceStatuses = listOf(LedgerSourceStatusRow(SourceType.ALIPAY, 7, 900L))
        }
        val repository = RoomLedgerQueryRepository(data, UnconfinedTestDispatcher(testScheduler))

        val statuses = repository.observeSourceStatuses().first()

        assertEquals(listOf(LedgerSourceStatus(SourceType.ALIPAY, 7, 900L)), statuses)
        assertEquals(0, data.pageCalls)
    }

    private class FakeLedgerQueryDataSource : LedgerQueryDataSource {
        var pageRows: List<ExpenseEntity> = emptyList()
        var amountFacts: List<LedgerAmountFact> = emptyList()
        var categoryFacts: List<LedgerCategoryFact> = emptyList()
        var summaryRows: List<LedgerSummaryRow> = emptyList()
        var sourceStatuses: List<LedgerSourceStatusRow> = emptyList()
        var rowsById: List<ExpenseEntity> = emptyList()
        var lastMaterializedIds: List<Long> = emptyList()
        var pageCalls = 0

        override fun observePage(statement: LedgerSqlStatement): Flow<List<ExpenseEntity>> {
            pageCalls += 1
            return flowOf(pageRows)
        }

        override fun observeAmountFacts(statement: LedgerSqlStatement): Flow<List<LedgerAmountFact>> =
            flowOf(amountFacts)

        override fun observeCategoryFacts(statement: LedgerSqlStatement): Flow<List<LedgerCategoryFact>> =
            flowOf(categoryFacts)

        override fun observeSummary(statement: LedgerSqlStatement): Flow<List<LedgerSummaryRow>> =
            flowOf(summaryRows)

        override fun observeSourceStatuses(): Flow<List<LedgerSourceStatusRow>> = flowOf(sourceStatuses)

        override fun observeRowsByIds(ids: List<Long>): Flow<List<ExpenseEntity>> {
            lastMaterializedIds = ids
            return flowOf(rowsById.filter { it.id in ids })
        }

        override suspend fun findById(id: Long): ExpenseEntity? = rowsById.firstOrNull { it.id == id }
    }

    private companion object {
        fun expense(id: Long, timestamp: Long): ExpenseEntity = ExpenseEntity(
            id = id,
            amount = 12.0,
            merchant = "测试商户$id",
            normalizedMerchant = "测试商户$id",
            rawText = "",
            l1Category = L1Category.FOOD,
            l2Category = "正餐",
            region = Region.CN,
            timestamp = timestamp,
            source = SourceType.MANUAL,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "test:$id"
        )

        fun categoryFact(
            id: Long,
            stored: L1Category,
            l2: String,
            raw: String
        ): LedgerCategoryFact = LedgerCategoryFact(
            id = id,
            amount = 12.0,
            refundAmount = 0.0,
            timestamp = id * 100L,
            region = Region.CN,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            source = SourceType.MANUAL,
            l1Category = stored,
            l2Category = l2,
            merchant = "测试商户$id",
            normalizedMerchant = "测试商户$id",
            rawText = raw
        )
    }
}
