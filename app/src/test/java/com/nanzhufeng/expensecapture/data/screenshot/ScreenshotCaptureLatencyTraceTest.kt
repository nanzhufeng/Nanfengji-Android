package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCaptureLatencyTraceTest {
    @Test
    fun `trace identifies the slowest pipeline transition without OCR text`() {
        val trace = ScreenshotCaptureLatencyTrace(
            captureKey = "Screenshot_demo",
            capturedAtMillis = 1_000L,
            source = ScreenshotFeedbackSource.MEDIA_INSERTED
        )

        trace.mark(ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED, 1_100L)
        trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY, 1_180L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_QUEUED, 1_200L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_INPUT_READY, 1_300L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_ACQUIRED, 2_100L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_COMPLETED, 2_400L)
        trace.mark(ScreenshotCaptureLatencyStage.OVERLAY_ATTACHED, 2_500L)

        val summary = trace.summary("prompted", nowMillis = 2_500L)

        assertEquals(
            ScreenshotCaptureLatencyBottleneck.PREFLIGHT_QUEUE,
            trace.bottleneck()
        )
        assertTrue(summary.contains("bottleneck=PREFLIGHT_QUEUE"))
        assertTrue(summary.contains("total=1500ms"))
        assertTrue(!summary.contains("商家"))
        assertTrue(!summary.contains("金额"))
    }

    @Test
    fun `trace separates bitmap preparation from recognizer queue`() {
        val trace = ScreenshotCaptureLatencyTrace(
            captureKey = "decode-slow",
            capturedAtMillis = 1_000L,
            source = ScreenshotFeedbackSource.FILE_COMPLETED
        )

        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_QUEUED, 1_100L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_INPUT_READY, 2_000L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_ACQUIRED, 2_050L)
        trace.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_COMPLETED, 2_200L)

        assertEquals(
            ScreenshotCaptureLatencyBottleneck.PREFLIGHT_INPUT_PREPARATION,
            trace.bottleneck()
        )
    }

    @Test
    fun `trace stages remain monotonic when duplicate system signals arrive`() {
        val trace = ScreenshotCaptureLatencyTrace(
            captureKey = "same-capture",
            capturedAtMillis = 5_000L,
            source = ScreenshotFeedbackSource.FILE_COMPLETED
        )

        trace.mark(ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED, 5_300L)
        trace.mark(ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED, 5_200L)
        trace.mark(ScreenshotCaptureLatencyStage.CANDIDATE_READY, 5_400L)

        assertEquals(5_200L, trace.timestamp(ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED))
        assertEquals(5_400L, trace.timestamp(ScreenshotCaptureLatencyStage.CANDIDATE_READY))
    }
}
