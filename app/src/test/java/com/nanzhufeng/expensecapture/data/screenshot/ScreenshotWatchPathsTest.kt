package com.nanzhufeng.expensecapture.data.screenshot

import android.os.FileObserver
import java.io.File
import java.nio.file.Files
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

    @Test
    fun coldStartCatchUpReturnsOnlyRecentScreenshotsAndCoalescesPendingRename() {
        val root = Files.createTempDirectory("screenshot-cold-catch-up").toFile()
        try {
            val pictureDirectory = File(root, "Pictures/Screenshots").apply { mkdirs() }
            val dcimDirectory = File(root, "DCIM/Screenshots").apply { mkdirs() }
            val now = 100_000L
            val pending = File(
                pictureDirectory,
                ".pending-1-Screenshot_2026-07-20-12-00-00-00_order.jpg"
            ).apply {
                writeText("pending")
                setLastModified(now - 300L)
            }
            File(pictureDirectory, "Screenshot_2026-07-20-12-00-00-00_order.jpg").apply {
                writeText("renamed")
                setLastModified(now - 200L)
            }
            val second = File(dcimDirectory, "Screenshot_2026-07-20-12-00-01-00_order.png").apply {
                writeText("second")
                setLastModified(now - 100L)
            }
            File(pictureDirectory, "Screenshot_2026-07-20-11-59-00-00_old.jpg").apply {
                writeText("old")
                setLastModified(now - 10_000L)
            }
            File(pictureDirectory, "invoice.jpg").apply {
                writeText("not-screen")
                setLastModified(now - 50L)
            }

            val result = ScreenshotWatchPaths.recentScreenshotFiles(
                externalStorageRoot = root,
                nowMillis = now,
                maxAgeMillis = 5_000L
            )

            assertEquals(2, result.size)
            assertEquals(second.name, result[0].name)
            assertEquals(
                setOf(
                    "Screenshot_2026-07-20-12-00-00-00_order.jpg",
                    "Screenshot_2026-07-20-12-00-01-00_order.png"
                ),
                result.map { ScreenshotCaptureKey.fromDisplayName(it.name) }.toSet()
            )
            assertTrue(pending.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
