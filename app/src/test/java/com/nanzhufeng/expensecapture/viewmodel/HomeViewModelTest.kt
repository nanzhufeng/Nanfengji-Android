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
import com.nanzhufeng.expensecapture.domain.model.EventType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 7, 15)

    @Test
    fun hiddenHomeDoesNotReadAndResumingReadsCurrentDateWithoutResettingCalendar() = runTest {
        val repository = FakeHomeLedgerQueryRepository(today, zone)
        val dates = MutableStateFlow(today)
        val viewModel = HomeViewModel(repository, zoneId = zone, currentDates = dates,
            dispatcher = StandardTestDispatcher(testScheduler), initiallyActive = false)
        advanceUntilIdle()
        assertTrue(repository.summaryQueries.isEmpty())
        viewModel.setActive(true)
        advanceUntilIdle()
        assertTrue(repository.summaryQueries.isNotEmpty())
        viewModel.setActive(false)
        advanceUntilIdle()
        val count = repository.summaryQueries.size
        dates.value = today.plusDays(1)
        advanceUntilIdle()
        assertEquals(count, repository.summaryQueries.size)
        viewModel.setActive(true)
        advanceUntilIdle()
        assertEquals(today.plusDays(1), viewModel.uiState.value.currentDate)
    }

    @Test
    fun stateCombinesTimeSummariesAndStructuredMonthlyBuckets() = runTest {
        val repository = FakeHomeLedgerQueryRepository(today, zone)
        val viewModel = HomeViewModel(
            repository = repository,
            zoneId = zone,
            currentDates = flowOf(today),
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        advanceUntilIdle()
        val state = viewModel.uiState.value

        assertEquals(HomeReadStatus.READY, state.status)
        assertEquals(10.0, state.todayTotal, 0.0)
        assertEquals(20.0, state.weekTotal, 0.0)
        assertEquals(12.0, state.monthTotal, 0.0)
        assertEquals(30.0, state.yearTotal, 0.0)
        assertEquals(7.0, state.calendarDailyAmounts.getValue(LocalDate.of(2026, 7, 2)), 0.0)
        assertEquals(5.0, state.currentMonthDailyAmounts.getValue(LocalDate.of(2026, 7, 1)), 0.0)
        assertTrue(repository.summaryQueries.all {
            it.eventTypes == setOf(EventType.EXPENSE) && it.includedInSpending == true
        })
    }

    @Test
    fun calendarRangeChangeUsesInclusiveLocalDatesAndExclusiveQueryEnd() = runTest {
        val repository = FakeHomeLedgerQueryRepository(today, zone)
        val viewModel = HomeViewModel(
            repository = repository,
            zoneId = zone,
            currentDates = flowOf(today),
            dispatcher = StandardTestDispatcher(testScheduler)
        )
        advanceUntilIdle()

        viewModel.updateCalendarRange(
            startDate = LocalDate.of(2025, 1, 1),
            endDate = LocalDate.of(2025, 12, 31)
        )
        advanceUntilIdle()

        assertTrue(repository.bucketQueries.any { query ->
            query.startInclusive == LocalDate.of(2025, 1, 1).startMillis(zone) &&
                query.endExclusive == LocalDate.of(2026, 1, 1).startMillis(zone)
        })
    }

    @Test
    fun emptyLedgerProducesSuccessfulEmptyState() = runTest {
        val repository = FakeHomeLedgerQueryRepository(today, zone, empty = true)
        val viewModel = HomeViewModel(
            repository = repository,
            zoneId = zone,
            currentDates = flowOf(today),
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        advanceUntilIdle()

        assertEquals(HomeReadStatus.EMPTY, viewModel.uiState.value.status)
        assertEquals(0.0, viewModel.uiState.value.monthTotal, 0.0)
    }

    @Test
    fun initialReadFailureIsVisibleAndDoesNotPretendToBeEmpty() = runTest {
        val repository = FakeHomeLedgerQueryRepository(today, zone, fail = true)
        val viewModel = HomeViewModel(
            repository = repository,
            zoneId = zone,
            currentDates = flowOf(today),
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        advanceUntilIdle()

        assertEquals(HomeReadStatus.ERROR, viewModel.uiState.value.status)
        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("读取失败"))
    }

    @Test
    fun crossingMidnightUpdatesTheDateEvenWhenTheVisibleAmountsAreEqual() = runTest {
        val currentDates = MutableStateFlow(today)
        val repository = FakeHomeLedgerQueryRepository(today, zone)
        val viewModel = HomeViewModel(
            repository = repository,
            zoneId = zone,
            currentDates = currentDates,
            dispatcher = StandardTestDispatcher(testScheduler)
        )
        advanceUntilIdle()
        assertEquals(today, viewModel.uiState.value.currentDate)

        val tomorrow = today.plusDays(1)
        currentDates.value = tomorrow
        advanceUntilIdle()

        assertEquals(tomorrow, viewModel.uiState.value.currentDate)
        assertTrue(repository.summaryQueries.any { it.startInclusive == tomorrow.startMillis(zone) })
    }

    private class FakeHomeLedgerQueryRepository(
        private val today: LocalDate,
        private val zoneId: ZoneId,
        private val empty: Boolean = false,
        private val fail: Boolean = false
    ) : LedgerQueryRepository {
        val summaryQueries = mutableListOf<LedgerQuery>()
        val bucketQueries = mutableListOf<LedgerQuery>()

        override fun observeSummary(query: LedgerQuery): Flow<LedgerSummary> {
            summaryQueries += query
            if (fail) return flow { throw IllegalStateException("读取失败") }
            val amount = when (query.startInclusive) {
                null -> 40.0
                today.startMillis(zoneId) -> 10.0
                today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                    .startMillis(zoneId) -> 20.0
                today.withDayOfYear(1).startMillis(zoneId) -> 30.0
                else -> 0.0
            }
            return flowOf(
                LedgerSummary(
                    recordCount = if (empty) 0 else 1,
                    spendingCny = if (empty) 0.0 else amount
                )
            )
        }

        override fun observeBuckets(
            query: LedgerQuery,
            dimension: LedgerBucketDimension,
            zoneId: ZoneId
        ): Flow<List<LedgerBucket>> {
            bucketQueries += query
            if (fail) return flow { throw IllegalStateException("读取失败") }
            if (empty) return flowOf(emptyList())
            return flowOf(
                listOf(
                    dayBucket(LocalDate.of(2026, 7, 1), 5.0, zoneId),
                    dayBucket(LocalDate.of(2026, 7, 2), 7.0, zoneId)
                )
            )
        }

        override fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> =
            error("home must not request entity pages")

        override fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>> =
            error("home must not request source statuses")

        override suspend fun findExpense(id: Long): ExpenseEntity? =
            error("home must not request entities")

        private fun dayBucket(date: LocalDate, amount: Double, zoneId: ZoneId) = LedgerBucket(
            key = date.toString(),
            recordCount = 1,
            spendingCny = amount,
            outflowCny = amount,
            incomeCny = 0.0,
            startInclusive = date.startMillis(zoneId),
            endExclusive = date.plusDays(1).startMillis(zoneId)
        )
    }

}

private fun LocalDate.startMillis(zoneId: ZoneId): Long =
    atStartOfDay(zoneId).toInstant().toEpochMilli()
