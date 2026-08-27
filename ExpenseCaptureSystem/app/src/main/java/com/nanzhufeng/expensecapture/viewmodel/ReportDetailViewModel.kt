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

    init {
        viewModelScope.launch(dispatcher) {
            repository.observeSummary(detail.query)
                .catch { error ->
                    _uiState.value = _uiState.value.copy(
                        status = ReportDetailReadStatus.ERROR,
                        errorMessage = "读取失败：${error.message ?: error.javaClass.simpleName}"
                    )
                }
                .collect { summary ->
                    _uiState.value = _uiState.value.copy(
                        totalCount = summary.recordCount,
                        status = if (summary.recordCount == 0) ReportDetailReadStatus.EMPTY else ReportDetailReadStatus.READY
                    )
                }
        }
        executePage(LedgerPageRequest(), LedgerPageDirection.OLDER, initial = true)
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
        val failed = failedRequest ?: return
        executePage(failed.first, failed.second, initial = _uiState.value.window.items.isEmpty())
    }

    private fun executePage(
        request: LedgerPageRequest,
        direction: LedgerPageDirection,
        initial: Boolean
    ) {
        _uiState.value = _uiState.value.copy(loadingDirection = direction, errorMessage = null)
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
                                        loadingDirection = null,
                                        errorMessage = null
                                    )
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
        _uiState.value = _uiState.value.copy(
            loadingDirection = null,
            status = if (_uiState.value.window.items.isEmpty()) ReportDetailReadStatus.ERROR else _uiState.value.status,
            errorMessage = "加载失败，可重试：${error.message ?: error.javaClass.simpleName}"
        )
    }

    private fun observeVisibleWindow(window: LedgerWindow) {
        windowJob?.cancel()
        val request = LedgerWindowRequest(
            anchor = if (window.newerEndReached) null else window.newerCursor,
            limit = window.items.size.coerceAtLeast(LedgerPageRequest.DEFAULT_PAGE_SIZE)
        )
        windowJob = viewModelScope.launch(dispatcher) {
            repository.observeWindow(detail.query, request)
                .catch { error ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "刷新失败，可重试：${error.message ?: error.javaClass.simpleName}"
                    )
                }
                .collect { page ->
                    _uiState.value = _uiState.value.copy(
                        window = LedgerWindow.fromPage(
                            page = page,
                            maxItems = window.maxItems,
                            newerEndReached = request.anchor == null
                        ),
                        errorMessage = null
                    )
                }
        }
    }
}
