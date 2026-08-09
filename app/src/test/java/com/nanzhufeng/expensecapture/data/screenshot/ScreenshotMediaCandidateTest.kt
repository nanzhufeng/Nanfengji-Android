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

    @Test
    fun `newly published screenshot is eligible when ColorOS reports an older taken time`() {
        val candidate = ScreenshotMediaCandidate(
            id = 11L,
            contentUri = "content://media/11",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L,
            publishedAtMillis = 2_100L
        )

        assertTrue(
            ScreenshotCandidatePolicy.eligibleAfter(
                candidate = candidate,
                watermarkMillis = 2_000L,
                seenIds = emptySet()
            )
        )
    }

    @Test
    fun `old published screenshot remains ineligible after activation`() {
        val candidate = ScreenshotMediaCandidate(
            id = 12L,
            contentUri = "content://media/12",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L,
            publishedAtMillis = 1_100L
        )

        assertFalse(
            ScreenshotCandidatePolicy.eligibleAfter(
                candidate = candidate,
                watermarkMillis = 2_000L,
                seenIds = emptySet()
            )
        )
    }

    @Test
    fun `pending ColorOS row may use an already published stable file without replaying history`() {
        val pendingCurrent = ScreenshotMediaCandidate(
            id = 13L,
            contentUri = "content://media/13",
            relativePath = "Pictures/Screenshots/",
            createdAtMillis = 1_000L,
            publishedAtMillis = 2_100L,
            isPending = true
        )

        assertTrue(
            ScreenshotPendingMediaFallbackPolicy.mayUseStableFile(
                candidate = pendingCurrent,
                watermarkMillis = 2_000L,
                seenIds = emptySet()
            )
        )
        assertFalse(
            ScreenshotPendingMediaFallbackPolicy.mayUseStableFile(
                candidate = pendingCurrent,
                watermarkMillis = 2_000L,
                seenIds = setOf(13L)
            )
        )
        assertFalse(
            ScreenshotPendingMediaFallbackPolicy.mayUseStableFile(
                candidate = pendingCurrent.copy(publishedAtMillis = 1_500L),
                watermarkMillis = 2_000L,
                seenIds = emptySet()
            )
        )
    }
}
