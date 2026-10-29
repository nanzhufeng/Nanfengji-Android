package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.*
import com.nanzhufeng.expensecapture.domain.ledger.query.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseRankingViewModelTest {
    @Test fun selectingSingleExpenseRankingUsesTheUnifiedBoundedQuery() = runTest {
        val repository = RankingRepository()
        val vm = AnalyticsViewModel(repository, ZoneId.of("Asia/Shanghai"), flowOf(LocalDate.of(2026,10,22)), StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        assertTrue(repository.requests.isEmpty())
        val mode = ChartMode.entries.singleOrNull { it.label == "单笔排行" }
        assertNotNull("图表类型必须提供单笔排行入口", mode)
        vm.updateChartMode(requireNotNull(mode)); advanceUntilIdle()
        assertEquals(1, repository.requests.size)
        assertEquals(ExpenseRankingRequest(), repository.requests.single().second)
    }

    @Test fun pageSortAndDateChangesUseLatestRequestAndKeepStateAcrossVisibility() = runTest {
        val repository = RankingRepository()
        val vm = AnalyticsViewModel(repository, ZoneId.of("Asia/Shanghai"), flowOf(LocalDate.of(2026,10,22)), StandardTestDispatcher(testScheduler))
        vm.updateChartMode(ChartMode.RANKING); advanceUntilIdle()
        vm.nextRankingPage(); advanceUntilIdle()
        assertEquals(50, vm.uiState.value.rankingRequest.offset)
        vm.updateRankingSort(ExpenseRankingSort.LOWEST_FIRST); advanceUntilIdle()
        assertEquals(0, vm.uiState.value.rankingRequest.offset)
        assertEquals(ExpenseRankingSort.LOWEST_FIRST, repository.requests.last().second.sort)
        vm.setActive(false); advanceUntilIdle()
        val reads = repository.requests.size
        vm.updateRange(ReportRange.CUSTOM, "2025-12-20", "2026-01-05"); advanceUntilIdle()
        assertEquals(reads, repository.requests.size)
        vm.setActive(true); advanceUntilIdle()
        val query = repository.requests.last().first
        assertEquals(LocalDate.of(2025,12,20).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(), query.startInclusive)
        assertEquals(LocalDate.of(2026,1,6).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(), query.endExclusive)
        assertEquals(ExpenseRankingSort.LOWEST_FIRST, vm.uiState.value.rankingRequest.sort)
        assertEquals(ChartMode.RANKING, vm.uiState.value.chartMode)
    }

    @Test fun failedRankingCanRetryAndLeavingRankingRestoresAggregateReads() = runTest {
        val repository = RankingRepository().apply { fail = true }
        val vm = AnalyticsViewModel(repository, ZoneId.of("Asia/Shanghai"), flowOf(LocalDate.of(2026,10,22)), StandardTestDispatcher(testScheduler))
        vm.updateChartMode(ChartMode.RANKING); advanceUntilIdle()
        assertEquals(AnalyticsReadStatus.ERROR, vm.uiState.value.status)
        repository.fail = false; vm.retryRanking(); advanceUntilIdle()
        assertEquals(AnalyticsReadStatus.READY, vm.uiState.value.status)
        vm.updateChartMode(ChartMode.BAR); advanceUntilIdle()
        val reads = repository.requests.size
        vm.updateBarMode(BarMode.SOURCE); advanceUntilIdle()
        assertEquals(reads, repository.requests.size)
        assertEquals(ChartMode.BAR, vm.uiState.value.chartMode)
    }

    private class RankingRepository : LedgerQueryRepository {
        val requests = mutableListOf<Pair<LedgerQuery, ExpenseRankingRequest>>()
        var fail = false
        override fun observeExpenseRanking(query: LedgerQuery, request: ExpenseRankingRequest): Flow<ExpenseRankingPage> {
            requests += query to request
            return flow {
                if (fail) error("fixture read failure")
                emit(ExpenseRankingPage(listOf(ExpenseEntity(
                    id = request.offset + 1L, amount = 99.0, timestamp = 1L, merchant = "合成", normalizedMerchant = "合成", rawText = "",
                    l1Category = com.nanzhufeng.expensecapture.domain.model.L1Category.FOOD,
                    region = com.nanzhufeng.expensecapture.domain.model.Region.CN,
                    source = com.nanzhufeng.expensecapture.domain.model.SourceType.MANUAL, confidence = 1.0,
                    eventType = com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE,
                    includedInSpending = true, dedupGroupId = "fixture:${request.offset}"
                )), request.offset == 0))
            }
        }
        override fun observeSummary(query: LedgerQuery) = flowOf(LedgerSummary())
        override fun observeBuckets(query: LedgerQuery, dimension: LedgerBucketDimension, zoneId: ZoneId) = flowOf(emptyList<LedgerBucket>())
        override fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> = error("Use the ranking read path")
        override fun observeSourceStatuses() = flowOf(emptyList<LedgerSourceStatus>())
        override suspend fun findExpense(id: Long): ExpenseEntity? = null
    }
}
