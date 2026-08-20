package com.nanzhufeng.expensecapture.data.privacy

import org.junit.Assert.assertEquals
import org.junit.Test

class PrivateLedgerAccessControllerTest {
    @Test
    fun `default complete-display session lasts thirty minutes`() {
        assertEquals(30 * 60 * 1_000L, PrivateLedgerAccessController.DEFAULT_UNLOCK_DURATION_MILLIS)
    }
}
