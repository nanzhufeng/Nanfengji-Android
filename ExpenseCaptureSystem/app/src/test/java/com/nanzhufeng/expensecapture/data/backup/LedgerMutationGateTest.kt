package com.nanzhufeng.expensecapture.data.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerMutationGateTest {
    @Test
    fun `pause waits for in flight write and blocks new writes until lease closes`() = runTest {
        val gate = LedgerMutationGate()
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>(); val secondEntered = CompletableDeferred<Unit>()
        val first = async { gate.withWritePermit { entered.complete(Unit); release.await() } }
        entered.await()
        val pause = async { gate.pauseAndAwaitIdle() }
        val second = async { gate.withWritePermit { secondEntered.complete(Unit) } }

        assertFalse(pause.isCompleted)
        assertFalse(secondEntered.isCompleted)
        release.complete(Unit)
        val lease = pause.await()
        assertFalse(secondEntered.isCompleted)
        lease.close()
        second.await(); first.await()
        assertTrue(secondEntered.isCompleted)
    }
}
