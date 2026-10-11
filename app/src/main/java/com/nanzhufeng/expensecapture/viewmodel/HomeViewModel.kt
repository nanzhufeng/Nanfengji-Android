package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.repository.LedgerBucket
import com.nanzhufeng.expensecapture.data.repository.LedgerBucketDimension
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerDateRanges
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerRangePreset
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class HomeReadStatus {
    LOADING,
    READY,
    EMPTY,
    ERROR
}

data class HomeUiState(
    val currentDate: LocalDate,
    val status: HomeReadStatus = HomeReadStatus.LOADING,
    val todayTotal: Double = 0.0,
    val weekTotal: Double = 0.0,
    val monthTotal: Double = 0.0,
    val yearTotal: Double = 0.0,
    val calendarDailyAmounts: Map<LocalDate, Double> = emptyMap(),
    val currentMonthDailyAmounts: Map<LocalDate, Double> = emptyMap(),
    val pendingReviewCount: Int = 0,
    val errorMessage: String? = null
)

private data class HomeCalendarRange(
    val startDate: LocalDate,
    val endDate: LocalDate
)

private data class HomeBaseRead(
    val currentDate: LocalDate,
    val today: LedgerSummary,
    val week: LedgerSummary,
    val year: LedgerSummary,
    val all: LedgerSummary,
    val currentMonthBuckets: List<LedgerBucket>
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: LedgerQueryRepository,
    private val captureReviewRepository: CaptureReviewRepository? = null,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    currentDates: Flow<LocalDate> = currentDateFlow(zoneId),
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    initialDate: LocalDate = LocalDate.now(zoneId),
    initiallyActive: Boolean = true
) : ViewModel() {
    private val initialMonthStart = initialDate.withDayOfMonth(1)
    private val calendarRange = MutableStateFlow(
        HomeCalendarRange(initialMonthStart, initialMonthStart.withDayOfMonth(initialMonthStart.lengthOfMonth()))
    )
    private val _uiState = MutableStateFlow(HomeUiState(currentDate = initialDate))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val active = MutableStateFlow(initiallyActive)
    fun setActive(value: Boolean) { active.value = value }

    init {
        viewModelScope.launch(dispatcher) {
            active.flatMapLatest { visible ->
                if (!visible) return@flatMapLatest kotlinx.coroutines.flow.emptyFlow<HomeUiState>()
                val baseReads = currentDates.distinctUntilChanged().flatMapLatest(::observeBaseRead)
                val calendarReads = calendarRange.flatMapLatest { range ->
                    repository.observeBuckets(
                        query = spendingQuery(range.startDate, range.endDate),
                        dimension = LedgerBucketDimension.DAY,
                        zoneId = zoneId
                    )
                }
                combine(baseReads, calendarReads, captureReviewRepository?.observePendingCount() ?: flowOf(0)) { base, calendarBuckets, pendingCount ->
                    HomeUiState(
                        currentDate = base.currentDate,
                        status = if (base.all.recordCount == 0) HomeReadStatus.EMPTY else HomeReadStatus.READY,
                        todayTotal = base.today.spendingCny,
                        weekTotal = base.week.spendingCny,
                        monthTotal = base.currentMonthBuckets.sumOf { it.spendingCny },
                        yearTotal = base.year.spendingCny,
                        calendarDailyAmounts = calendarBuckets.toDailyAmounts(zoneId),
                        currentMonthDailyAmounts = base.currentMonthBuckets.toDailyAmounts(zoneId),
                        pendingReviewCount = pendingCount
                    )
                }.catch { error ->
                    emit(
                        _uiState.value.copy(
                            currentDate = _uiState.value.currentDate,
                            status = HomeReadStatus.ERROR,
                            errorMessage = error.message?.let { "读取失败：$it" } ?: "读取失败，请重试"
                        )
                    )
                }
            }.collect(_uiState)
        }
    }

    fun updateCalendarRange(startDate: LocalDate, endDate: LocalDate) {
        calendarRange.value = HomeCalendarRange(startDate, endDate)
    }

    private fun observeBaseRead(today: LocalDate): Flow<HomeBaseRead> {
        val todayRange = LedgerDateRanges.resolve(LedgerRangePreset.TODAY, today, zoneId)
        val weekRange = LedgerDateRanges.resolve(LedgerRangePreset.WEEK, today, zoneId)
        val yearRange = LedgerDateRanges.resolve(LedgerRangePreset.YEAR, today, zoneId)
        val monthRange = LedgerDateRanges.resolve(LedgerRangePreset.MONTH, today, zoneId)
        return combine(
            repository.observeSummary(spendingQuery(todayRange.startInclusive, todayRange.endExclusive)),
            repository.observeSummary(spendingQuery(weekRange.startInclusive, weekRange.endExclusive)),
            repository.observeSummary(spendingQuery(yearRange.startInclusive, yearRange.endExclusive)),
            repository.observeSummary(spendingQuery(null, null)),
            repository.observeBuckets(
                spendingQuery(monthRange.startInclusive, monthRange.endExclusive),
                LedgerBucketDimension.DAY,
                zoneId
            )
        ) { todaySummary, weekSummary, yearSummary, allSummary, monthBuckets ->
            HomeBaseRead(today, todaySummary, weekSummary, yearSummary, allSummary, monthBuckets)
        }
    }

    private fun spendingQuery(startDate: LocalDate, endDate: LocalDate): LedgerQuery =
        spendingQuery(
            startInclusive = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endExclusive = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        )

    private fun spendingQuery(startInclusive: Long?, endExclusive: Long?): LedgerQuery = LedgerQuery(
        startInclusive = startInclusive,
        endExclusive = endExclusive,
        eventTypes = setOf(EventType.EXPENSE),
        includedInSpending = true
    )
}

private fun List<LedgerBucket>.toDailyAmounts(zoneId: ZoneId): Map<LocalDate, Double> =
    mapNotNull { bucket ->
        bucket.startInclusive?.let { start ->
            Instant.ofEpochMilli(start).atZone(zoneId).toLocalDate() to bucket.spendingCny
        }
    }.toMap()
