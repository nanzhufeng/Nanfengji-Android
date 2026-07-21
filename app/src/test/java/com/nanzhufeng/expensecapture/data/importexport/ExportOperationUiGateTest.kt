package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportOperationUiGateTest {
    @Test
    fun `late progress cannot overwrite a completed export`() {
        val gate = ExportOperationUiGate()
        val operationId = gate.begin()

        assertTrue(gate.acceptsProgress(operationId))
        assertTrue(gate.complete(operationId))
        assertFalse(gate.acceptsProgress(operationId))
        assertFalse(gate.complete(operationId))
    }

    @Test
    fun `an older export cannot update a newer export`() {
        val gate = ExportOperationUiGate()
        val oldOperationId = gate.begin()
        val newOperationId = gate.begin()

        assertFalse(gate.acceptsProgress(oldOperationId))
        assertFalse(gate.complete(oldOperationId))
        assertTrue(gate.acceptsProgress(newOperationId))
        assertTrue(gate.complete(newOperationId))
    }
}
