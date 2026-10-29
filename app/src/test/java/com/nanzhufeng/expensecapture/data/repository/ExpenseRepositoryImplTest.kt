package com.nanzhufeng.expensecapture.data.repository

import androidx.sqlite.db.SupportSQLiteQuery
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerAmountFact
import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSourceStatusRow
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ExpenseRepositoryImplTest {
    @Test
    fun observeRecentDelegatesLimitToDao() {
        val dao = FakeExpenseDao()
        val repository = ExpenseRepositoryImpl(dao)

        repository.observeRecentExpenses(17)

        assertEquals(17, dao.recentLimit)
    }

    @Test
    fun listAllUsesExplicitSnapshotDaoCall() = runTest {
        val dao = FakeExpenseDao()
        val repository = ExpenseRepositoryImpl(dao)

        repository.listAll()

        assertEquals(true, dao.listedAll)
    }

    @Test
    fun findExpenseDelegatesIdToDao() = runTest {
        val expected = expense(id = 55L)
        val dao = FakeExpenseDao().apply { existing += expected }
        val repository = ExpenseRepositoryImpl(dao)

        val actual = repository.findExpense(55L)

        assertSame(expected, actual)
        assertEquals(55L, dao.findId)
    }

    private class FakeExpenseDao : ExpenseDao {
        override suspend fun pendingOneShotSourceReconciliationCount(): Int = 0
        override suspend fun reconcileOneShotCaptureSources(updatedAt: Long): Int =
            error("来源修正由真实 Room 回归覆盖")

        val existing = mutableListOf<ExpenseEntity>()
        var recentLimit: Int? = null
        var listedAll = false
        var findId: Long? = null

        override suspend fun countAll(): Int = existing.size
        override suspend fun deleteAll(): Int = error("read-only repository must not write")
        override suspend fun insert(expense: ExpenseEntity): Long = error("read-only repository must not write")
        override suspend fun update(expense: ExpenseEntity): Int = error("read-only repository must not write")
        override suspend fun findById(id: Long): ExpenseEntity? {
            findId = id
            return existing.firstOrNull { it.id == id }
        }
        override suspend fun updateRawTextIfUncorrected(id: Long, rawText: String, updatedAt: Long): Int =
            error("read-only repository must not write")
        override suspend fun findByImportEvidence(importEvidence: String): ExpenseEntity? = null
        override suspend fun delete(expense: ExpenseEntity) = error("read-only repository must not write")
        override suspend fun resolvePendingRate(
            currencyCode: String,
            startInclusive: Long,
            endExclusive: Long,
            cnyRate: Double,
            referenceEpochDay: Long,
            source: com.nanzhufeng.expensecapture.data.db.RateSource,
            resolvedStatus: com.nanzhufeng.expensecapture.data.db.RateStatus,
            pendingStatus: com.nanzhufeng.expensecapture.data.db.RateStatus,
            updatedAt: Long
        ): Int = error("read-only repository must not write")
        override suspend fun listIncludedExpenses(start: Long, end: Long): List<ExpenseEntity> = emptyList()
        override suspend fun listBySourceAndPeriod(
            source: SourceType,
            start: Long,
            end: Long
        ): List<ExpenseEntity> = emptyList()
        override suspend fun deleteUncorrectedBySourceAndPeriod(source: SourceType, start: Long, end: Long): Int =
            error("read-only repository must not write")
        override fun observeRecent(limit: Int): Flow<List<ExpenseEntity>> {
            recentLimit = limit
            return flowOf(existing.take(limit))
        }
        override fun observeLedgerPage(query: SupportSQLiteQuery): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observeLedgerAmountFacts(query: SupportSQLiteQuery): Flow<List<LedgerAmountFact>> = flowOf(emptyList())
        override fun observeLedgerCategoryFacts(query: SupportSQLiteQuery): Flow<List<LedgerCategoryFact>> = flowOf(emptyList())
        override fun observeLedgerSummary(query: SupportSQLiteQuery): Flow<List<LedgerSummaryRow>> = flowOf(emptyList())
        override fun observeLedgerSourceStatusesQuery(query: SupportSQLiteQuery): Flow<List<LedgerSourceStatusRow>> = flowOf(emptyList())
        override fun observeLedgerSourceStatuses(): Flow<List<LedgerSourceStatusRow>> = flowOf(emptyList())
        override suspend fun listAll(): List<ExpenseEntity> {
            listedAll = true
            return existing
        }
        override suspend fun listHistoricalAutomaticCorrectionsWithoutLearning(limit: Int): List<ExpenseEntity> = emptyList()
        override suspend fun clearCorrectionLearningRecovery(expenseId: Long): Int =
            error("read-only repository must not write")
        override suspend fun updateAppliedLearningReferences(expenseId: Long, ruleId: Long?, memoryId: Long?): Int =
            error("read-only repository must not write")
        override suspend fun findByDedupGroupId(dedupGroupId: String): ExpenseEntity? = null
        override suspend fun findSimilar(
            normalizedMerchant: String,
            minAmount: Double,
            maxAmount: Double,
            start: Long,
            end: Long,
            eventType: EventType,
            currencyCode: String
        ): ExpenseEntity? = null
        override suspend fun findUncorrectedAmountTimeCandidates(
            minAmount: Double,
            maxAmount: Double,
            start: Long,
            end: Long,
            targetTimestamp: Long,
            currencyCode: String,
            eventType: EventType
        ): List<ExpenseEntity> = emptyList()
        override suspend fun findAutomaticImageCandidatesByMerchantEvidence(
            source: SourceType,
            merchant: String,
            start: Long,
            end: Long
        ): List<ExpenseEntity> = emptyList()
        override suspend fun findRefundTarget(
            l1Category: L1Category,
            region: Region,
            normalizedMerchant: String,
            minAmount: Double,
            start: Long,
            end: Long,
            eventType: EventType
        ): ExpenseEntity? = null
    }

    private companion object {
        fun expense(id: Long): ExpenseEntity = ExpenseEntity(
            id = id,
            amount = 12.0,
            merchant = "测试商户",
            normalizedMerchant = "测试商户",
            rawText = "",
            l1Category = L1Category.FOOD,
            region = Region.CN,
            timestamp = 1_788_332_400_000L,
            source = SourceType.MANUAL,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "manual:$id"
        )
    }
}
