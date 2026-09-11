package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCaptureReliabilityTest {
    @Test
    fun currentItemUriBypassesHistoricalReconcileWhileCollectionSignalsKeepFallback() {
        assertFalse(
            ScreenshotMediaSignalRoutingPolicy.requiresReconcile(
                hasSpecificItemUris = true,
                allSpecificItemsHandled = true
            )
        )
        assertTrue(
            ScreenshotMediaSignalRoutingPolicy.requiresReconcile(
                hasSpecificItemUris = true,
                allSpecificItemsHandled = false
            )
        )
        assertTrue(
            ScreenshotMediaSignalRoutingPolicy.requiresReconcile(
                hasSpecificItemUris = false,
                allSpecificItemsHandled = false
            )
        )
    }

    @Test
    fun legacyInstallMigratesToRecentCatchUpInsteadOfRescanningAllHistory() {
        assertEquals(
            700_000L,
            ScreenshotDiscoveryCursorPolicy.migratedCursorMillis(
                activationWatermarkMillis = 100_000L,
                nowMillis = 1_000_000L
            )
        )
        assertEquals(
            950_000L,
            ScreenshotDiscoveryCursorPolicy.migratedCursorMillis(
                activationWatermarkMillis = 950_000L,
                nowMillis = 1_000_000L
            )
        )
    }

    @Test
    fun discoveryCursorQueriesOnlyARecentLookbackWithoutChangingActivationBoundary() {
        val activation = 1_000L
        val cursor = 100_000L

        assertEquals(
            70_000L,
            ScreenshotDiscoveryCursorPolicy.queryAfterMillis(
                activationWatermarkMillis = activation,
                discoveryCursorMillis = cursor
            )
        )
        assertEquals(
            100_000L,
            ScreenshotDiscoveryCursorPolicy.nextCursorMillis(
                currentCursorMillis = cursor,
                latestPublishedAtMillis = 90_000L
            )
        )
        assertEquals(
            120_000L,
            ScreenshotDiscoveryCursorPolicy.nextCursorMillis(
                currentCursorMillis = cursor,
                latestPublishedAtMillis = 120_000L
            )
        )
    }

    @Test
    fun orderedSeenHistoryNeverAlternatesRecentlyProcessedMediaIds() {
        val migrated = ScreenshotSeenHistory.decode(
            encodedOrder = null,
            legacyIds = (1L..200L).shuffled().toSet()
        )
        val first = ScreenshotSeenHistory.append(migrated, id = 1_000_154_931L, maxSize = 200)
        val restored = ScreenshotSeenHistory.decode(
            encodedOrder = ScreenshotSeenHistory.encode(first),
            legacyIds = emptySet()
        )
        val second = ScreenshotSeenHistory.append(restored, id = 1_000_154_932L, maxSize = 200)

        assertTrue(1_000_154_931L in second)
        assertTrue(1_000_154_932L in second)
        assertEquals(200, second.size)
    }

    @Test
    fun unrelatedScreenshotCannotDismissActivePrompt() {
        assertTrue(ScreenshotOverlaySessionPolicy.canDismiss("order-a", "order-a"))
        assertFalse(ScreenshotOverlaySessionPolicy.canDismiss("order-a", "ordinary-image-b"))
        assertFalse(ScreenshotOverlaySessionPolicy.canDismiss(null, "ordinary-image-b"))
        assertTrue(ScreenshotOverlaySessionPolicy.canDismiss("order-a", null))
    }

    @Test
    fun terminalStateCannotFlashOverAJustAttachedProcessingPrompt() {
        assertEquals(8_000L, ScreenshotOverlaySessionPolicy.processingSafetyTimeoutMillis())
        assertEquals(
            900L,
            ScreenshotOverlaySessionPolicy.terminalDelayMillis(
                activeCaptureKey = "order-a",
                processingVisibleAtMillis = 10_000L,
                requestedCaptureKey = "order-a",
                nowMillis = 10_300L
            )
        )
        assertEquals(
            0L,
            ScreenshotOverlaySessionPolicy.terminalDelayMillis(
                activeCaptureKey = "order-a",
                processingVisibleAtMillis = 10_000L,
                requestedCaptureKey = "order-a",
                nowMillis = 11_500L
            )
        )
    }

    @Test
    fun oldTerminalCannotCancelOrReplaceANewerScreenshotSession() {
        assertFalse(
            ScreenshotOverlaySessionPolicy.canPresentTerminal(
                activeCaptureKey = "new-order",
                pendingProcessingKey = null,
                requestedCaptureKey = "old-order"
            )
        )
        assertFalse(
            ScreenshotOverlaySessionPolicy.canPresentTerminal(
                activeCaptureKey = "old-order",
                pendingProcessingKey = "new-order",
                requestedCaptureKey = "old-order"
            )
        )
        assertTrue(
            ScreenshotOverlaySessionPolicy.canPresentTerminal(
                activeCaptureKey = "new-order",
                pendingProcessingKey = null,
                requestedCaptureKey = "new-order"
            )
        )
    }

    @Test
    fun fullOcrTerminalCanStartAFeedbackSessionWhenFastProbeMissed() {
        assertTrue(
            ScreenshotOverlaySessionPolicy.canPresentTerminal(
                activeCaptureKey = null,
                pendingProcessingKey = null,
                requestedCaptureKey = "order-confirmed-by-full-ocr"
            )
        )
    }

    @Test
    fun recognizedScreenshotIsConsumedOnlyAfterItsTerminalPromptActuallyAttaches() {
        assertFalse(
            ScreenshotCaptureCommitPolicy.shouldCommitSeen(
                ScreenshotCaptureDecision.IMPORTED,
                terminalAttached = false
            )
        )
        assertFalse(
            ScreenshotCaptureCommitPolicy.shouldDeleteExternal(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = true,
                hasAllFilesAccess = true,
                terminalAttached = false
            )
        )
        assertTrue(
            ScreenshotCaptureCommitPolicy.shouldCommitSeen(
                ScreenshotCaptureDecision.IMPORTED,
                terminalAttached = true
            )
        )
        assertTrue(
            ScreenshotCaptureCommitPolicy.shouldDeleteExternal(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = true,
                hasAllFilesAccess = true,
                terminalAttached = true
            )
        )
        assertFalse(
            ScreenshotCaptureCommitPolicy.shouldDeleteExternal(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = false,
                hasAllFilesAccess = true,
                terminalAttached = true
            )
        )
        assertTrue(
            ScreenshotCaptureCommitPolicy.shouldCommitSeen(
                ScreenshotCaptureDecision.IGNORED,
                terminalAttached = false
            )
        )
    }
}
