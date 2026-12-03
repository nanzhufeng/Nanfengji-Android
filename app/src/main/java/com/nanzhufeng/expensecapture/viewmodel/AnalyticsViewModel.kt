package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.repository.LedgerBucket
import com.nanzhufeng.expensecapture.data.repository.ExpenseRankingPage
import com.nanzhufeng.expensecapture.data.repository.ExpenseRankingRequest
import com.nanzhufeng.expensecapture.data.repository.ExpenseRankingSort
import com.nanzhufeng.expensecapture.data.repository.LedgerBucketDimension
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerDateRanges
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerRangePreset
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

enum class ReportRange(val label: String) {
    TODAY("今天"),
    WEEK("本周"),
    MONTH("本月"),
    YEAR("本年"),
    ALL("全部"),
    CUSTOM("自定义")
}

enum class ChartMode(val label: String) {
    PIE("饼图"),
    BAR("条形图"),
    RANKING("单笔排行")
}

enum class BarMode(val label: String, val shortLabel: String) {
    CATEGORY("一级分类", "一级分类"),
    SUBCATEGORY("二级分类", "二级分类"),
    MERCHANT("历史交易分组", "交易分组"),
    SOURCE("平台排行", "平台"),
    CURRENCY("币种排行", "币种")
}

data class SubcategorySpending(val category: CategoryChoice, val amountCny: Double) {
    val label: String get() = category.l2.ifEmpty { "未细分" }
}

enum class AnalyticsReadStatus { LOADING, READY, EMPTY, ERROR }

data class AnalyticsUiState(
    val status: AnalyticsReadStatus = AnalyticsReadStatus.LOADING,
    val query: LedgerQuery = spendingQuery(),
    val range: ReportRange = ReportRange.ALL,
    val customStart: String = "",
    val customEnd: String = "",
    val chartMode: ChartMode = ChartMode.PIE,
    val barMode: BarMode = BarMode.CATEGORY,
    val recordCount: Int = 0,
    val totalCny: Double = 0.0,
    val pendingForeignRateCount: Int = 0,
    val dailyTrend: List<Pair<String, Double>> = emptyList(),
    val categoryDistribution: List<Pair<String, Double>> = emptyList(),
    val subcategoryDistribution: List<SubcategorySpending> = emptyList(),
    val merchantRanking: List<Pair<String, Double>> = emptyList(),
    val sourceRanking: List<Pair<String, Double>> = emptyList(),
    val currencyDistribution: List<Pair<String, Double>> = emptyList(),
    val rankingRequest: ExpenseRankingRequest = ExpenseRankingRequest(),
    val rankingPage: ExpenseRankingPage = ExpenseRankingPage(emptyList(), false),
    val errorMessage: String? = null
) {
    fun detailQuery(mode: BarMode, label: String): LedgerQuery = when (mode) {
        BarMode.CATEGORY -> copyQuery(effectiveCategory = L1Category.fromLabel(label))
        BarMode.SUBCATEGORY -> error("Subcategory drilldown requires a parent and child")
        BarMode.MERCHANT -> copyQuery(normalizedMerchant = label)
        BarMode.SOURCE -> copyQuery(sources = SourceType.entries.filter { it.displayLabel() == label }.toSet())
        BarMode.CURRENCY -> copyQuery(regions = Region.entries.filter { it.analyticsLabel() == label }.toSet())
    }

    fun detailQuery(category: CategoryChoice): LedgerQuery =
        query.copy(effectiveCategory = category.l1, effectiveSubcategory = category.l2)

    private fun copyQuery(
        sources: Set<SourceType> = query.sources,
        regions: Set<Region> = query.regions,
        effectiveCategory: L1Category? = query.effectiveCategory,
        normalizedMerchant: String? = query.normalizedMerchant
    ): LedgerQuery = query.copy(
        sources = sources,
        regions = regions,
        effectiveCategory = effectiveCategory,
        normalizedMerchant = normalizedMerchant
    )
}

private data class AnalyticsRangeSelection(
    val range: ReportRange,
    val customStart: String,
    val customEnd: String
)

