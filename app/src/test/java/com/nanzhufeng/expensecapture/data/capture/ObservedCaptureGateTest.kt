package com.nanzhufeng.expensecapture.data.capture

import org.junit.Assert.*
import org.junit.Test

class ObservedCaptureGateTest {
    private var time = 1000L
    private var window: String? = "bill-window"
    private var captures = 0
    private val id = "11111111-1111-4111-8111-111111111111"
    private val gate = ObservedCaptureGate({ time }, { window }) { captures++; true }

    @Test fun `one complete fresh gesture captures pinned window once`() {
        assertTrue(gate.begin(id, 1000))
        time = 1300
        assertTrue(gate.complete(id, 1300))
        assertFalse(gate.complete(id, 1300))
        assertEquals(1, captures)
    }
    @Test fun `window change rejects capture`() {
        gate.begin(id, 1000); window = "different-window"; time = 1300
        assertFalse(gate.complete(id, 1300)); assertEquals(0, captures)
    }
    @Test fun `keyboard or protected target cannot arm`() {
        window = null
        assertFalse(gate.begin(id, 1000)); assertEquals(0, captures)
    }
    @Test fun `stale or future input cannot arm`() {
        assertFalse(gate.begin(id, -1000)); assertFalse(gate.begin(id, 2000))
    }
    @Test fun `expired or cancelled gesture cannot capture`() {
        gate.begin(id, 1000); time = 4000
        assertFalse(gate.complete(id, 4000))
        gate.begin(id, 4000); gate.cancel(id)
        assertFalse(gate.complete(id, 4000)); assertEquals(0, captures)
    }
}
