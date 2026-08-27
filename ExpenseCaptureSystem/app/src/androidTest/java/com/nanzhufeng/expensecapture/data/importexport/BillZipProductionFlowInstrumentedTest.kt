package com.nanzhufeng.expensecapture.data.importexport

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.MainActivityDataTransfer
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real preview and ledger mutation path on a dedicated empty emulator only. */
@RunWith(AndroidJUnit4::class)
class BillZipProductionFlowInstrumentedTest {
    @Test
    fun trustedRowsAreWrittenWhileUnresolvedCandidatesRemainForReview() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val app = context.applicationContext as ExpenseCaptureApplication
        val initialLedgerCount = app.database.expenseDao().countAll()
        assertEquals("This test requires a dedicated empty emulator ledger", 0, initialLedgerCount)

        val injectedLatest = File(context.cacheDir, "bill-zip-20260712/external-latest.jpg")
        assumeTrue("External bill ZIP sample was not injected", injectedLatest.isFile)
        val copiedAssets = ASSET_NAMES.map { assetName ->
            File(context.cacheDir, "production-flow-${assetName.hashCode()}.jpg").also { target ->
                instrumentation.context.assets.open(assetName).use { input ->
                    target.outputStream().use(input::copyTo)
                }
            }
        }
        val sources = copiedAssets + injectedLatest

        try {
            val transfer = MainActivityDataTransfer(app, context.contentResolver)
            val preview = transfer.previewImageImports(sources.map { Uri.fromFile(it) })
            val (finalReport, imageResults) = transfer.commitImageImport(
                sourceReport = preview.report,
                pendingImages = preview.pendingImages
            )
            val written = imageResults.sumOf { it.writtenCount }
            val duplicates = imageResults.sumOf { it.duplicateCount }
            val rejected = imageResults.sumOf { it.rejectedEvents.size }
            val finalLedgerCount = app.database.expenseDao().countAll()
            val summary = buildString {
                appendLine("sources=${sources.size}")
                appendLine("previewReady=${preview.report.pendingImageEvents.size}")
                appendLine("previewReview=${preview.report.imageReviewCount}")
                appendLine("previewFailures=${preview.report.imageRetryableFailureCount}")
                appendLine("previewIgnored=${preview.report.imageIgnoredCount}")
                appendLine("written=$written")
                appendLine("duplicates=$duplicates")
                appendLine("rejected=$rejected")
                appendLine("finalReview=${finalReport.imageReviewCount}")
                appendLine("ledgerCount=$finalLedgerCount")
            }
            File(context.cacheDir, "bill-zip-20260712-production-flow.txt").writeText(summary)

            assertEquals(summary, 16, preview.pendingImages.size)
            assertEquals(summary, 761, preview.report.pendingImageEvents.size)
            assertEquals(summary, 2, preview.report.imageReviewCount)
            assertEquals(summary, 0, preview.report.imageRetryableFailureCount)
            assertEquals(summary, 0, preview.report.imageIgnoredCount)
            assertEquals(summary, 761, written)
            assertEquals(summary, 85, duplicates)
            assertEquals(summary, 0, rejected)
            assertEquals(summary, 761, finalLedgerCount)
            // 2 笔候选订单 + 8 条只读对账提醒；提醒不阻塞可信流水写入。
            assertEquals(summary, 10, finalReport.imageReviewCount)
        } finally {
            copiedAssets.forEach(File::delete)
        }
    }

    private companion object {
        val ASSET_NAMES = listOf(
            "snapshot_20260520_IMG_20260520_193031.jpg",
            "snapshot_20260520_IMG_20260520_193610.jpg",
            "snapshot_20260520_QQ图片20260709220420.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-26-41-63.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-31-23-31.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-32-20-54.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-33-46-54.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-34-36-74.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-35-41-05.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-36-44-35.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-37-42-98.jpg",
            "snapshot_20260520_Screenshot_2026-05-20-19-38-24-46.jpg",
            "snapshot_20260708_Screenshot_2026-07-08-14-42-02-35.jpg",
            "snapshot_20260708_Screenshot_2026-07-08-14-42-47-60.jpg",
            "snapshot_20260708_Screenshot_2026-07-08-14-46-55-89.jpg"
        )
    }
}