private data class AnalyticsBuckets(
    val summary: LedgerSummary,
    val days: List<LedgerBucket>,
    val dimension: List<LedgerBucket>,
    val ranking: ExpenseRankingPage? = null
)

private data class AnalyticsRequest(
    val selection: AnalyticsRangeSelection,
    val barMode: BarMode,
    val today: LocalDate,
    val ranking: ExpenseRankingRequest? = null,
    val revision: Int = 0
)

private data class AnalyticsRankingSelection(
    val enabled: Boolean = false,
    val request: ExpenseRankingRequest = ExpenseRankingRequest(),
    val revision: Int = 0
)

private sealed interface AnalyticsRead {
    data class Success(
        val request: AnalyticsRequest,
        val query: LedgerQuery,
        val data: AnalyticsBuckets
    ) : AnalyticsRead

    data class Failure(val request: AnalyticsRequest, val error: Throwable) : AnalyticsRead
}

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val repository: LedgerQueryRepository,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    currentDates: Flow<LocalDate> = currentDateFlow(zoneId),
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    initiallyActive: Boolean = true
) : ViewModel() {
    private val selection = MutableStateFlow(AnalyticsRangeSelection(ReportRange.ALL, "", ""))
    private val barModes = MutableStateFlow(BarMode.CATEGORY)
    private val rankingSelection = MutableStateFlow(AnalyticsRankingSelection())
    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    private val active = MutableStateFlow(initiallyActive)
    fun setActive(value: Boolean) { active.value = value }

    init {
        viewModelScope.launch(dispatcher) {
            active.flatMapLatest { visible ->
                if (!visible) return@flatMapLatest kotlinx.coroutines.flow.emptyFlow<AnalyticsRead>()
                combine(selection, barModes, currentDates, rankingSelection) { range, barMode, currentDate, ranking ->
                    AnalyticsRequest(range, barMode, currentDate, ranking.request.takeIf { ranking.enabled }, ranking.revision)
                }.distinctUntilChanged().flatMapLatest(::observeRequest)
            }.collect(::applyRead)
        }
    }

    fun updateRange(range: ReportRange, customStart: String = "", customEnd: String = "") {
        val next = AnalyticsRangeSelection(range, customStart, customEnd)
        if (next == selection.value) return
        _uiState.value = _uiState.value.copy(
            status = AnalyticsReadStatus.LOADING,
            range = range,
            customStart = customStart,
            customEnd = customEnd,
            errorMessage = null
        )
        changeRankingRequest(rankingSelection.value.request.copy(offset = 0))
        selection.value = next
    }

    fun updateChartMode(mode: ChartMode) {
        val nextBarMode = if (mode != ChartMode.BAR && barModes.value == BarMode.SUBCATEGORY) {
            BarMode.CATEGORY
        } else barModes.value
        val changedReadPath = (mode == ChartMode.RANKING) != rankingSelection.value.enabled ||
            nextBarMode != barModes.value
        _uiState.value = _uiState.value.copy(
            chartMode = mode,
            barMode = nextBarMode,
            status = if (changedReadPath) AnalyticsReadStatus.LOADING else _uiState.value.status,
            errorMessage = null
        )
        rankingSelection.value = rankingSelection.value.copy(enabled = mode == ChartMode.RANKING)
        barModes.value = nextBarMode
    }

    fun retryRanking() {
        if (rankingSelection.value.enabled) {
            _uiState.value = _uiState.value.copy(status = AnalyticsReadStatus.LOADING, errorMessage = null)
            rankingSelection.value = rankingSelection.value.copy(revision = rankingSelection.value.revision + 1)
        }
    }

    fun updateRankingSort(sort: ExpenseRankingSort) {
        if (sort != rankingSelection.value.request.sort) {
            changeRankingRequest(ExpenseRankingRequest(sort = sort))
        }
    }

    fun previousRankingPage() {
        val request = rankingSelection.value.request
        if (rankingSelection.value.enabled && _uiState.value.status != AnalyticsReadStatus.LOADING && request.offset > 0) {
            changeRankingRequest(request.copy(offset = (request.offset - request.limit).coerceAtLeast(0)))
        }
    }

    fun nextRankingPage() {
        val request = rankingSelection.value.request
        if (rankingSelection.value.enabled && _uiState.value.status != AnalyticsReadStatus.LOADING && _uiState.value.rankingPage.hasNext) {
            changeRankingRequest(request.copy(offset = request.offset + request.limit))
        }
    }

    private fun changeRankingRequest(request: ExpenseRankingRequest) {
        if (request == rankingSelection.value.request) return
        _uiState.value = _uiState.value.copy(rankingRequest = request, status = AnalyticsReadStatus.LOADING, errorMessage = null)
        rankingSelection.value = rankingSelection.value.copy(request = request)
    }

    private fun isCurrent(request: AnalyticsRequest): Boolean =
        request.selection == selection.value && request.barMode == barModes.value && request.revision == rankingSelection.value.revision &&
            request.ranking == rankingSelection.value.request.takeIf { rankingSelection.value.enabled }

    fun updateBarMode(mode: BarMode) {
        if (mode == barModes.value || (mode == BarMode.SUBCATEGORY && _uiState.value.chartMode != ChartMode.BAR)) return
        _uiState.value = _uiState.value.copy(barMode = mode, status = AnalyticsReadStatus.LOADING, errorMessage = null)
        barModes.value = mode
    }

    private fun observeRequest(request: AnalyticsRequest): Flow<AnalyticsRead> {
        val query = request.selection.toQuery(request.today, zoneId)
        if (request.ranking != null) {
            return combine(repository.observeSummary(query), repository.observeExpenseRanking(query, request.ranking)) { summary, page ->
                AnalyticsRead.Success(request, query, AnalyticsBuckets(summary, emptyList(), emptyList(), page)) as AnalyticsRead
            }.catch { emit(AnalyticsRead.Failure(request, it)) }
        }
        return combine(
            repository.observeSummary(query),
            repository.observeBuckets(query, LedgerBucketDimension.DAY, zoneId),
            repository.observeBuckets(query, request.barMode.bucketDimension(), zoneId)
        ) { summary, days, dimension ->
            AnalyticsRead.Success(
                request,
                query,
                AnalyticsBuckets(
                    summary = summary,
                    days = days,
                    dimension = dimension
                )
            ) as AnalyticsRead
        }.catch { emit(AnalyticsRead.Failure(request, it)) }
    }

    private fun applyRead(read: AnalyticsRead) {
        when (read) {
            is AnalyticsRead.Success -> {
                if (!isCurrent(read.request)) return
                val data = read.data
                if (data.ranking?.items?.isEmpty() == true && (read.request.ranking?.offset ?: 0) > 0) {
                    val request = requireNotNull(read.request.ranking)
                    changeRankingRequest(request.copy(offset = (request.offset - request.limit).coerceAtLeast(0)))
                    return
                }
                val categoryRows = if (read.request.barMode == BarMode.CATEGORY) data.dimension.mapNotNull { bucket ->
                    runCatching { L1Category.valueOf(bucket.key).label }.getOrNull()?.let { it to bucket.spendingCny }
                } else emptyList()
                val merchantRows = if (read.request.barMode == BarMode.MERCHANT) {
                    data.dimension.take(10).map { it.key to it.spendingCny }
                } else emptyList()
                val sourceRows = if (read.request.barMode == BarMode.SOURCE) data.dimension.mapNotNull { bucket ->
                    SourceType.entries.firstOrNull { it.name == bucket.key }?.displayLabel()?.let { it to bucket.spendingCny }
                } else emptyList()
                val currencyRows = if (read.request.barMode == BarMode.CURRENCY) data.dimension.mapNotNull { bucket ->
                    Region.entries.firstOrNull { it.name == bucket.key }?.analyticsLabel()?.let { it to bucket.spendingCny }
                } else emptyList()
                _uiState.value = _uiState.value.copy(
                    status = if (data.ranking?.items?.isEmpty() ?: (data.summary.recordCount == 0)) AnalyticsReadStatus.EMPTY else AnalyticsReadStatus.READY,
                    query = read.query,
                    range = read.request.selection.range,
                    customStart = read.request.selection.customStart,
                    customEnd = read.request.selection.customEnd,
                    barMode = read.request.barMode,
                    recordCount = data.summary.recordCount,
                    totalCny = data.summary.spendingCny,
                    pendingForeignRateCount = data.summary.pendingForeignRateCount,
                    dailyTrend = data.days.sortedBy(LedgerBucket::key).map { it.key.dayLabel() to it.spendingCny },
                    categoryDistribution = categoryRows,
                    subcategoryDistribution = if (read.request.barMode == BarMode.SUBCATEGORY) {
                        data.dimension.mapNotNull { bucket ->
                            val category = bucket.subcategory ?: return@mapNotNull null
                            if (bucket.spendingCny > 0.0) SubcategorySpending(category, bucket.spendingCny) else null
                        }
                    } else emptyList(),
                    merchantRanking = merchantRows,
                    sourceRanking = sourceRows,
                    currencyDistribution = currencyRows,
                    rankingRequest = rankingSelection.value.request,
                    rankingPage = data.ranking ?: ExpenseRankingPage(emptyList(), false),
                    errorMessage = null
                )
            }
            is AnalyticsRead.Failure -> if (
                isCurrent(read.request)
            ) {
                _uiState.value = _uiState.value.copy(
                    status = AnalyticsReadStatus.ERROR,
                    errorMessage = "读取失败：${read.error.message ?: read.error.javaClass.simpleName}"
                )
            }
        }
    }
}

