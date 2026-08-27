package com.nanzhufeng.expensecapture.data.importexport

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Dry-run regression harness for the user-provided bill ZIP.
 *
 * It executes the production OCR and composite analyzer, but never opens the ledger database or
 * invokes a mutation use case. Fifteen immutable source images already live in androidTest assets;
 * the newest image is injected into the target cache as `bill-zip-20260712/external-latest.jpg`.
 */
@RunWith(AndroidJUnit4::class)
class BillZipCompositeImportInstrumentedTest {
    private val importedAt = LocalDateTime.of(2026, 7, 17, 12, 0)
        .atZone(ZoneId.of("Asia/Shanghai"))
        .toInstant()
        .toEpochMilli()

    @Test
    fun userBillZip_runsThroughProductionCompositeAnalyzerWithoutLedgerWrites() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val analyzer = ImageImportAnalyzer(importedAt = { importedAt })
        val injectedLatest = File(context.cacheDir, "bill-zip-20260712/external-latest.jpg")
        assumeTrue("External bill ZIP sample was not injected", injectedLatest.isFile)

        val sources = ASSET_NAMES.map { assetName ->
            SampleSource(assetName) {
                File(context.cacheDir, "bill-zip-${assetName.hashCode()}.jpg").also { target ->
                    instrumentation.context.assets.open(assetName).use { input ->
                        target.outputStream().use(input::copyTo)
                    }
                }
            }
        } + SampleSource("Screenshot_2026-07-12-00-28-19-09.jpg") { injectedLatest }

        val traces = sources.mapIndexed { index, source ->
            val imageFile = source.materialize()
            try {
                val candidates = ImageTextRecognizer.recognizeOcrCandidatesFromUri(
                    context = context,
                    uri = Uri.fromFile(imageFile)
                )
                analyzer.analyzeCandidates(index + 1, candidates)
            } finally {
                if (imageFile != injectedLatest) imageFile.delete()
            }
        }
        val combined = analyzer.combine(traces)
        val summary = buildString {
            appendLine("index\tsource\tcandidates\tparsed\tready\troute\tdisposition\treview\tfailure")
            traces.zip(sources).forEach { (trace, source) ->
                appendLine(
                    listOf(
                        trace.index,
                        source.name,
                        trace.candidates.size,
                        trace.parseResult.events.size,
                        trace.readyEvents.size,
                        trace.decisionRoute,
                        trace.disposition,
                        trace.report.imageReviewCount,
                        trace.failureStage ?: ""
                    ).joinToString("\t")
                )
            }
            appendLine(
                "TOTAL\t${traces.size}\tparsed=${traces.sumOf { it.parseResult.events.size }}" +
                    "\tready=${combined.report.pendingImageEvents.size}" +
                    "\treview=${combined.report.imageReviewCount}" +
                    "\tfailures=${combined.report.imageRetryableFailureCount}"
            )
        }
        File(context.cacheDir, "bill-zip-20260712-diagnostic.tsv").writeText(summary)

        assertEquals(summary, 16, traces.size)
        assertTrue(summary, traces.all { it.failureStage == null })
        assertTrue(summary, traces.all { it.candidates.isNotEmpty() })
    }

    private data class SampleSource(
        val name: String,
        val materialize: () -> File
    )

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
