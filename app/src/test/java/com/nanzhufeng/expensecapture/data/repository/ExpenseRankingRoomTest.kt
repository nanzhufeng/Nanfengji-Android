package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExpenseRankingRoomTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: LedgerQueryRepository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = RoomLedgerQueryRepository(db.expenseDao(), Dispatchers.Unconfined)
    }
    @After fun cleanup() { db.close() }

    @Test fun ranksTheWholeLedgerBeforeTakingABoundedPage() = runBlocking {
        for (i in 1..65) db.expenseDao().insert(expense(i.toLong(), 1.0, i.toLong()))
        db.expenseDao().insert(expense(66, 900.0, 0))
        val page = repository.observeExpenseRanking(LedgerQuery(), ExpenseRankingRequest(limit = 2)).first()
        assertEquals(listOf(66L, 65L), page.items.map { it.id })
        assertTrue(page.hasNext)
    }

    @Test fun usesRefundedNetLockedRatesAndExcludesIneligibleRows() = runBlocking {
        val rows = listOf(
            expense(1, 100.0, 11).copy(refundAmount = 70.0),
            expense(2, 20.0, 12).copy(region = Region.US, currencyCode = "USD", cnyRate = 7.0),
            expense(3, 500.0, 13).copy(currencyCode = "HKD", cnyRate = 1.0, rateStatus = com.nanzhufeng.expensecapture.data.db.RateStatus.PENDING),
            expense(4, 900.0, 14).copy(eventType = EventType.INCOME),
            expense(5, 800.0, 15).copy(hiddenFromDefaultViews = true),
            expense(6, 700.0, 16).copy(includedInSpending = false),
            expense(7, 600.0, 17).copy(refundAmount = 600.0),
            expense(8, 2.0, 18).copy(refundAmount = -10.0),
            expense(9, 999.0, 20),
            expense(10, 999.0, 19).copy(cnyRate = Double.POSITIVE_INFINITY)
        )
        rows.forEach { db.expenseDao().insert(it) }
        val page = repository.observeExpenseRanking(
            LedgerQuery(startInclusive = 10, endExclusive = 20), ExpenseRankingRequest()
        ).first()
        assertEquals(listOf(2L, 1L, 8L), page.items.map { it.id })
        assertFalse(page.hasNext)
    }

    @Test fun stableTiesAndAscendingOrderSpanPagesWithoutDuplicates() = runBlocking {
        listOf(expense(1, 20.0, 1), expense(2, 20.0, 2), expense(3, 20.0, 2), expense(4, 5.0, 4))
            .forEach { db.expenseDao().insert(it) }
        val first = repository.observeExpenseRanking(LedgerQuery(), ExpenseRankingRequest(limit = 2)).first()
        val next = repository.observeExpenseRanking(LedgerQuery(), ExpenseRankingRequest(offset = 2, limit = 2)).first()
        assertEquals(listOf(3L, 2L), first.items.map { it.id })
        assertEquals(listOf(1L, 4L), next.items.map { it.id })
        assertTrue(first.hasNext); assertFalse(next.hasNext)
        val ascending = repository.observeExpenseRanking(LedgerQuery(), ExpenseRankingRequest(sort = ExpenseRankingSort.LOWEST_FIRST)).first()
        assertEquals(listOf(4L, 3L, 2L, 1L), ascending.items.map { it.id })
    }

    @Test fun privateVisibilityCannotBeUnlockedByTheCallerQuery() = runBlocking {
        db.expenseDao().insert(expense(1, 100.0, 1))
        db.expenseDao().insert(expense(2, 900.0, 2).copy(hiddenFromDefaultViews = true))
        val visibility = kotlinx.coroutines.flow.MutableStateFlow(com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility.DEFAULT)
        val guarded = RoomLedgerQueryRepository(db.expenseDao(), Dispatchers.Unconfined, visibility)
        val forged = LedgerQuery(visibility = com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility.FULL)
        assertEquals(listOf(1L), guarded.observeExpenseRanking(forged, ExpenseRankingRequest()).first().items.map { it.id })
        visibility.value = com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility.FULL
        assertEquals(listOf(2L,1L), guarded.observeExpenseRanking(LedgerQuery(), ExpenseRankingRequest()).first().items.map { it.id })
        visibility.value = com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility.DEFAULT
        assertEquals(listOf(1L), guarded.observeExpenseRanking(forged, ExpenseRankingRequest()).first().items.map { it.id })
    }

    @Test fun subcategoryRanksAcrossParentsAndMatchesTheFilteredBillList() = runBlocking {
        val sharedName = "同名子类"
        val rows = listOf(
            expense(1, 100.0, 11).copy(l2Category = sharedName, refundAmount = 40.0),
            expense(2, 20.0, 12).copy(
                l2Category = sharedName, region = Region.US, currencyCode = "USD", cnyRate = 7.0,
                rateStatus = RateStatus.RESOLVED
            ),
            expense(3, 80.0, 13).copy(l1Category = L1Category.TRANSPORT, l2Category = sharedName),
            expense(4, 30.0, 14).copy(l2Category = " "),
            expense(5, 500.0, 15).copy(l2Category = sharedName, hiddenFromDefaultViews = true),
            expense(6, 900.0, 20).copy(l2Category = sharedName),
            expense(7, 50.0, 16).copy(l2Category = sharedName, includedInSpending = false),
            expense(8, 50.0, 17).copy(l2Category = sharedName, eventType = EventType.INCOME)
        )
        rows.forEach { db.expenseDao().insert(it) }
        val query = LedgerQuery(
            startInclusive = 10, endExclusive = 20,
            eventTypes = setOf(EventType.EXPENSE), includedInSpending = true
        )
        val ranked = repository.observeBuckets(query, LedgerBucketDimension.SUBCATEGORY).first()
        assertEquals(
            listOf(
                CategoryChoice(L1Category.FOOD, sharedName) to 200.0,
                CategoryChoice(L1Category.TRANSPORT, sharedName) to 80.0,
                CategoryChoice(L1Category.FOOD, "") to 30.0
            ),
            ranked.map { it.subcategory to it.spendingCny }
        )
        assertEquals(
            repository.observeSummary(query).first().spendingCny,
            ranked.sumOf { it.spendingCny }, 0.001
        )
        val detail = query.copy(effectiveCategory = L1Category.FOOD, effectiveSubcategory = sharedName)
        assertEquals(listOf(2L, 1L), repository.observePage(detail, LedgerPageRequest()).first().items.map { it.id })
        assertEquals(listOf(2L, 1L), repository.observeWindow(detail, LedgerWindowRequest()).first().items.map { it.id })
        assertEquals(200.0, repository.observeSummary(detail).first().spendingCny, 0.001)
        val unspecified = detail.copy(effectiveSubcategory = "")
        assertEquals(listOf(4L), repository.observePage(unspecified, LedgerPageRequest()).first().items.map { it.id })
    }

    private fun expense(id: Long, amount: Double, time: Long) = ExpenseEntity(
        id = id, amount = amount, timestamp = time, merchant = "合成账单$id", normalizedMerchant = "合成账单$id",
        rawText = "", l1Category = L1Category.FOOD, l2Category = "外卖", region = Region.CN,
        source = SourceType.MANUAL, confidence = 1.0, eventType = EventType.EXPENSE,
        includedInSpending = true, dedupGroupId = "ranking-test:$id"
    )
}
