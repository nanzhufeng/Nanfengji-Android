package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCaptureStoragePolicyTest {
    @Test
    fun removesImportedAndDuplicateScreenshotsWhenAllFilesAccessIsAvailable() {
        assertTrue(ScreenshotCaptureStoragePolicy.shouldDelete(ScreenshotCaptureDecision.IMPORTED, hasAllFilesAccess = true))
        assertTrue(ScreenshotCaptureStoragePolicy.shouldDelete(ScreenshotCaptureDecision.DUPLICATE, hasAllFilesAccess = true))
        assertFalse(ScreenshotCaptureStoragePolicy.shouldDelete(ScreenshotCaptureDecision.REQUIRES_REVIEW, hasAllFilesAccess = true))
        assertFalse(ScreenshotCaptureStoragePolicy.shouldDelete(ScreenshotCaptureDecision.IMPORTED, hasAllFilesAccess = false))
    }
}
