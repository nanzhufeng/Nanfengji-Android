package com.nanzhufeng.expensecapture.debug.diagnostic

import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticCandidateTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticBatchTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticImageImportSummary
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticLineTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticMode
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticParseTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrDiagnosticStoreTest {
    @Test
    fun `save keeps traversal source name inside root and round trips JSON`() {
        val root = Files.createTempDirectory("ocr-diagnostic-store").toFile()
        val store = OcrDiagnosticStore(root)
        val trace = sampleTrace().copy(sourceName = "../../outside.jpg")

        val file = store.save(trace)

        assertTrue(file.canonicalPath.startsWith(root.canonicalPath + File.separator))
        assertEquals(trace, store.read(file))
    }

    @Test
    fun `export keeps full Chinese OCR text in UTF-8`() {
        val root = Files.createTempDirectory("ocr-diagnostic-store").toFile()
        val store = OcrDiagnosticStore(root)
        val output = ByteArrayOutputStream()

        store.export(sampleTrace(), output)

        assertTrue(output.toString(Charsets.UTF_8.name()).contains("完整 OCR 原文"))
    }

    @Test
    fun `export flushes but leaves caller owned output stream open`() {
        val root = Files.createTempDirectory("ocr-diagnostic-store").toFile()
        val store = OcrDiagnosticStore(root)
        val output = CloseTrackingOutputStream()

        store.export(sampleTrace(), output)

        assertFalse(output.closed)
        assertTrue(output.toString(Charsets.UTF_8.name()).contains("完整 OCR 原文"))
    }

    @Test
    fun `export batch preserves import summary and every image trace`() {
        val root = Files.createTempDirectory("ocr-diagnostic-store").toFile()
        val store = OcrDiagnosticStore(root)
        val output = ByteArrayOutputStream()
        val batch = OcrDiagnosticBatchTrace(
            runId = "batch-1",
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 100L,
            completedAtMillis = 200L,
            traces = listOf(sampleTrace(), sampleTrace().copy(runId = "run-2")),
            imageImportSummary = OcrDiagnosticImageImportSummary(
                parsedCount = 3,
                failedCount = 1,
                pendingCount = 2,
                reconciliationSummary = "7月对账通过",
                blockingReason = "候选证据不足",
                validatedMonthKeys = listOf("2026-07")
            )
        )

        store.export(batch, output)

        val json = output.toString(Charsets.UTF_8.name())
        assertTrue(json.contains("候选证据不足"))
        assertTrue(json.contains("run-1"))
        assertTrue(json.contains("run-2"))
    }

    private fun sampleTrace() = OcrDiagnosticTrace(
        runId = "run-1",
        sourceName = "样本.jpg",
        sourceSha256 = "abc123",
        sourceImageWidth = 1140,
        sourceImageHeight = 6971,
        mode = OcrDiagnosticMode.IMAGE_IMPORT,
        startedAtMillis = 100L,
        completedAtMillis = 101L,
        candidates = listOf(
            OcrDiagnosticCandidateTrace(
                recognizer = "CHINESE",
                preprocess = "LONG_TOP",
                segmentIndex = 1,
                segmentCount = 3,
                segmentTop = 0,
                segmentBottom = 1200,
                sourceImageWidth = 1140,
                sourceImageHeight = 6971,
                text = "完整 OCR 原文",
                spatialText = "完整 OCR 原文",
                lines = listOf(OcrDiagnosticLineTrace("完整 OCR 原文", 0, 0, 100, 40))
            )
        ),
        parse = OcrDiagnosticParseTrace("", "完整 OCR 原文", emptyList(), emptyList())
    )

    private class CloseTrackingOutputStream : ByteArrayOutputStream() {
        var closed = false

        override fun close() {
            closed = true
            super.close()
        }
    }
}
