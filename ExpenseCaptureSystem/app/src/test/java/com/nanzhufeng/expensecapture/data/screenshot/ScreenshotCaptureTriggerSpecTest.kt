package com.nanzhufeng.expensecapture.data.screenshot

import android.app.job.JobInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCaptureTriggerSpecTest {
    private val aggregate = "content://media/external/images/media"
    private val primary = "content://media/external_primary/images/media"

    @Test
    fun `legacy single volume job must be replaced`() {
        assertFalse(
            ScreenshotCaptureTriggerScheduler.contentTriggerSpecMatches(
                actual = setOf(aggregate),
                desired = setOf(aggregate, primary),
                importantWhileForeground = true,
                priority = JobInfo.PRIORITY_HIGH,
                requiresHighPriority = true
            )
        )
    }

    @Test
    fun `dual volume job remains stable regardless of order`() {
        assertTrue(
            ScreenshotCaptureTriggerScheduler.contentTriggerSpecMatches(
                actual = setOf(primary, aggregate),
                desired = setOf(aggregate, primary),
                importantWhileForeground = true,
                priority = JobInfo.PRIORITY_HIGH,
                requiresHighPriority = true
            )
        )
    }

    @Test
    fun `legacy default priority job must be replaced even when uris match`() {
        assertFalse(
            ScreenshotCaptureTriggerScheduler.contentTriggerSpecMatches(
                actual = setOf(primary, aggregate),
                desired = setOf(aggregate, primary),
                importantWhileForeground = false,
                priority = JobInfo.PRIORITY_DEFAULT,
                requiresHighPriority = true
            )
        )
    }
}
