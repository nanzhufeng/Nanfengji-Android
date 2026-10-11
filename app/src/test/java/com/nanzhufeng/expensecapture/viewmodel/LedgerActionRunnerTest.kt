package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LedgerActionRunnerTest {
    @Test fun slowMutationDoesNotBlockFeedbackAndCannotBeSubmittedTwice() = runTest {
        val runner = LedgerActionRunner(this, StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val result = async { runner.results.first() }
        runner.run(42) { calls++; gate.await(); LedgerMutationResult.Deleted(42, 0, 0) }
        assertEquals(setOf(42L), runner.pending.value)
        assertNull(runner.run(42) { error("重复提交") })
        runCurrent()
        assertEquals(1, calls)
        assertFalse(result.isCompleted)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(LedgerMutationResult.Deleted(42, 0, 0), result.await())
        assertTrue(runner.pending.value.isEmpty())
    }
    @Test fun failedMutationIsReportedAndCanBeRetried() = runTest {
        val runner = LedgerActionRunner(this, StandardTestDispatcher(testScheduler))
        val result = async { runner.results.first() }
        runner.run(7) { error("模拟写入失败") }
        advanceUntilIdle()
        assertTrue(result.await() is LedgerMutationResult.Rejected)
        assertTrue(runner.pending.value.isEmpty())
        val next = async { runner.results.first() }
        runner.run(7) { LedgerMutationResult.Updated(7) }
        advanceUntilIdle()
        assertEquals(LedgerMutationResult.Updated(7), next.await())
    }
}
