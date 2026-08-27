package com.nanzhufeng.expensecapture.data.maintenance

import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.data.repository.DataClearSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataClearCoordinatorTest {
    @Test
    fun clearSelectedDataWaitsForSharedMutationGate() = runTest {
        val gate = LedgerMutationGate()
        val calls = mutableListOf<String>()
        val coordinator = coordinator(gate, calls)
        val lease = gate.pauseAndAwaitIdle()

        val clear = async { coordinator.clear(DataClearSelection(ledger = true)) }
        yield()

        assertFalse(clear.isCompleted)
        assertTrue(calls.isEmpty())
        lease.close()
        assertEquals(DataClearSummary(ledgerRows = 6), clear.await())
    }

    @Test
    fun clearRunsOnlySelectedGroupsInsideOneTransaction() = runTest {
        val calls = mutableListOf<String>()
        val coordinator = coordinator(LedgerMutationGate(), calls)

        val result = coordinator.clear(
            DataClearSelection(
                ledger = true,
                learning = true,
                subscriptions = true
            )
        )

        assertEquals(
            DataClearSummary(
                ledgerRows = 6,
                learningRows = 7,
                subscriptionRows = 11
            ),
            result
        )
        assertEquals(
            listOf("transaction:start", "ledger", "learning", "subscriptions", "transaction:end"),
            calls
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun clearRejectsEmptySelection() = runTest {
        coordinator(LedgerMutationGate(), mutableListOf()).clear(DataClearSelection())
    }

    private fun coordinator(
        gate: LedgerMutationGate,
        calls: MutableList<String>
    ): DataClearCoordinator = DataClearCoordinator(
        mutationGate = gate,
        transactionRunner = { block ->
            calls += "transaction:start"
            try {
                block()
            } finally {
                calls += "transaction:end"
            }
        },
        clearLedger = { calls += "ledger"; 6 },
        clearLearning = { calls += "learning"; 7 },
        clearCustomCategories = { calls += "categories"; 5 },
        clearSubscriptions = { calls += "subscriptions"; 11 }
    )
}
