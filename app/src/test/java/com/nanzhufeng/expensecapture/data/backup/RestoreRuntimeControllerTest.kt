package com.nanzhufeng.expensecapture.data.backup

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreRuntimeControllerTest {
    @Test
    fun `subscription cancellation failure restores stopped screenshot and releases gate lease`() = runTest {
        val events = mutableListOf<String>()
        val controller = CompensatingRestoreRuntimeController(
            acquireGateLease = {
                events += "gate-acquired"
                object : LedgerMutationLease { override suspend fun close() { events += "gate-released" } }
            },
            stopScreenshotCapture = { events += "screenshot-stopped" },
            cancelSubscriptions = { error("subscription cancel failed") },
            resumeSubscriptions = { events += "subscriptions-resumed" },
            startScreenshotCapture = { events += "screenshot-started" }
        )

        val failure = runCatching { controller.pauseWrites() }.exceptionOrNull()

        assertTrue(failure?.message?.contains("subscription cancel failed") == true)
        assertEquals(
            listOf("gate-acquired", "screenshot-stopped", "subscriptions-resumed", "screenshot-started", "gate-released"),
            events
        )
    }
}
