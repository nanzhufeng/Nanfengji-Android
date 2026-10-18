package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.repository.LedgerBucket
import com.nanzhufeng.expensecapture.data.repository.LedgerBucketDimension
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.data.repository.LedgerWindowRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

enum class LedgerGroupMode(
    val label: String,
    val mark: String,
    val bucketDimension: LedgerBucketDimension
) {
    YEAR("按年", "年", LedgerBucketDimension.YEAR),
    QUARTER("按季", "季", LedgerBucketDimension.QUARTER),
    MONTH("按月", "月", LedgerBucketDimension.MONTH),
    WEEK("按周", "周", LedgerBucketDimension.WEEK),
    DAY("按天", "天", LedgerBucketDimension.DAY)
}

enum class LedgerPresentationMode {
    GROUPED,
    FLAT_DAILY_SPENDING
}

data class LedgerFilterState(
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val includedInSpending: Boolean? = null,
    val sources: Set<SourceType> = emptySet(),
    val effectiveCategory: L1Category? = null,
    val searchText: String = "",
    val groupMode: LedgerGroupMode = LedgerGroupMode.MONTH
) {
    fun toQuery(): LedgerQuery = LedgerQuery(
        startInclusive = startInclusive,
        endExclusive = endExclusive,
        includedInSpending = includedInSpending,
        sources = sources,
        effectiveCategory = effectiveCategory,
        searchText = searchText.trim().takeIf(String::isNotEmpty)
    )
}

data class LedgerGroupSummary(
    val key: String,
    val recordCount: Int,
    val spendingCny: Double,
    val outflowCny: Double,
    val incomeCny: Double,
    val startInclusive: Long?,
    val endExclusive: Long?
)

data class LedgerEntryFilters(
    val startInclusive: Long?,
    val endExclusive: Long?,
    val includedInSpending: Boolean?,
    val groupMode: LedgerGroupMode,
    val presentationMode: LedgerPresentationMode,
    val sources: Set<SourceType> = emptySet(),
    val effectiveCategory: L1Category? = null
)

enum class LedgerReadStatus { LOADING, READY, EMPTY, ERROR }

data class LedgerUiState(
    val status: LedgerReadStatus = LedgerReadStatus.LOADING,
    val filters: LedgerFilterState = LedgerFilterState(),
    val presentationMode: LedgerPresentationMode = LedgerPresentationMode.GROUPED,
    val summary: LedgerSummary = LedgerSummary(),
    val groups: List<LedgerGroupSummary> = emptyList(),
    val expandedGroupKey: String? = null,
    val window: LedgerWindow = LedgerWindow.empty(),
    val loadingDirection: LedgerPageDirection? = null,
    val errorMessage: String? = null,
    val pageError: String? = null
)

private sealed interface LedgerBaseRead {
    data class Success(
        val filters: LedgerFilterState,
        val summary: LedgerSummary,
        val groups: List<LedgerBucket>
    ) : LedgerBaseRead

