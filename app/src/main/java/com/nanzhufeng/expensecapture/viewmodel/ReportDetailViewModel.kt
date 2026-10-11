package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerWindowRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

enum class ReportDetailReadStatus { LOADING, READY, EMPTY, ERROR }

data class ReportDetailUiState(
    val title: String,
    val status: ReportDetailReadStatus = ReportDetailReadStatus.LOADING,
    val totalCount: Int = 0,
    val window: LedgerWindow = LedgerWindow.empty(),
    val loadingDirection: LedgerPageDirection? = LedgerPageDirection.OLDER,
    val errorMessage: String? = null
)

class ReportDetailViewModel(
    private val repository: LedgerQueryRepository,
    private val detail: ReportDrilldown,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportDetailUiState(detail.title))
    val uiState: StateFlow<ReportDetailUiState> = _uiState.asStateFlow()
    private var pageJob: Job? = null
    private var windowJob: Job? = null
    private var failedRequest: Pair<LedgerPageRequest, LedgerPageDirection>? = null
    private var summaryJob: Job? = null
    private var summaryError: String? = null
    private var pageError: String? = null
    private var windowError: String? = null
    private var hasSummary = false

    init {
        observeSummary()
        executePage(LedgerPageRequest(), LedgerPageDirection.OLDER, initial = true)
    }

    private fun observeSummary() {
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch(dispatcher) {
            repository.observeSummary(detail.query)
                .catch { error ->
                    summaryError = "读取失败，可重试：${error.message ?: error.javaClass.simpleName}"
                    publishReadStatus()
                }
                .collect { summary ->
                    hasSummary = true
                    summaryError = null
                    _uiState.value = _uiState.value.copy(totalCount = summary.recordCount)
                    publishReadStatus()
                }
        }
    }

    fun loadMore(direction: LedgerPageDirection) {
        val state = _uiState.value
        if (state.loadingDirection != null || state.window.items.isEmpty()) return
        if (direction == LedgerPageDirection.OLDER && state.window.olderEndReached) return
        if (direction == LedgerPageDirection.NEWER && state.window.newerEndReached) return
        val anchor = when (direction) {
            LedgerPageDirection.OLDER -> state.window.olderCursor
            LedgerPageDirection.NEWER -> state.window.newerCursor
        } ?: return
        executePage(LedgerPageRequest(anchor = anchor, direction = direction), direction, initial = false)
    }

    fun retry() {
        if (summaryError != null) observeSummary()
        val failed = failedRequest
        if (failed != null) {
            executePage(failed.first, failed.second, initial = _uiState.value.window.items.isEmpty())
        } else if (windowError != null) {
            observeVisibleWindow(_uiState.value.window)
        }
    }

    private fun executePage(
        request: LedgerPageRequest,
        direction: LedgerPageDirection,
        initial: Boolean
    ) {
        pageError = null
        windowError = null
        _uiState.value = _uiState.value.copy(loadingDirection = direction)
        publishReadStatus()
        val flow = repository.observePage(detail.query, request)
        windowJob?.cancel()
        windowJob = null
        pageJob?.cancel()
        pageJob = viewModelScope.launch(dispatcher) {
            flow.take(1)
                .map { Result.success(it) }
                .catch { emit(Result.failure(it)) }
                .collect { result ->
                    result.fold(
                        onSuccess = { page ->
                            runCatching {
                                if (initial) LedgerWindow.fromPage(page) else _uiState.value.window.merge(page, direction)
                            }.fold(
                                onSuccess = { window ->
                                    failedRequest = null
                                    _uiState.value = _uiState.value.copy(
                                        window = window,
                                        loadingDirection = null
                                    )
                                    pageError = null
                                    publishReadStatus()
                                    observeVisibleWindow(window)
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
        failedRequest = request to direction
        pageError = "加载失败，可重试：${error.message ?: error.javaClass.simpleName}"
        _uiState.value = _uiState.value.copy(
            loadingDirection = null
        )
        publishReadStatus()
    }

    private fun observeVisibleWindow(window: LedgerWindow) {
        windowJob?.cancel()
        windowError = null
        val request = LedgerWindowRequest(
            anchor = if (window.newerEndReached) null else window.newerCursor,
            limit = window.items.size.coerceAtLeast(LedgerPageRequest.DEFAULT_PAGE_SIZE)
        )
        windowJob = viewModelScope.launch(dispatcher) {
            repository.observeWindow(detail.query, request)
                .catch { error ->
                    windowError = "刷新失败，可重试：${error.message ?: error.javaClass.simpleName}"
                    publishReadStatus()
                }
                .collect { page ->
                    _uiState.value = _uiState.value.copy(
                        window = LedgerWindow.fromPage(
                            page = page,
                            maxItems = window.maxItems,
                            newerEndReached = request.anchor == null
                        )
                    )
                    windowError = null
                    publishReadStatus()
                }
        }
    }

    private fun publishReadStatus() {
        val state = _uiState.value
        _uiState.value = state.copy(
            status = when {
                summaryError != null || (pageError != null && state.window.items.isEmpty()) -> ReportDetailReadStatus.ERROR
                !hasSummary -> ReportDetailReadStatus.LOADING
                state.totalCount == 0 -> ReportDetailReadStatus.EMPTY
                else -> ReportDetailReadStatus.READY
            },
            errorMessage = pageError ?: windowError ?: summaryError
        )
    }
}
