package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.repository.LedgerQuerySql
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerQueryDaoInstrumentedTest {
    private lateinit var database: AppDatabase
    private lateinit var dao: ExpenseDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.expenseDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun pageQueriesUseTimestampAndIdWithoutDuplicatesAcrossDirections() = runTest {
        val newestA = dao.insert(expense(timestamp = 3_000L, merchant = "new-a"))
        val newestB = dao.insert(expense(timestamp = 3_000L, merchant = "new-b"))
        val middleA = dao.insert(expense(timestamp = 2_000L, merchant = "middle-a"))
        val middleB = dao.insert(expense(timestamp = 2_000L, merchant = "middle-b"))
        val oldest = dao.insert(expense(timestamp = 1_000L, merchant = "old"))

        val first = dao.observeLedgerPage(
            LedgerQuerySql.page(LedgerQuery(), LedgerPageRequest(limit = 2)).asRoomQuery()
        ).first()
        assertEquals(listOf(newestB, newestA, middleB), first.map { it.id })

        val older = dao.observeLedgerPage(
            LedgerQuerySql.page(
                LedgerQuery(),
                LedgerPageRequest(
                    limit = 2,
                    anchor = LedgerCursor(timestamp = 3_000L, id = newestA),
                    direction = LedgerPageDirection.OLDER
                )
            ).asRoomQuery()
        ).first()
        assertEquals(listOf(middleB, middleA, oldest), older.map { it.id })

        val newer = dao.observeLedgerPage(
            LedgerQuerySql.page(
                LedgerQuery(),
                LedgerPageRequest(
                    limit = 2,
                    anchor = LedgerCursor(timestamp = 2_000L, id = middleA),
                    direction = LedgerPageDirection.NEWER
                )
            ).asRoomQuery()
        ).first()
        assertEquals(listOf(middleB, newestA, newestB), newer.map { it.id })
    }

    @Test
    fun summaryKeepsRawNetAmountsSeparatedByRegionAndEventSemantics() = runTest {
        dao.insert(expense(amount = 100.0, refundAmount = 20.0, region = Region.CN))
        dao.insert(expense(amount = 30.0, refundAmount = 50.0, region = Region.CN))
        dao.insert(expense(amount = 10.0, region = Region.HK))
        dao.insert(expense(amount = 200.0, eventType = EventType.INCOME, included = false))

        val rows = dao.observeLedgerSummary(
            LedgerQuerySql.summary(LedgerQuery()).asRoomQuery()
        ).first()

        assertEquals(
            80.0,
            rows.single {
                it.region == Region.CN && it.eventType == EventType.EXPENSE && it.includedInSpending
            }.netAmount,
            0.0
        )
        assertEquals(
            10.0,
            rows.single {
                it.region == Region.HK && it.eventType == EventType.EXPENSE && it.includedInSpending
            }.netAmount,
            0.0
        )
        assertEquals(
            200.0,
            rows.single { it.eventType == EventType.INCOME }.netAmount,
            0.0
        )
    }

    @Test
    fun sourceStatusesReturnCountAndLatestTimestampWithoutEntities() = runTest {
        dao.insert(expense(timestamp = 1_000L, source = SourceType.ALIPAY))
        dao.insert(expense(timestamp = 3_000L, source = SourceType.ALIPAY))
        dao.insert(expense(timestamp = 2_000L, source = SourceType.MANUAL))

        val statuses = dao.observeLedgerSourceStatuses().first().associateBy { it.source }

        assertEquals(2, statuses.getValue(SourceType.ALIPAY).recordCount)
        assertEquals(3_000L, statuses.getValue(SourceType.ALIPAY).latestTimestamp)
        assertEquals(1, statuses.getValue(SourceType.MANUAL).recordCount)
    }

    private fun expense(
        amount: Double = 12.0,
        refundAmount: Double = 0.0,
        merchant: String = "测试商户",
        timestamp: Long = 1_500L,
        region: Region = Region.CN,
        source: SourceType = SourceType.MANUAL,
        eventType: EventType = EventType.EXPENSE,
        included: Boolean = true
    ): ExpenseEntity = ExpenseEntity(
        amount = amount,
        refundAmount = refundAmount,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "",
        l1Category = L1Category.FOOD,
        l2Category = "正餐",
        region = region,
        timestamp = timestamp,
        source = source,
        confidence = 1.0,
        eventType = eventType,
        includedInSpending = included,
        dedupGroupId = "test:$merchant:$timestamp:$amount:$eventType"
    )
}
