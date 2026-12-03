package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.LedgerBucket
import com.nanzhufeng.expensecapture.data.repository.LedgerBucketDimension
import com.nanzhufeng.expensecapture.data.repository.LedgerPage
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSourceStatus
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModelTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 7, 15)

    @Test
    fun hiddenAnalyticsDefersQueriesAndResumesWithLatestFilters() = runTest {
        val repository = FakeAnalyticsRepository()
        val viewModel = AnalyticsViewModel(repository, zone, flowOf(today), StandardTestDispatcher(testScheduler), initiallyActive = false)
        advanceUntilIdle()
        assertEquals(AnalyticsReadStatus.LOADING, viewModel.uiState.value.status)
        assertTrue(repository.queries.isEmpty())
        viewModel.updateRange(ReportRange.MONTH)
        viewModel.setActive(true)
        advanceUntilIdle()
        assertEquals(AnalyticsReadStatus.READY, viewModel.uiState.value.status)
        assertEquals(ReportRange.MONTH, viewModel.uiState.value.range)
        viewModel.setActive(false)
        advanceUntilIdle()
        val reads = repository.queries.size
        repository.spending = 299.0
        viewModel.updateRange(ReportRange.YEAR)
        advanceUntilIdle()
        assertEquals(reads, repository.queries.size)
        assertEquals(AnalyticsReadStatus.LOADING, viewModel.uiState.value.status)
        viewModel.setActive(true)
        advanceUntilIdle()
        assertEquals(ReportRange.YEAR, viewModel.uiState.value.range)
        assertEquals(299.0, viewModel.uiState.value.totalCny, 0.0)
        assertEquals(AnalyticsReadStatus.READY, viewModel.uiState.value.status)
    }

    @Test
    fun mapsStructuredSummaryAndBucketsWithoutRequestingEntities() = runTest {
        val repository = FakeAnalyticsRepository()
        val viewModel = AnalyticsViewModel(
            repository,
            zone,
            flowOf(today),
            StandardTestDispatcher(testScheduler)
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnalyticsReadStatus.READY, state.status)
        assertEquals(151.6, state.totalCny, 0.001)
        assertEquals(5, state.recordCount)
        assertEquals(listOf("07-01" to 35.0, "07-02" to 116.6), state.dailyTrend)
        assertEquals(
            listOf(
                L1Category.SHOPPING.label to 86.6,
                L1Category.FOOD.label to 35.0,
                L1Category.TRANSPORT.label to 30.0
            ),
            state.categoryDistribution
        )
        viewModel.updateBarMode(BarMode.MERCHANT)
        advanceUntilIdle()
        assertEquals(10, viewModel.uiState.value.merchantRanking.size)
        assertEquals("商户1" to 20.0, viewModel.uiState.value.merchantRanking.first())
        viewModel.updateBarMode(BarMode.SOURCE)
        advanceUntilIdle()
        assertEquals(listOf("支付宝" to 151.6), viewModel.uiState.value.sourceRanking)
        viewModel.updateBarMode(BarMode.CURRENCY)
        advanceUntilIdle()
        assertEquals(listOf("港币" to 86.6, "人民币" to 65.0), viewModel.uiState.value.currencyDistribution)
        assertTrue(repository.queries.all {
            it.eventTypes == setOf(EventType.EXPENSE) && it.includedInSpending == true
        })
        assertEquals("每个维度只保留摘要、日趋势和当前维度三条观察链", 12, repository.queries.size)
    }

    @Test
    fun rangeAndDimensionStateUseOneHalfOpenQueryContract() = runTest {
        val repository = FakeAnalyticsRepository()
        val viewModel = AnalyticsViewModel(
            repository,
            zone,
            flowOf(today),
            StandardTestDispatcher(testScheduler)
        )
        advanceUntilIdle()

        viewModel.updateRange(ReportRange.CUSTOM, "2026-07-01", "2026-07-15")
        viewModel.updateChartMode(ChartMode.BAR)
        viewModel.updateBarMode(BarMode.SOURCE)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ChartMode.BAR, state.chartMode)
        assertEquals(BarMode.SOURCE, state.barMode)
        assertEquals(LocalDate.of(2026, 7, 1).startMillis(zone), state.query.startInclusive)
        assertEquals(LocalDate.of(2026, 7, 16).startMillis(zone), state.query.endExclusive)
    }

    @Test
    fun subcategorySelectionKeepsDateAndReturnsToFirstLevelInPie() = runTest {
        val repository = FakeAnalyticsRepository()
        val viewModel = AnalyticsViewModel(
            repository, zone, flowOf(today), StandardTestDispatcher(testScheduler)
        )
        viewModel.updateRange(ReportRange.MONTH)
        viewModel.updateBarMode(BarMode.SUBCATEGORY)
        advanceUntilIdle()
        val firstLevel = viewModel.uiState.value
        assertEquals(BarMode.CATEGORY, firstLevel.barMode)

        viewModel.updateChartMode(ChartMode.BAR)
        viewModel.updateBarMode(BarMode.SUBCATEGORY)
        advanceUntilIdle()
        val secondLevel = viewModel.uiState.value
        assertEquals(BarMode.SUBCATEGORY, secondLevel.barMode)
        assertEquals(firstLevel.query, secondLevel.query)
        val row = secondLevel.subcategoryDistribution.single()
        assertEquals("外卖", row.label)
        val detail = secondLevel.detailQuery(row.category)
        assertEquals(L1Category.FOOD, detail.effectiveCategory)
        assertEquals("外卖", detail.effectiveSubcategory)
        assertEquals(firstLevel.query.startInclusive, detail.startInclusive)

        viewModel.updateChartMode(ChartMode.PIE)
        advanceUntilIdle()
        val pie = viewModel.uiState.value
        assertEquals(BarMode.CATEGORY, pie.barMode)
        assertEquals(firstLevel.categoryDistribution, pie.categoryDistribution)
        assertTrue(pie.subcategoryDistribution.isEmpty())
    }

    @Test
    fun relativeRangeRebuildsWhenTheSharedAppDateCrossesMidnight() = runTest {
        val repository = FakeAnalyticsRepository()
        val currentDates = MutableStateFlow(today)
        val viewModel = AnalyticsViewModel(
            repository,
            zone,
            currentDates,
            StandardTestDispatcher(testScheduler)
        )
        viewModel.updateRange(ReportRange.TODAY)
        advanceUntilIdle()
        assertEquals(today.startMillis(zone), viewModel.uiState.value.query.startInclusive)

        val tomorrow = today.plusDays(1)
        currentDates.value = tomorrow
        advanceUntilIdle()

        assertEquals(tomorrow.startMillis(zone), viewModel.uiState.value.query.startInclusive)
    }

    private class FakeAnalyticsRepository : LedgerQueryRepository {
        val queries = mutableListOf<LedgerQuery>()
        var spending = 151.6

        override fun observeSummary(query: LedgerQuery): Flow<LedgerSummary> {
            queries += query
            return flowOf(LedgerSummary(recordCount = 5, spendingCny = spending))
        }

        override fun observeBuckets(
            query: LedgerQuery,
            dimension: LedgerBucketDimension,
            zoneId: ZoneId
        ): Flow<List<LedgerBucket>> {
            queries += query
            return flowOf(
                when (dimension) {
                    LedgerBucketDimension.DAY -> listOf(bucket("2026-07-02", 116.6), bucket("2026-07-01", 35.0))
                    LedgerBucketDimension.CATEGORY -> listOf(
                        bucket(L1Category.SHOPPING.name, 86.6),
                        bucket(L1Category.FOOD.name, 35.0),
                        bucket(L1Category.TRANSPORT.name, 30.0)
                    )
                    LedgerBucketDimension.SUBCATEGORY -> listOf(
                        bucket(L1Category.FOOD.name, 35.0).copy(subcategory = CategoryChoice(L1Category.FOOD, "外卖")),
                        bucket(L1Category.FOOD.name, 0.0).copy(subcategory = CategoryChoice(L1Category.FOOD, "烟酒茶"))
                    )
                    LedgerBucketDimension.MERCHANT -> (1..12).map { bucket("商户$it", 21.0 - it) }
                    LedgerBucketDimension.SOURCE -> listOf(bucket(SourceType.ALIPAY.name, 151.6))
                    LedgerBucketDimension.CURRENCY -> listOf(bucket(Region.HK.name, 86.6), bucket(Region.CN.name, 65.0))
                    else -> emptyList()
                }
            )
        }

        override fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> =
            error("analytics must not request entities")

        override fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>> = flowOf(emptyList())
        override suspend fun findExpense(id: Long): ExpenseEntity? = null

        private fun bucket(key: String, amount: Double) = LedgerBucket(key, 1, amount, amount, 0.0)
    }
}

private fun LocalDate.startMillis(zoneId: ZoneId): Long = atStartOfDay(zoneId).toInstant().toEpochMilli()
