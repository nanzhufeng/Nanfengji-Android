package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotMediaCandidateTest {
    @Test
    fun `media display name matches file observer capture key`() {
        val candidate = ScreenshotMediaCandidate(
            id = 7L,
            contentUri = "content://media/7",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L,
            displayName = "Screenshot_2026-07-14-16-31-14-08.jpg"
        )

        assertEquals(
            "Screenshot_2026-07-14-16-31-14-08.jpg",
            candidate.feedbackCaptureKey()
        )
    }

    @Test
    fun `media id is a stable fallback capture key`() {
        val candidate = ScreenshotMediaCandidate(
            id = 8L,
            contentUri = "content://media/8",
            relativePath = "DCIM/Screenshots/",
            createdAtMillis = 1_000L,
            displayName = null
        )

        assertEquals("MediaStore#8", candidate.feedbackCaptureKey())
    }

    @Test
    fun `oppo pending file name shares the final screenshot capture key`() {
        val candidate = ScreenshotMediaCandidate(
            id = 9L,
            contentUri = "content://media/9",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L,
            displayName = ".pending-1784626552-Screenshot_2026-07-14-17-35-52-18_order.jpg"
        )

        assertEquals(
            "Screenshot_2026-07-14-17-35-52-18_order.jpg",
            candidate.feedbackCaptureKey()
        )
    }

    @Test
    fun `pending or unreadable media never enters the feedback state machine`() {
        val published = ScreenshotMediaCandidate(
            id = 10L,
            contentUri = "content://media/10",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L
        )
        val pending = published.copy(isPending = true)

        assertFalse(ScreenshotMediaReadinessPolicy.isReady(null, contentReadable = true))
        assertFalse(ScreenshotMediaReadinessPolicy.isReady(pending, contentReadable = true))
        assertFalse(ScreenshotMediaReadinessPolicy.isReady(published, contentReadable = false))
        assertTrue(ScreenshotMediaReadinessPolicy.isReady(published, contentReadable = true))
    }
}
