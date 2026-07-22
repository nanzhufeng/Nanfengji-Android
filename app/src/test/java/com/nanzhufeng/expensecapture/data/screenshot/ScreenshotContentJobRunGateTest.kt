package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotContentJobRunGateTest {
    @Test
    fun `overlapping content jobs are coalesced and next generation can run`() {
        val gate = ScreenshotContentJobRunGate()

        assertTrue(gate.tryAcquire(34111))
        assertFalse(gate.tryAcquire(34112))
        assertEquals(34111, gate.activeJobId)
        assertFalse(gate.release(34112))
        assertTrue(gate.release(34111))
        assertEquals(null, gate.activeJobId)
        assertTrue(gate.tryAcquire(34112))
    }

    @Test
    fun `rearm always uses the other job id`() {
        assertEquals(34112, ScreenshotCaptureTriggerScheduler.nextJobId(34111))
        assertEquals(34111, ScreenshotCaptureTriggerScheduler.nextJobId(34112))
    }
}
