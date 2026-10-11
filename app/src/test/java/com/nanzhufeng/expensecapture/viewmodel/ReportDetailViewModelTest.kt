package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.LedgerBucket
import com.nanzhufeng.expensecapture.data.repository.LedgerBucketDimension
import com.nanzhufeng.expensecapture.data.repository.LedgerPage
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSourceStatus
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.data.repository.LedgerWindowRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportDetailViewModelTest {
    @Test
    fun retryRefreshRestoresLiveRowsWithoutLosingWindow() = runTest {
        val repository = FakeDetailRepository().apply { failNextWindow = true }
        val viewModel = ReportDetailViewModel(repository, ReportDrilldown("明细", LedgerQuery()), StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.errorMessage!!.contains("刷新失败"))
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map { it.id })
        repository.windowFlows.single().emit(page(4 downTo 2))
        advanceUntilIdle()
        assertEquals(listOf(4L, 3L, 2L), viewModel.uiState.value.window.items.map { it.id })
        org.junit.Assert.assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun successfulRowsDoNotHideSummaryFailureAndRetryRestartsSummary() = runTest {
        val repository = FakeDetailRepository().apply { failNextSummary = true }
        val viewModel = ReportDetailViewModel(repository, ReportDrilldown("明细", LedgerQuery()), StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("summary boom"))
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(13_077, viewModel.uiState.value.totalCount)
        assertEquals(ReportDetailReadStatus.READY, viewModel.uiState.value.status)
        org.junit.Assert.assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun editorRoundTripsReuseReadersAndPoppingDetailReleasesThem() = runTest {
        val repository = FakeDetailRepository()
        val detail = ReportDrilldown("餐饮明细", LedgerQuery(effectiveCategory = L1Category.FOOD))
        val sessions = ReportDetailSessions(repository, StandardTestDispatcher(testScheduler))
        val original = sessions.get(1, detail)
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1))
        advanceUntilIdle()
        repeat(10) {
            sessions.retain(setOf(1)) // editor sits above the same detail
            org.junit.Assert.assertSame(original, sessions.get(1, detail))
        }
        assertEquals(1, repository.pageRequests.size)
        assertEquals(1, repository.windowFlows.single().subscriptionCount.value)
        sessions.retain(emptySet())
        advanceUntilIdle()
        assertEquals(0, repository.windowFlows.single().subscriptionCount.value)
    }
    @Test
    fun detailCountComesFromSummaryAndRowsStayWithinThreeHundred() = runTest {
        val repository = FakeDetailRepository()
        val detail = ReportDrilldown("餐饮明细", LedgerQuery(effectiveCategory = L1Category.FOOD))
        val viewModel = ReportDetailViewModel(repository, detail, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(600 downTo 551))
        advanceUntilIdle()

        repeat(6) { index ->
            viewModel.loadMore(LedgerPageDirection.OLDER)
            advanceUntilIdle()
            val start = 550 - index * 50
            repository.pageFlows.last().emit(page(start downTo start - 49))
            advanceUntilIdle()
        }

        assertEquals(13_077, viewModel.uiState.value.totalCount)
        assertEquals(300, viewModel.uiState.value.window.items.size)
        assertEquals(L1Category.FOOD, repository.summaryQuery.effectiveCategory)
        assertTrue(repository.pageRequests.all { it.limit == 50 })
    }

    @Test
    fun detailWindowReflectsDeletionWithoutManualRetry() = runTest {
        val repository = FakeDetailRepository()
        val detail = ReportDrilldown("餐饮明细", LedgerQuery(effectiveCategory = L1Category.FOOD))
        val viewModel = ReportDetailViewModel(repository, detail, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1))
        advanceUntilIdle()

        repository.windowFlows.single().emit(page(3 downTo 2))
        advanceUntilIdle()

        assertEquals(listOf(3L, 2L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
    }

    private class FakeDetailRepository : LedgerQueryRepository {
        lateinit var summaryQuery: LedgerQuery
        val pageRequests = mutableListOf<LedgerPageRequest>()
        val pageFlows = mutableListOf<MutableSharedFlow<LedgerPage>>()
        val windowFlows = mutableListOf<MutableSharedFlow<LedgerPage>>()
        var failNextSummary = false
        var failNextWindow = false

        override fun observeSummary(query: LedgerQuery): Flow<LedgerSummary> {
            summaryQuery = query
            if (failNextSummary) {
                failNextSummary = false
                return kotlinx.coroutines.flow.flow { error("summary boom") }
            }
            return flowOf(LedgerSummary(recordCount = 13_077, spendingCny = 99.0))
        }

        override fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> {
            pageRequests += pageRequest
            return MutableSharedFlow<LedgerPage>(extraBufferCapacity = 1).also(pageFlows::add)
        }

        override fun observeWindow(query: LedgerQuery, request: LedgerWindowRequest): Flow<LedgerPage> {
            if (failNextWindow) {
                failNextWindow = false
                return kotlinx.coroutines.flow.flow { error("window boom") }
            }
            return MutableSharedFlow<LedgerPage>(extraBufferCapacity = 1).also(windowFlows::add)
        }

        override fun observeBuckets(query: LedgerQuery, dimension: LedgerBucketDimension, zoneId: ZoneId): Flow<List<LedgerBucket>> =
            flowOf(emptyList())

        override fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>> = flowOf(emptyList())
        override suspend fun findExpense(id: Long): ExpenseEntity? = null
    }

    private fun page(ids: IntProgression): LedgerPage {
        val rows = ids.map { expense(it.toLong()) }
        return LedgerPage(
            rows,
            rows.firstOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            rows.lastOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            false
        )
    }

    private fun expense(id: Long) = ExpenseEntity(
        id = id,
        amount = id.toDouble(),
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "测试",
        l1Category = L1Category.FOOD,
        region = Region.CN,
        timestamp = id,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "row-$id"
    )
}
