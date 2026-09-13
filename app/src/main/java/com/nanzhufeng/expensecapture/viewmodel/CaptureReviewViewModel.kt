package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinator
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

class CaptureReviewViewModel(
    private val repository: CaptureReviewRepository,
    private val coordinator: CaptureReviewCoordinator,
    scope: CoroutineScope? = null,
    private val retryModel: (suspend (String) -> String)? = null
) : ViewModel() {
    private val operationScope = scope ?: viewModelScope
    val pending: StateFlow<List<CaptureReviewCase>> = repository.observePending()
        .stateIn(operationScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val retrying = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())

    fun retry(taskKey: String, onResult: (String) -> Unit) = operationScope.launch {
        val retry = retryModel ?: return@launch
        if (taskKey in retrying.value) return@launch
        retrying.value = retrying.value + taskKey
        try { onResult(retry(taskKey)) }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { onResult("重新识别未完成，原图和记录仍保留") }
        finally { retrying.value = retrying.value - taskKey }
    }

    fun confirm(
        taskKey: String,
        editedDraft: com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft? = null,
        onResult: (CaptureReviewActionResult) -> Unit
    ) = operationScope.launch {
        onResult(coordinator.confirm(taskKey, editedDraft))
    }

    fun reject(taskKey: String, onResult: (CaptureReviewActionResult) -> Unit) = operationScope.launch {
        onResult(coordinator.reject(taskKey))
    }

    fun dismiss(taskKey: String) = coordinator.dismiss(taskKey)
}
