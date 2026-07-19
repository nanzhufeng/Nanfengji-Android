package com.nanzhufeng.expensecapture.debug.diagnostic

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DryRunScreenshotCapturePersistenceTest {
    @Test
    fun insertEvidenceRejectsDuplicateMediaStoreIdWithoutWritingToRoom() = runTest {
        val persistence = DryRunScreenshotCapturePersistence()

        val firstId = persistence.insertEvidence(evidence(mediaStoreId = 7L, assetId = "sha"))

        assertTrue(firstId > 0)
        assertEquals(-1L, persistence.insertEvidence(evidence(mediaStoreId = 7L, assetId = "sha")))
        assertEquals(firstId, persistence.findEvidenceByMediaStoreId(7L)?.id)
        assertEquals(1, persistence.evidenceSnapshot().size)
    }

    @Test
    fun saveParsedEventDeduplicatesMatchingEventWithoutWritingToRoom() = runTest {
        val persistence = DryRunScreenshotCapturePersistence()

        val first = persistence.saveParsedEvent(event(amount = 17.50))
        val duplicate = persistence.saveParsedEvent(event(amount = 17.50))

        assertTrue(first.inserted)
        assertFalse(duplicate.inserted)
        assertEquals(first.expenseId, duplicate.expenseId)
        assertEquals(1, persistence.eventSnapshot().size)
    }

    @Test
    fun saveParsedEventKeepsProvenDistinctOrderWithTheSameDedupKey() = runTest {
        val persistence = DryRunScreenshotCapturePersistence()

        persistence.saveParsedEvent(event(amount = 17.50))
        val distinct = persistence.saveParsedEvent(event(amount = 17.50), provenDistinctOrder = true)

        assertTrue(distinct.inserted)
        assertEquals(2, persistence.eventSnapshot().size)
    }

    @Test
    fun listRecentResolvedEvidenceReturnsOnlyLinkedResolvedEvidenceInsideRange() = runTest {
        val persistence = DryRunScreenshotCapturePersistence()
        val importedId = persistence.insertEvidence(
            evidence(mediaStoreId = 1L, capturedAt = 1_000L, decision = ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 10L)
        )
        val duplicateId = persistence.insertEvidence(
            evidence(mediaStoreId = 2L, capturedAt = 2_000L, decision = ScreenshotCaptureDecision.DUPLICATE, linkedExpenseId = 11L)
        )
        persistence.insertEvidence(
            evidence(mediaStoreId = 3L, capturedAt = 2_500L, decision = ScreenshotCaptureDecision.REQUIRES_REVIEW)
        )
        persistence.insertEvidence(
            evidence(mediaStoreId = 4L, capturedAt = 4_000L, decision = ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 12L)
        )

        val resolved = persistence.listRecentResolvedEvidence(start = 900L, end = 3_000L)

        assertEquals(listOf(importedId, duplicateId), resolved.map { it.id })
        assertTrue(resolved.all { it.decision in setOf(ScreenshotCaptureDecision.IMPORTED, ScreenshotCaptureDecision.DUPLICATE) })
        assertTrue(resolved.all { it.linkedExpenseId != null })
    }

    @Test
    fun repairLinkedAutomaticExpenseAlwaysRefusesInDryRun() = runTest {
        val persistence = DryRunScreenshotCapturePersistence()

        assertFalse(persistence.repairLinkedAutomaticExpense(evidence(mediaStoreId = 8L), event(amount = 17.50)))
    }

    private fun evidence(
        mediaStoreId: Long,
        assetId: String = "asset-$mediaStoreId",
        capturedAt: Long = 1_000L,
        decision: ScreenshotCaptureDecision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
        linkedExpenseId: Long? = null
    ) = ScreenshotEvidenceEntity(
        mediaStoreId = mediaStoreId,
        contentUri = "content://media/$mediaStoreId",
        capturedAt = capturedAt,
        observedAt = capturedAt,
        rawText = "evidence-$mediaStoreId",
        linkedExpenseId = linkedExpenseId,
        decision = decision,
        decisionReason = "test",
        assetId = assetId,
        sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
    )

    private fun event(amount: Double) = ParsedExpenseEvent(
        amount = amount,
        merchant = "Test merchant",
        normalizedMerchant = "test merchant",
        rawText = "raw",
        l1Category = L1Category.OTHER_ABNORMAL,
        region = Region.CN,
        timestamp = 60_000L,
        sourceType = SourceType.IMAGE,
        eventType = EventType.EXPENSE,
        confidence = 1.0
    )
}
