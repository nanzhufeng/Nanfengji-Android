package com.nanzhufeng.expensecapture.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataClearSelectionTest {
    @Test
    fun confirmationRequiresAtLeastOneSelectedScope() {
        assertFalse(DataClearSelection().hasSelection)
        assertTrue(DataClearSelection(ledger = true).hasSelection)
        assertTrue(DataClearSelection(importReport = true).hasSelection)
        assertTrue(DataClearSelection(subscriptions = true).hasSelection)
    }
}
