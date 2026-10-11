package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinator
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.test.RecordingLedgerMutationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureReviewViewModelTest {
    @Test fun confirmationReportsBusyImmediatelyAndRejectsDuplicateTapWhileStoreIsDelayed() = runTest {
        val repository = FakeRepository()
        repository.rows.value = listOf(case("screenshot:1"))
        val released = kotlinx.coroutines.CompletableDeferred<Unit>()
        val coordinator = CaptureReviewCoordinator(repository, RecordingLedgerMutationService(),
            writeGate = com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewWriteGate { block -> released.await(); block() })
        val vm = CaptureReviewViewModel(repository, coordinator, scope = backgroundScope,
            confirmationDispatcher = StandardTestDispatcher(testScheduler))
        var results = 0
        vm.confirm("screenshot:1") { results++ }
        assertEquals(setOf("screenshot:1"), vm.confirming.value)
        assertEquals(null, vm.confirm("screenshot:1") { results++ })
        runCurrent()
        assertEquals(0, results)
        released.complete(Unit)
        runCurrent()
        assertEquals(1, results)
        assertEquals(emptySet<String>(), vm.confirming.value)
    }
    @Test
    fun retryDoesNotDoubleCallModelAndReleasesBusyState() = runTest {
        val repository = FakeRepository()
        val done = kotlinx.coroutines.CompletableDeferred<String>()
        var calls = 0
        val vm = CaptureReviewViewModel(repository, CaptureReviewCoordinator(repository, RecordingLedgerMutationService()),
            scope = backgroundScope, retryModel = { calls++; done.await() })
        vm.retry("screenshot:1") {}
        runCurrent()
        vm.retry("screenshot:1") {}
        runCurrent()
        assertEquals(1, calls)
        assertEquals(setOf("screenshot:1"), vm.retrying.value)
        done.complete("完成")
        runCurrent()
        assertEquals(emptySet<String>(), vm.retrying.value)
    }

    @Test
    fun pendingFlowExposesNewestReviewTask() = runTest {
        val repository = FakeRepository()
        val viewModel = CaptureReviewViewModel(
            repository, CaptureReviewCoordinator(repository, RecordingLedgerMutationService()),
            scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        )
        backgroundScope.launch { viewModel.pending.collect {} }
        repository.rows.value = listOf(case("screenshot:2"), case("screenshot:1"))
        advanceUntilIdle()

        assertEquals(listOf("screenshot:2", "screenshot:1"), viewModel.pending.value.map(CaptureReviewCase::taskKey))
    }

    private fun case(key: String) = CaptureReviewCase(
        taskKey = key, sourceKind = CaptureReviewSourceKind.SCREENSHOT, sourceEvidenceId = 1L,
        state = CaptureReviewState.PENDING, reasonCode = CaptureReviewIssueCode.MISSING_AMOUNT,
        reasonMessage = "待补充金额", draft = CaptureReviewDraft(), issues = emptyList(), createdAt = 1L, updatedAt = 1L
    )

    private class FakeRepository : CaptureReviewRepository {
        val rows = MutableStateFlow(emptyList<CaptureReviewCase>())
        override fun observePending(): Flow<List<CaptureReviewCase>> = rows
        override fun observePendingCount(): Flow<Int> = MutableStateFlow(rows.value.size)
        override suspend fun get(taskKey: String): CaptureReviewCase? = rows.value.firstOrNull { it.taskKey == taskKey }
        override suspend fun createPending(case: CaptureReviewCase): Boolean = false
        override suspend fun completeImported(taskKey: String, edited: Boolean, expenseId: Long, duplicate: Boolean, reason: String, now: Long) = Unit
        override suspend fun markUserRejected(taskKey: String, now: Long) = Unit
    }
}
