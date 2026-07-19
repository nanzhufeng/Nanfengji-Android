package com.nanzhufeng.expensecapture.debug

import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticMode
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticParseTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrDiagnosticUiStateTest {
    @Test
    fun `running state records serial replay progress and completes with every trace`() {
        val trace1 = trace("first.jpg")
        val trace2 = trace("second.jpg")

        val running = OcrDiagnosticUiState.Idle.start(total = 2)
        assertEquals(OcrDiagnosticUiState.Running(current = 0, total = 2), running)

        val oneDone = running.append(trace1)
        assertEquals(1, oneDone.current)
        val finished = oneDone.append(trace2)

        assertTrue(finished is OcrDiagnosticUiState.Complete)
        assertEquals(listOf(trace1, trace2), (finished as OcrDiagnosticUiState.Complete).traces)
    }

    @Test
    fun `failure preserves completed traces and names the failed file with reason`() {
        val completed = trace("completed.jpg")
        val failed: OcrDiagnosticUiState = OcrDiagnosticUiState.Idle.start(total = 2)
            .append(completed)
            .fail(sourceName = "broken.jpg", reason = "OCR: IllegalStateException")

        assertTrue(failed is OcrDiagnosticUiState.Failed)
        failed as OcrDiagnosticUiState.Failed
        assertEquals(listOf(completed), failed.traces)
        assertEquals("broken.jpg", failed.sourceName)
        assertEquals("OCR: IllegalStateException", failed.reason)
    }

    @Test
    fun `safety snapshot diff is empty when identical and names every changed field`() {
        val baseline = OcrDiagnosticSafetySnapshot(
            expenseCount = 3,
            includedSpendingCents = 1250,
            screenshotEvidenceCount = 2,
            latestScreenshotEvidenceId = 9L
        )

        assertTrue(baseline.diff(baseline).isEmpty())
        assertEquals(
            listOf(
                "expenseCount",
                "includedSpendingCents",
                "screenshotEvidenceCount",
                "latestScreenshotEvidenceId"
            ),
            baseline.diff(
                baseline.copy(
                    expenseCount = 4,
                    includedSpendingCents = 1251,
                    screenshotEvidenceCount = 3,
                    latestScreenshotEvidenceId = 10L
                )
            )
        )
    }

    private fun trace(sourceName: String) = OcrDiagnosticTrace(
        runId = sourceName,
        sourceName = sourceName,
        sourceSha256 = "hash",
        sourceImageWidth = 10,
        sourceImageHeight = 20,
        mode = OcrDiagnosticMode.IMAGE_IMPORT,
        startedAtMillis = 1L,
        completedAtMillis = 2L,
        candidates = emptyList(),
        parse = OcrDiagnosticParseTrace(
            message = "ok",
            recognizedTextPreview = "",
            events = emptyList(),
            decisions = emptyList()
        )
    )
}
