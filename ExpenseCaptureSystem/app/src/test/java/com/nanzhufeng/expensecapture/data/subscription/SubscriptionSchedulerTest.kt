package com.nanzhufeng.expensecapture.data.subscription

import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionSchedulerTest {
    @Test
    fun usesStableUniqueWorkName() {
        assertEquals("subscription-reconciliation", SubscriptionScheduler.UNIQUE_WORK_NAME)
    }
}
