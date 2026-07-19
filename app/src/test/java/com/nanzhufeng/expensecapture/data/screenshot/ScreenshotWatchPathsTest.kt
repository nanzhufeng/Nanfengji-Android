package com.nanzhufeng.expensecapture.data.screenshot

import android.os.FileObserver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotWatchPathsTest {
    @Test
    fun completedScreenshotRequestsMediaStoreReconcileWithoutGenericProcessingPrompt() {
        val events = mutableListOf<String>()

        val accepted = ScreenshotFileCompletionSignal.dispatch(
            event = FileObserver.CLOSE_WRITE,
            path = "Screenshot_2026-07-14-02-08-32.jpg",
            onFileReady = { events += "media-scan" }
        )

        assertTrue(accepted)
        assertEquals(listOf("media-scan"), events)
    }

    @Test
    fun watchesOppoSystemScreenshotFoldersBeforeMediaStoreRegistration() {
        assertEquals(
            listOf("Pictures/Screenshots", "DCIM/Screenshots"),
            ScreenshotWatchPaths.relativeDirectories()
        )
    }

    @Test
    fun mediaStoreQueryUsesTheSamePictureAndDcimFoldersAsTheFileObserver() {
        assertEquals(
            listOf("Pictures/Screenshots/", "DCIM/Screenshots/"),
            ScreenshotWatchPaths.mediaStoreRelativeDirectories()
        )
    }
}
