package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotOverlayScheduleTest {
    @Test
    fun `epoch presentation time is converted to a relative handler delay`() {
        assertEquals(
            167L,
            ScreenshotOverlaySchedule.delayMillis(
                presentationAtEpochMillis = 1_752L,
                nowEpochMillis = 1_585L
            )
        )
    }

    @Test
    fun `past presentation time runs immediately`() {
        assertEquals(
            0L,
            ScreenshotOverlaySchedule.delayMillis(
                presentationAtEpochMillis = 1_752L,
                nowEpochMillis = 1_800L
            )
        )
    }

    @Test
    fun `cancelled or deadline requests can never attach late`() {
        assertTrue(
            ScreenshotOverlayPresentationPolicy.canAttach(
                nowMillis = 999L,
                deadlineMillis = 1_000L,
                requestActive = true
            )
        )
        assertFalse(
            ScreenshotOverlayPresentationPolicy.canAttach(
                nowMillis = 1_000L,
                deadlineMillis = 1_000L,
                requestActive = true
            )
        )
        assertFalse(
            ScreenshotOverlayPresentationPolicy.canAttach(
                nowMillis = 900L,
                deadlineMillis = 1_000L,
                requestActive = false
            )
        )
    }
}
