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
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {
    @Test
    fun genericDayModeLoadsContinuousRowsWithoutRestrictingToSpendingOrOpeningADay() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.updateGroupMode(LedgerGroupMode.DAY)
        runCurrent()

        assertEquals(1, repository.pageQueries.size)
        assertNull(repository.pageQueries.single().includedInSpending)
        assertNull(viewModel.uiState.value.expandedGroupKey)
        repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
        runCurrent()
        assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
        viewModel.updateGroupMode(LedgerGroupMode.MONTH)
        runCurrent()
        assertTrue(viewModel.uiState.value.window.items.isEmpty())
    }

    @Test
    fun retryRefreshRestoresLiveWindowAndKeepsCurrentRows() = runTest {
        val repository = FakeLedgerRepository().apply { failNextWindow = true }
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.updateSearchText("咖啡")
        runCurrent()
        repository.pageFlows.single().emit(page(3 downTo 1))
        runCurrent()
        assertTrue(viewModel.uiState.value.pageError!!.contains("刷新失败"))
        viewModel.retryPage()
        runCurrent()
        assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map { it.id })
        repository.windowFlows.single().emit(page(4 downTo 2))
        runCurrent()
        assertEquals(listOf(4L, 3L, 2L), viewModel.uiState.value.window.items.map { it.id })
        assertNull(viewModel.uiState.value.pageError)
    }

    @Test
    fun disposingReaderReleasesItsLiveDatabaseWindow() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.applyEntry(LedgerEntryFilters(100, 200, true, LedgerGroupMode.DAY, LedgerPresentationMode.FLAT_DAILY_SPENDING))
        runCurrent()
        repository.pageFlows.single().emit(page(1 downTo 1, endReached = true))
        runCurrent()
        val window = repository.windowFlows.single()
        assertEquals(1, window.subscriptionCount.value)
        viewModel.stopReads()
        viewModel.stopReads()
        runCurrent()
        assertEquals(0, window.subscriptionCount.value)
        window.emit(page(3 downTo 1, endReached = true))
        runCurrent()
        assertEquals(1, viewModel.uiState.value.window.items.size)
    }

    @Test
    fun deletingLastVisibleRowKeepsLiveWindowInsteadOfRestartingLoading() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.applyEntry(LedgerEntryFilters(100, 200, true, LedgerGroupMode.DAY, LedgerPresentationMode.FLAT_DAILY_SPENDING))
        repository.emitBase()
        runCurrent()
        repository.pageFlows.single().emit(page(1 downTo 1, endReached = true))
        runCurrent()
        repository.windowFlows.single().emit(page(1 until 1, endReached = true))
        runCurrent()
        repository.emitBase(recordCount = 0)
        runCurrent()
        assertEquals(1, repository.pageRequests.size)
        assertNull(viewModel.uiState.value.loadingDirection)
        repository.windowFlows.single().emit(page(2 downTo 1, endReached = true))
        runCurrent()
        assertEquals(2, viewModel.uiState.value.window.items.size)
    }

    @Test
    fun hiddenLedgerDefersAggregateAndResumesWithLatestRange() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"), initiallyActive = false)
        runCurrent()
        assertTrue(repository.summaryQueries.isEmpty())
        viewModel.setSummaryActive(true)
        runCurrent()
        assertEquals(1, repository.summaryQueries.size)
        viewModel.setSummaryActive(false)
        runCurrent()
        viewModel.updateDateRange(100, 200)
        runCurrent()
        assertEquals(1, repository.summaryQueries.size)
        viewModel.setSummaryActive(true)
        runCurrent()
        assertEquals(100L, repository.summaryQueries.last().startInclusive)
    }

    @Test
    fun searchStartsItsOwnWindowWithoutWaitingForAggregate() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.updateSearchText("咖啡")
        runCurrent()
        assertEquals("咖啡", repository.pageQueries.single().searchText)
    }

    @Test
    fun dailyPageFailureIsRetryableBeforeAggregateArrives() = runTest {
        val repository = FakeLedgerRepository().apply { failNextPage = true }
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.applyEntry(LedgerEntryFilters(100, 200, true, LedgerGroupMode.DAY, LedgerPresentationMode.FLAT_DAILY_SPENDING))
        runCurrent()
        assertTrue(viewModel.uiState.value.pageError != null)
        assertNull(viewModel.uiState.value.loadingDirection)
        viewModel.retryPage()
        runCurrent()
        assertEquals(2, repository.pageRequests.size)
        repository.pageFlows.single().emit(page(2 downTo 1, endReached = true))
        runCurrent()
        assertEquals(2, viewModel.uiState.value.window.items.size)
        assertNull(viewModel.uiState.value.pageError)
    }

    @Test
    fun visibleDailyRowsStartBeforeSlowAggregateQueriesFinish() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        viewModel.applyEntry(LedgerEntryFilters(100, 200, true, LedgerGroupMode.DAY, LedgerPresentationMode.FLAT_DAILY_SPENDING))
        runCurrent()
        assertEquals(1, repository.pageRequests.size)
        repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
        runCurrent()
        assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
        assertEquals(LedgerReadStatus.LOADING, viewModel.uiState.value.status)
        repository.emitBase()
        runCurrent()
        assertEquals(1, repository.pageRequests.size)
        assertEquals(3, viewModel.uiState.value.window.items.size)
    }

    @Test
    fun homeSpendingEntryUsesExactRangeAndSpendingOnlyQuery() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))

        viewModel.applyEntry(
            LedgerEntryFilters(
                startInclusive = 100L,
                endExclusive = 200L,
                includedInSpending = true,
                groupMode = LedgerGroupMode.DAY,
                presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
            )
        )
        repository.emitBase()
        advanceUntilIdle()

        val query = repository.summaryQueries.last()
        assertEquals(100L, query.startInclusive)
        assertEquals(200L, query.endExclusive)
        assertEquals(true, query.includedInSpending)
        assertEquals(LedgerBucketDimension.DAY, repository.bucketDimensions.last())
        assertEquals(LedgerPresentationMode.FLAT_DAILY_SPENDING, viewModel.uiState.value.presentationMode)
    }

    @Test
    fun flatDailySpendingEntryLoadsItsInitialBoundedWindowWithoutGroupExpansion() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))

        viewModel.applyEntry(
            LedgerEntryFilters(
                startInclusive = 100L,
                endExclusive = 200L,
                includedInSpending = true,
                groupMode = LedgerGroupMode.DAY,
                presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
            )
        )
        repository.emitBase()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.expandedGroupKey)
        assertEquals(null, repository.pageRequests.single().anchor)
        repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
        advanceUntilIdle()
        assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
    }

    @Test
    fun flatWindowReflectsDatabaseReemissionWithoutManualRefresh() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))

        viewModel.applyEntry(
            LedgerEntryFilters(
                startInclusive = 100L,
                endExclusive = 200L,
                includedInSpending = true,
                groupMode = LedgerGroupMode.DAY,
                presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
            )
        )
        repository.emitBase()
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
        advanceUntilIdle()

        repository.windowFlows.single().emit(page(4 downTo 1, endReached = true))
        advanceUntilIdle()

        assertEquals(listOf(4L, 3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
    }

    @Test
    fun flatWindowKeepsItsRowsWhenTheBaseReadReemits() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))

        viewModel.applyEntry(
            LedgerEntryFilters(
                startInclusive = 100L,
                endExclusive = 200L,
                includedInSpending = true,
                groupMode = LedgerGroupMode.DAY,
                presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
            )
        )
        repository.emitBase()
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
        advanceUntilIdle()

        repository.emitBase()
        advanceUntilIdle()

        assertEquals("汇总重发不能清空可见行", listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
        assertEquals("已有窗口不能再次创建分页流", 1, repository.pageFlows.size)
        repository.windowFlows.single().emit(page(4 downTo 1, endReached = true))
        advanceUntilIdle()
        assertEquals(listOf(4L, 3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
    }

    @Test
    fun keywordSearchLoadsOneFlatPaginatedResultSetAcrossAllDateGroups() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), ZoneId.of("UTC"))
        repository.emitBase()
        advanceUntilIdle()

        viewModel.updateSearchText(" 大东家 ")
        repository.emitBase()
        advanceUntilIdle()

        assertNull("搜索结果不应只展开某一个月份", viewModel.uiState.value.expandedGroupKey)
        assertEquals("大东家", repository.pageQueries.single().searchText)
        assertNull("搜索分页必须覆盖所有日期组", repository.pageQueries.single().startInclusive)
        assertNull(repository.pageQueries.single().endExclusive)
        assertNull(repository.pageRequests.single().anchor)

        repository.pageFlows.single().emit(page(100 downTo 51))
        advanceUntilIdle()
        viewModel.loadMore(LedgerPageDirection.OLDER)
        advanceUntilIdle()

        assertEquals("大东家", repository.pageQueries.last().searchText)
        assertNull(repository.pageQueries.last().startInclusive)
        assertEquals(LedgerPageDirection.OLDER, repository.pageRequests.last().direction)
    }

    @Test
    fun filtersAndGroupingOwnCompleteSummariesAndCancelExpandedWindow() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler))
        repository.emitBase()
        advanceUntilIdle()

        assertEquals(listOf("2026-07", "2026-06"), viewModel.uiState.value.groups.map { it.key })
        viewModel.expandGroup("2026-07")
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(50 downTo 1))
        advanceUntilIdle()
        assertEquals(50, viewModel.uiState.value.window.items.size)

        viewModel.updateSources(setOf(SourceType.ALIPAY))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.expandedGroupKey)
        assertTrue(viewModel.uiState.value.window.items.isEmpty())
        assertTrue(repository.summaryQueries.last().sources == setOf(SourceType.ALIPAY))

        repository.pageFlows.first().emit(page(100 downTo 51))
        advanceUntilIdle()
        assertTrue("旧查询迟到结果不得混入新窗口", viewModel.uiState.value.window.items.isEmpty())

        viewModel.updateEffectiveCategory(L1Category.TRANSPORT)
        viewModel.updateSearchText("  牛肉丸  ")
        viewModel.updateGroupMode(LedgerGroupMode.DAY)
        viewModel.updateDateRange(10L, 20L)
        repository.emitBase()
        advanceUntilIdle()
        val latest = repository.summaryQueries.last()
        assertEquals(10L, latest.startInclusive)
        assertEquals(20L, latest.endExclusive)
        assertEquals(L1Category.TRANSPORT, latest.effectiveCategory)
        assertEquals("牛肉丸", latest.searchText)
        assertEquals(LedgerBucketDimension.DAY, repository.bucketDimensions.last())
    }

    @Test
    fun groupedWindowKeepsItsRowsAfterLedgerDatabaseReemits() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler))
        repository.emitBase()
        advanceUntilIdle()
        viewModel.expandGroup("2026-07")
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(50 downTo 1))
        advanceUntilIdle()

        repository.emitBase()
        advanceUntilIdle()

        assertEquals(listOf(50L, 49L, 48L), viewModel.uiState.value.window.items.take(3).map(ExpenseEntity::id))
        assertEquals("展开窗口不能被汇总重发清空", 1, repository.pageFlows.size)
        repository.windowFlows.single().emit(
            page(50 downTo 1).copy(items = page(50 downTo 1).items.map { item ->
                item.copy(l2Category = "零食水果")
            })
        )
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.window.items.all { it.l2Category == "零食水果" })
    }

    @Test
    fun pageFailureKeepsCurrentWindowAndRetryUsesTheSameDirection() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler))
        repository.emitBase()
        advanceUntilIdle()
        viewModel.expandGroup("2026-07")
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(100 downTo 51))
        advanceUntilIdle()

        repository.failNextPage = true
        viewModel.loadMore(LedgerPageDirection.OLDER)
        advanceUntilIdle()
        assertEquals(50, viewModel.uiState.value.window.items.size)
        assertTrue(viewModel.uiState.value.pageError.orEmpty().contains("加载失败"))

        viewModel.retryPage()
        advanceUntilIdle()
        repository.pageFlows.last().emit(page(50 downTo 1, endReached = true))
        advanceUntilIdle()
        assertEquals((100 downTo 1).map(Int::toLong), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
        assertNull(viewModel.uiState.value.pageError)
        assertEquals(LedgerPageDirection.OLDER, repository.pageRequests.last().direction)
    }

    @Test
    fun refreshFailureKeepsSuccessfulDataAndCanRetry() = runTest {
        val repository = FakeLedgerRepository()
        val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler))
        repository.emitBase()
        advanceUntilIdle()
        viewModel.expandGroup("2026-07")
        advanceUntilIdle()
        repository.pageFlows.single().emit(page(50 downTo 1))
        advanceUntilIdle()

        repository.failNextSummary = true
        viewModel.retryRead()
        advanceUntilIdle()

        assertEquals(LedgerReadStatus.READY, viewModel.uiState.value.status)
        assertEquals(50, viewModel.uiState.value.window.items.size)
        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("读取失败"))

        viewModel.retryRead()
        advanceUntilIdle()
        assertEquals(LedgerReadStatus.READY, viewModel.uiState.value.status)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    private class FakeLedgerRepository : LedgerQueryRepository {
        val summaryQueries = mutableListOf<LedgerQuery>()
        val bucketDimensions = mutableListOf<LedgerBucketDimension>()
        val pageQueries = mutableListOf<LedgerQuery>()
        val pageRequests = mutableListOf<LedgerPageRequest>()
        val pageFlows = mutableListOf<MutableSharedFlow<LedgerPage>>()
        val windowRequests = mutableListOf<LedgerWindowRequest>()
        val windowFlows = mutableListOf<MutableSharedFlow<LedgerPage>>()
        private val summary = MutableSharedFlow<LedgerSummary>(replay = 1)
        private val buckets = MutableSharedFlow<List<LedgerBucket>>(replay = 1)
        var failNextPage = false
        var failNextSummary = false
        var failNextWindow = false

        suspend fun emitBase(recordCount: Int = 100) {
            summary.emit(LedgerSummary(recordCount = recordCount, spendingCny = 100.0))
            buckets.emit(
                listOf(
                    LedgerBucket("2026-07", 50, 50.0, 50.0, 0.0, 100L, 200L),
                    LedgerBucket("2026-06", 50, 50.0, 50.0, 0.0, 0L, 100L)
                )
            )
        }

        override fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> {
            pageQueries += query
            pageRequests += pageRequest
            if (failNextPage) {
                failNextPage = false
                return flow { throw IllegalStateException("boom") }
            }
            return MutableSharedFlow<LedgerPage>(extraBufferCapacity = 2).also(pageFlows::add)
        }

        override fun observeWindow(query: LedgerQuery, request: LedgerWindowRequest): Flow<LedgerPage> {
            windowRequests += request
            if (failNextWindow) {
                failNextWindow = false
                return flow { error("window boom") }
            }
            return MutableSharedFlow<LedgerPage>(extraBufferCapacity = 2).also(windowFlows::add)
        }

        override fun observeSummary(query: LedgerQuery): Flow<LedgerSummary> {
            summaryQueries += query
            if (failNextSummary) {
                failNextSummary = false
                return flow { throw IllegalStateException("summary boom") }
            }
            return summary
        }

        override fun observeBuckets(
            query: LedgerQuery,
            dimension: LedgerBucketDimension,
            zoneId: ZoneId
        ): Flow<List<LedgerBucket>> {
            bucketDimensions += dimension
            return buckets
        }

        override fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>> = flowOf(emptyList())
        override suspend fun findExpense(id: Long): ExpenseEntity? = null
    }

    private fun page(ids: IntProgression, endReached: Boolean = false): LedgerPage {
        val items = ids.map { id -> expense(id.toLong()) }
        return LedgerPage(
            items,
            items.firstOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            items.lastOrNull()?.let { LedgerCursor(it.timestamp, it.id) },
            endReached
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