private fun BarMode.bucketDimension(): LedgerBucketDimension = when (this) {
    BarMode.CATEGORY -> LedgerBucketDimension.CATEGORY
    BarMode.SUBCATEGORY -> LedgerBucketDimension.SUBCATEGORY
    BarMode.MERCHANT -> LedgerBucketDimension.MERCHANT
    BarMode.SOURCE -> LedgerBucketDimension.SOURCE
    BarMode.CURRENCY -> LedgerBucketDimension.CURRENCY
}

private fun AnalyticsRangeSelection.toQuery(today: LocalDate, zoneId: ZoneId): LedgerQuery {
    val bounds = when (range) {
        ReportRange.ALL -> null to null
        ReportRange.TODAY -> LedgerDateRanges.resolve(LedgerRangePreset.TODAY, today, zoneId).toPair()
        ReportRange.WEEK -> LedgerDateRanges.resolve(LedgerRangePreset.WEEK, today, zoneId).toPair()
        ReportRange.MONTH -> LedgerDateRanges.resolve(LedgerRangePreset.MONTH, today, zoneId).toPair()
        ReportRange.YEAR -> LedgerDateRanges.resolve(LedgerRangePreset.YEAR, today, zoneId).toPair()
        ReportRange.CUSTOM -> {
            val start = runCatching { LocalDate.parse(customStart) }.getOrNull()
                ?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()
            val end = runCatching { LocalDate.parse(customEnd) }.getOrNull()
                ?.plusDays(1)?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()
            start to end
        }
    }
    return spendingQuery(bounds.first, bounds.second)
}

private fun com.nanzhufeng.expensecapture.domain.ledger.query.LedgerDateRange.toPair(): Pair<Long?, Long?> =
    startInclusive to endExclusive

private fun spendingQuery(startInclusive: Long? = null, endExclusive: Long? = null) = LedgerQuery(
    startInclusive = startInclusive,
    endExclusive = endExclusive,
    eventTypes = setOf(EventType.EXPENSE),
    includedInSpending = true
)

private fun String.dayLabel(): String = runCatching {
    LocalDate.parse(this).format(DateTimeFormatter.ofPattern("MM-dd"))
}.getOrDefault(this)

private fun Region.analyticsLabel(): String = when (this) {
    Region.CN -> "人民币"
    Region.US -> "美元"
    Region.HK -> "港币"
}
