package com.nanzhufeng.expensecapture.data.ai

import org.junit.Assert.*
import org.junit.Test

class AiHttpRequestDiagnosticsTest {
    @Test fun whitespaceKeepaliveDoesNotBecomeFirstPayloadAndLateReadsCannotChangeTerminalTiming() {
        val id = AiHttpRequestDiagnostics.begin("fixture")
        AiHttpRequestDiagnostics.update(id, "READING_RESPONSE", 200, 4, 0)
        val heartbeat = AiHttpRequestDiagnostics.snapshots().first { it.id == id }
        assertNotNull(heartbeat.firstBodyAfterStartMs)
        assertNull(heartbeat.firstNonWhitespaceAfterStartMs)
        assertEquals(4, heartbeat.blankOnlyBytesBeforePayload)
        AiHttpRequestDiagnostics.update(id, "READING_RESPONSE", 200, 20, 12)
        AiHttpRequestDiagnostics.update(id, "COMPLETED")
        val done = AiHttpRequestDiagnostics.snapshots().first { it.id == id }
        assertNotNull(done.firstNonWhitespaceAfterStartMs)
        assertEquals(4, done.blankOnlyBytesBeforePayload)
        AiHttpRequestDiagnostics.update(id, "READING_RESPONSE", 200, 30, 20)
        assertEquals(done, AiHttpRequestDiagnostics.snapshots().first { it.id == id })
    }

    @Test fun usageIsAssociatedWithExactCompletedRequestAndNeverInventsMissingTokens() {
        val first = AiHttpRequestDiagnostics.begin("fixture")
        AiHttpRequestDiagnostics.update(first, "WAITING_RESPONSE")
        AiHttpRequestDiagnostics.update(first, "COMPLETED")
        val second = AiHttpRequestDiagnostics.begin("fixture")
        AiHttpRequestDiagnostics.update(second, "CANCELLED")
        AiHttpRequestDiagnostics.usage(first, 100, 20, null)
        AiHttpRequestDiagnostics.usage(second, 900, 900, 900)
        val records = AiHttpRequestDiagnostics.snapshots().associateBy { it.id }
        assertEquals(100L, records.getValue(first).cacheHitTokens)
        assertEquals(20L, records.getValue(first).cacheMissTokens)
        assertNull(records.getValue(first).reasoningTokens)
        assertTrue(records.getValue(first).phaseDurationsMs.containsKey("WAITING_RESPONSE"))
        assertNull(records.getValue(second).cacheHitTokens)
    }

    @Test fun lateResponseCannotOverwriteCancelledRequestAndHistoryIsBounded() {
        val id = AiHttpRequestDiagnostics.begin("fixture")
        AiHttpRequestDiagnostics.update(id, "UPLOADING")
        AiHttpRequestDiagnostics.update(id, "CANCELLED")
        AiHttpRequestDiagnostics.update(id, "READING_RESPONSE", 200)
        val cancelled = AiHttpRequestDiagnostics.snapshots().first { it.id == id }
        assertEquals("CANCELLED", cancelled.phase)
        assertNull(cancelled.httpStatus)
        repeat(20) { AiHttpRequestDiagnostics.begin("fixture") }
        assertEquals(12, AiHttpRequestDiagnostics.snapshots().size)
    }
}
