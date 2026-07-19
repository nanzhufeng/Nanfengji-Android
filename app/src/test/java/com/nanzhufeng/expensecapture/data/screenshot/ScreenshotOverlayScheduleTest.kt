package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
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
}