    data class Failure(val filters: LedgerFilterState, val error: Throwable) : LedgerBaseRead
}

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(
    private val repository: LedgerQueryRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    initiallyActive: Boolean = true
) : ViewModel() {
    private val filters = MutableStateFlow(LedgerFilterState())
    private val baseRevision = MutableStateFlow(0L)
    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()
    private var pageJob: Job? = null
    private var windowJob: Job? = null
    private var windowGeneration = 0L
    private var flatInitialWindowGeneration: Long? = null
    private var failedPageRequest: Pair<LedgerPageRequest, LedgerPageDirection>? = null
    private var failedWindowRead: Triple<LedgerQuery, LedgerWindow, Long>? = null
    private var hasSuccessfulBaseRead = false

    private val summaryActive = MutableStateFlow(initiallyActive)
    fun setSummaryActive(value: Boolean) { summaryActive.value = value }
    /** Composition disposal is final for this remembered reader; release DAO observers. */
    fun stopReads() {
        summaryActive.value = false
        pageJob?.cancel()
        windowJob?.cancel()
    }

    init {
        viewModelScope.launch(dispatcher) {
            summaryActive.flatMapLatest { visible ->
                if (visible) combine(filters, baseRevision) { filter, _ -> filter }.flatMapLatest(::observeBaseRead)
                else kotlinx.coroutines.flow.emptyFlow()
            }.collect(::applyBaseRead)
        }
    }

    fun updateDateRange(startInclusive: Long?, endExclusive: Long?) = updateFilters {
        it.copy(startInclusive = startInclusive, endExclusive = endExclusive)
    }

    fun updateSources(sources: Set<SourceType>) = updateFilters { it.copy(sources = sources) }

    fun updateEffectiveCategory(category: L1Category?) = updateFilters {
        it.copy(effectiveCategory = category)
    }

    fun updateSearchText(searchText: String) = updateFilters {
        it.copy(searchText = searchText)
    }

    fun updateGroupMode(groupMode: LedgerGroupMode) = updateFilters { it.copy(groupMode = groupMode) }

    fun applyEntry(entry: LedgerEntryFilters) {
        val next = LedgerFilterState(
            startInclusive = entry.startInclusive,
            endExclusive = entry.endExclusive,
            includedInSpending = entry.includedInSpending,
            sources = entry.sources,
            effectiveCategory = entry.effectiveCategory,
            searchText = filters.value.searchText,
            groupMode = entry.groupMode
        )
        if (next == filters.value && _uiState.value.presentationMode == entry.presentationMode) return
        clearExpandedWindow()
        hasSuccessfulBaseRead = false
        _uiState.value = LedgerUiState(
            filters = next,
            presentationMode = entry.presentationMode
        )
        filters.value = next
        if (usesUngroupedWindow(next)) loadInitialFlatWindow(next)
    }

    fun expandGroup(key: String) {
        if (_uiState.value.expandedGroupKey == key) {
            clearExpandedWindow()
            return
        }
        val group = _uiState.value.groups.firstOrNull { it.key == key } ?: return
        val query = filters.value.toQuery().copy(
            startInclusive = group.startInclusive ?: filters.value.startInclusive,
            endExclusive = group.endExclusive ?: filters.value.endExclusive
        )
        windowGeneration += 1
        pageJob?.cancel()
        windowJob?.cancel()
        failedPageRequest = null
        _uiState.value = _uiState.value.copy(
            expandedGroupKey = key,
            window = LedgerWindow.empty(),
            loadingDirection = LedgerPageDirection.OLDER,
            pageError = null
        )
        executePage(
            query = query,
            request = LedgerPageRequest(),
            direction = LedgerPageDirection.OLDER,
            initial = true,
            generation = windowGeneration
        )
    }

    fun loadMore(direction: LedgerPageDirection) {
        val state = _uiState.value
        if (state.loadingDirection != null || state.window.items.isEmpty()) return
        val anchor = when (direction) {
            LedgerPageDirection.OLDER -> state.window.olderCursor
            LedgerPageDirection.NEWER -> state.window.newerCursor
        } ?: return
        if (direction == LedgerPageDirection.OLDER && state.window.olderEndReached) return
        if (direction == LedgerPageDirection.NEWER && state.window.newerEndReached) return
        val request = LedgerPageRequest(anchor = anchor, direction = direction)
        executeCurrentGroupPage(request, direction)
    }

    fun retryPage() {
        failedWindowRead?.let { (query, window, generation) ->
            if (generation == windowGeneration) observeVisibleWindow(query, window, generation)
            return
        }
        val failed = failedPageRequest ?: return
        executeCurrentGroupPage(failed.first, failed.second)
    }

    fun retryRead() {
        _uiState.value = _uiState.value.copy(status = LedgerReadStatus.LOADING, errorMessage = null)
        baseRevision.value += 1
    }

    private fun executeCurrentGroupPage(request: LedgerPageRequest, direction: LedgerPageDirection) {
        val query = if (usesUngroupedWindow()) {
            filters.value.toQuery()
        } else {
            val group = _uiState.value.groups.firstOrNull { it.key == _uiState.value.expandedGroupKey } ?: return
            filters.value.toQuery().copy(
                startInclusive = group.startInclusive ?: filters.value.startInclusive,
                endExclusive = group.endExclusive ?: filters.value.endExclusive
            )
        }
        _uiState.value = _uiState.value.copy(loadingDirection = direction, pageError = null)
        windowJob?.cancel()
        windowJob = null
        executePage(query, request, direction, initial = false, generation = windowGeneration)
    }

    private fun executePage(
        query: LedgerQuery,
        request: LedgerPageRequest,
        direction: LedgerPageDirection,
        initial: Boolean,
        generation: Long
    ) {
        val pageFlow = repository.observePage(query, request)
        pageJob?.cancel()
        pageJob = viewModelScope.launch(dispatcher) {
            pageFlow.take(1)
                .map { Result.success(it) }
                .catch { emit(Result.failure(it)) }
                .collect { result ->
                    if (generation != windowGeneration) return@collect
                    result.fold(
                        onSuccess = { page ->
                            val next = runCatching {
                                if (initial) LedgerWindow.fromPage(page) else _uiState.value.window.merge(page, direction)
                            }
                            next.fold(
                                onSuccess = { window ->
                                    failedPageRequest = null
                                    _uiState.value = _uiState.value.copy(
                                        window = window,
                                        loadingDirection = null,
                                        pageError = null
                                    )
                                    observeVisibleWindow(query, window, generation)
                                },
                                onFailure = { applyPageFailure(request, direction, it) }
                            )
                        },
                        onFailure = { applyPageFailure(request, direction, it) }
                    )
                }
        }
    }

    private fun applyPageFailure(
        request: LedgerPageRequest,
        direction: LedgerPageDirection,
        error: Throwable
    ) {
        failedPageRequest = request to direction
        _uiState.value = _uiState.value.copy(
            loadingDirection = null,
            pageError = "加载失败，可重试：${error.message ?: error.javaClass.simpleName}"
        )
    }

    private fun updateFilters(transform: (LedgerFilterState) -> LedgerFilterState) {
        val next = transform(filters.value)
        if (next == filters.value) return
        clearExpandedWindow()
        hasSuccessfulBaseRead = false
        _uiState.value = LedgerUiState(filters = next, presentationMode = _uiState.value.presentationMode)
        filters.value = next
        if (usesUngroupedWindow(next)) loadInitialFlatWindow(next)
    }

    private fun clearExpandedWindow() {
        windowGeneration += 1
        flatInitialWindowGeneration = null
        pageJob?.cancel()
        pageJob = null
        windowJob?.cancel()
        windowJob = null
        failedPageRequest = null
        failedWindowRead = null
        _uiState.value = _uiState.value.copy(
            expandedGroupKey = null,
            window = LedgerWindow.empty(),
            loadingDirection = null,
            pageError = null
        )
    }

    private fun observeBaseRead(filter: LedgerFilterState): Flow<LedgerBaseRead> {
        val query = filter.toQuery()
        return combine(
            repository.observeSummary(query),
            repository.observeBuckets(query, filter.groupMode.bucketDimension, zoneId)
        ) { summary, groups ->
            LedgerBaseRead.Success(filter, summary, groups) as LedgerBaseRead
        }.distinctUntilChanged().catch { error ->
            emit(LedgerBaseRead.Failure(filter, error))
        }
    }

    private fun applyBaseRead(read: LedgerBaseRead) {
        if (read is LedgerBaseRead.Success && read.filters != filters.value) return
        when (read) {
            is LedgerBaseRead.Success -> {
                val hadSuccessfulRead = hasSuccessfulBaseRead
                hasSuccessfulBaseRead = true
                val mappedGroups = read.groups.map { it.toGroupSummary() }
                _uiState.value = _uiState.value.copy(
                    status = if (read.summary.recordCount == 0) LedgerReadStatus.EMPTY else LedgerReadStatus.READY,
                    filters = read.filters,
                    summary = read.summary,
                    groups = mappedGroups,
                    errorMessage = null
                )
                if (hadSuccessfulRead) {
                    reloadVisibleWindowAfterLedgerMutation(read.filters)
                } else {
                    loadInitialFlatWindow(read.filters)
                }
            }
            is LedgerBaseRead.Failure -> if (read.filters == filters.value) {
                _uiState.value = _uiState.value.copy(
                    status = when {
                        !hasSuccessfulBaseRead -> LedgerReadStatus.ERROR
                        _uiState.value.summary.recordCount == 0 -> LedgerReadStatus.EMPTY
                        else -> LedgerReadStatus.READY
                    },
                    errorMessage = "读取失败，可重试：${read.error.message ?: read.error.javaClass.simpleName}"
                )
            }
        }
    }

    private fun loadInitialFlatWindow(filter: LedgerFilterState) {
        if (!usesUngroupedWindow(filter)) return
        if (flatInitialWindowGeneration == windowGeneration) return
        flatInitialWindowGeneration = windowGeneration
        _uiState.value = _uiState.value.copy(
            expandedGroupKey = null,
            window = LedgerWindow.empty(),
            loadingDirection = LedgerPageDirection.OLDER,
            pageError = null
        )
        executePage(
            query = filter.toQuery(),
            request = LedgerPageRequest(),
            direction = LedgerPageDirection.OLDER,
            initial = true,
            generation = windowGeneration
        )
    }

    /**
     * Room 汇总重发时，已建立的可见窗口本身也会随同一事务自动更新。不能清空并重分页，
     * 否则编辑页返回后展开行会短暂消失，LazyColumn 只能按索引重锚到更早的月份。
     */
    private fun reloadVisibleWindowAfterLedgerMutation(filter: LedgerFilterState) {
        if (usesUngroupedWindow(filter)) {
            if (_uiState.value.window.items.isNotEmpty() || pageJob?.isActive == true || windowJob?.isActive == true) return
            flatInitialWindowGeneration = null
            loadInitialFlatWindow(filter)
            return
        }
        val key = _uiState.value.expandedGroupKey ?: return
        val group = _uiState.value.groups.firstOrNull { it.key == key } ?: run {
            clearExpandedWindow()
            return
        }
        if (_uiState.value.window.items.isNotEmpty() || pageJob?.isActive == true || windowJob?.isActive == true) return

        // 仅在首次分页尚未建立（例如上一次读取失败）时补发初始读取。
        windowGeneration += 1
        pageJob?.cancel()
        windowJob?.cancel()
        failedPageRequest = null
        _uiState.value = _uiState.value.copy(
            window = LedgerWindow.empty(),
            loadingDirection = LedgerPageDirection.OLDER,
            pageError = null
        )
        executePage(
            query = filter.toQuery().copy(
                startInclusive = group.startInclusive ?: filter.startInclusive,
                endExclusive = group.endExclusive ?: filter.endExclusive
            ),
            request = LedgerPageRequest(),
            direction = LedgerPageDirection.OLDER,
            initial = true,
            generation = windowGeneration
        )
    }

    private fun usesUngroupedWindow(filter: LedgerFilterState = filters.value): Boolean =
        _uiState.value.presentationMode == LedgerPresentationMode.FLAT_DAILY_SPENDING ||
            filter.searchText.isNotBlank() || filter.groupMode == LedgerGroupMode.DAY

    private fun observeVisibleWindow(
        query: LedgerQuery,
        window: LedgerWindow,
        generation: Long
    ) {
        windowJob?.cancel()
        failedWindowRead = null
        val request = LedgerWindowRequest(
            anchor = if (window.newerEndReached) null else window.newerCursor,
            limit = window.items.size.coerceAtLeast(LedgerPageRequest.DEFAULT_PAGE_SIZE)
        )
        windowJob = viewModelScope.launch(dispatcher) {
            repository.observeWindow(query, request)
                .catch { error ->
                    if (generation == windowGeneration) {
                        failedWindowRead = Triple(query, _uiState.value.window, generation)
                        _uiState.value = _uiState.value.copy(
                            pageError = "刷新失败，可重试：${error.message ?: error.javaClass.simpleName}"
                        )
                    }
                }
                .collect { page ->
                    if (generation != windowGeneration) return@collect
                    _uiState.value = _uiState.value.copy(
                        window = LedgerWindow.fromPage(
                            page = page,
                            maxItems = window.maxItems,
                            newerEndReached = request.anchor == null
                        ),
                        pageError = null
                    )
                }
        }
    }

    private fun LedgerBucket.toGroupSummary() = LedgerGroupSummary(
        key,
        recordCount,
        spendingCny,
        outflowCny,
        incomeCny,
        startInclusive,
        endExclusive
    )
}
