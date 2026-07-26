package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotProcessingFeedbackWindowTest {
    @Test
    fun `transaction preflight before deadline reserves the remaining delay`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertEquals(4_400L, window.reserveProcessingDelayIfEligible(nowMillis = 1_600L, isLikelyTransaction = true))
    }

    @Test
    fun `ordinary screenshot never reserves a processing prompt`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertNull(window.reserveProcessingDelayIfEligible(nowMillis = 1_300L, isLikelyTransaction = false))
    }

    @Test
    fun `cold content job can still show immediately after the fast target`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertEquals(
            2_200L,
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 2_200L,
                isLikelyTransaction = true
            )
        )
    }

    @Test
    fun `warm observer reserves the stable eight hundred millisecond target`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertEquals(
            1_800L,
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 1_300L,
                isLikelyTransaction = true
            )
        )
    }

    @Test
    fun `MediaStore fallback can start preflight before the feedback deadline`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertTrue(window.canStartPreflight(nowMillis = 5_999L))
        assertFalse(window.canStartPreflight(nowMillis = 6_000L))
    }

    @Test
    fun `cold process wake gets a fresh bounded probe budget`() {
        val window = ScreenshotProcessingFeedbackWindow(
            capturedAtMillis = 1_000L,
            signalAtMillis = 7_000L
        )

        assertTrue(window.canStartPreflight(nowMillis = 9_999L))
        assertFalse(window.canStartPreflight(nowMillis = 10_000L))
        assertEquals(
            7_200L,
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 7_200L,
                isLikelyTransaction = true
            )
        )
    }

    @Test
    fun `stale historical screenshot never receives a late processing prompt`() {
        val window = ScreenshotProcessingFeedbackWindow(
            capturedAtMillis = 1_000L,
            signalAtMillis = 61_000L
        )

        assertFalse(window.canStartPreflight(nowMillis = 61_000L))
    }

    @Test
    fun `fallback scan leaves enough time for preflight before five second deadline`() {
        assertTrue(
            ScreenshotCaptureLatencyPolicy.FALLBACK_SCAN_INTERVAL_MILLIS <= 1_500L
        )
        assertTrue(
            ScreenshotCaptureLatencyPolicy.FALLBACK_SCAN_INTERVAL_MILLIS <
                ScreenshotProcessingFeedbackWindow.PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS
        )
        assertTrue(
            ScreenshotCaptureLatencyPolicy.FALLBACK_SCAN_INTERVAL_MILLIS +
                ScreenshotCaptureLatencyPolicy.MAX_PREFLIGHT_OCR_MILLIS <
                ScreenshotProcessingFeedbackWindow.PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS
        )
    }
}
