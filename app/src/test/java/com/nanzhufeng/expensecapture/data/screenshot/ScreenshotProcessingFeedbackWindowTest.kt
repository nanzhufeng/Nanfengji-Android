package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotProcessingFeedbackWindowTest {
    @Test
    fun `transaction preflight presents immediately once it becomes eligible`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertEquals(
            1_600L,
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 1_600L,
                isLikelyTransaction = true
            )
        )
    }

    @Test
    fun `ordinary screenshot never reserves a processing prompt`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertNull(
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 1_300L,
                isLikelyTransaction = false
            )
        )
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
    fun `warm observer never adds an artificial eight hundred millisecond wait`() {
        val window = ScreenshotProcessingFeedbackWindow(capturedAtMillis = 1_000L)

        assertEquals(
            1_300L,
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
    fun `delayed ColorOS signal still receives a fresh bounded probe budget`() {
        val window = ScreenshotProcessingFeedbackWindow(
            capturedAtMillis = 1_000L,
            signalAtMillis = 52_000L
        )

        assertTrue(window.canStartPreflight(nowMillis = 52_000L))
        assertFalse(window.canStartPreflight(nowMillis = 55_000L))
        assertEquals(
            52_000L,
            window.reserveProcessingPresentationAtIfEligible(
                nowMillis = 52_000L,
                isLikelyTransaction = true
            )
        )
    }

    @Test
    fun `truly historical screenshot remains outside late recovery window`() {
        val window = ScreenshotProcessingFeedbackWindow(
            capturedAtMillis = 1_000L,
            signalAtMillis = 301_001L
        )

        assertFalse(window.canStartPreflight(nowMillis = 301_001L))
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
