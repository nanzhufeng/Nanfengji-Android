package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCaptureStoragePolicyTest {
    @Test
    fun removesOnlyTerminalImportedOrDuplicateScreenshotsWhenUserEnabledAndAuthorized() {
        assertTrue(
            ScreenshotCaptureStoragePolicy.shouldDelete(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = true,
                hasAllFilesAccess = true
            )
        )
        assertTrue(
            ScreenshotCaptureStoragePolicy.shouldDelete(
                ScreenshotCaptureDecision.DUPLICATE,
                autoDeleteEnabled = true,
                hasAllFilesAccess = true
            )
        )
        assertFalse(
            ScreenshotCaptureStoragePolicy.shouldDelete(
                ScreenshotCaptureDecision.REQUIRES_REVIEW,
                autoDeleteEnabled = true,
                hasAllFilesAccess = true
            )
        )
        assertFalse(
            ScreenshotCaptureStoragePolicy.shouldDelete(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = false,
                hasAllFilesAccess = true
            )
        )
        assertFalse(
            ScreenshotCaptureStoragePolicy.shouldDelete(
                ScreenshotCaptureDecision.IMPORTED,
                autoDeleteEnabled = true,
                hasAllFilesAccess = false
            )
        )
    }
}
