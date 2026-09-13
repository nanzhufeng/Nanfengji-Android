package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.evidence.EvidenceImportResult
import com.nanzhufeng.expensecapture.data.evidence.EvidenceInput
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceIngestion
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceStore
import com.nanzhufeng.expensecapture.data.evidence.AutomaticImageIngestionResult
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotPrivateEvidenceFlowTest {
    @Test
    fun `model-first automatic screenshot never invokes local ocr`() = runTest {
        val events = mutableListOf<String>()
        val ingestion = ImageEvidenceIngestion(RecordingStore(events)) { _, _ ->
            events += "ocr"
            error("model-first must not invoke OCR")
        }

        val result = ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            isLikelyTransaction = { false },
            modelFirst = true,
            capture = { _, candidates ->
                events += "model:${candidates.size}"
                ScreenshotCaptureDecision.IGNORED
            },
            deleteExternal = { events += "delete"; true }
        )

        assertTrue(result is AutomaticImageIngestionResult.Captured)
        assertEquals(listOf("copy", "model:0", "open"), events)
        assertFalse(events.contains("ocr"))
    }

    @Test
    fun `processing feedback starts only after a transaction is identified`() = runTest {
        val events = mutableListOf<String>()
        val store = RecordingStore(events)
        val ingestion = ImageEvidenceIngestion(store) { open, _ ->
            events += "ocr"
            open().close()
            transactionCandidates()
        }

        ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            onProcessingStarted = { events += "processing" },
            isLikelyTransaction = { true },
            capture = { _, _ -> events += "capture"; ScreenshotCaptureDecision.IMPORTED },
            deleteExternal = { true }
        )

        assertTrue(events.indexOf("ocr") < events.indexOf("processing"))
        assertTrue(events.indexOf("processing") < events.indexOf("capture"))
    }

    @Test
    fun `copy failure stops before ocr capture and external deletion`() = runTest {
        val events = mutableListOf<String>()
        val store = RecordingStore(events, importFailure = "disk full")
        val ingestion = ImageEvidenceIngestion(store) { open, _ ->
            events += "ocr"
            open().close()
            transactionCandidates()
        }

        val result = ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            isLikelyTransaction = { true },
            capture = { _, _ -> events += "capture"; ScreenshotCaptureDecision.IMPORTED },
            deleteExternal = { events += "delete"; true }
        )

        assertTrue(result is AutomaticImageIngestionResult.CopyFailed)
        assertEquals(listOf("copy"), events)
    }

    @Test
    fun `ordinary screenshot is discarded only while unreferenced and never creates evidence`() = runTest {
        val events = mutableListOf<String>()
        val store = RecordingStore(events)
        val ingestion = ImageEvidenceIngestion(store) { open, _ ->
            events += "ocr"
            open().close()
            listOf(OcrTextCandidate("天气预报", "天气预报", emptyList()))
        }

        val result = ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            isLikelyTransaction = { false },
            capture = { _, _ -> events += "capture"; ScreenshotCaptureDecision.IMPORTED },
            deleteExternal = { events += "delete"; true }
        )

        assertTrue(result is AutomaticImageIngestionResult.Ignored)
        assertEquals(listOf("copy", "ocr", "open", "discard"), events)
        assertFalse(events.contains("capture"))
        assertFalse(events.contains("delete"))
    }

    @Test
    fun `ordinary screenshot never starts the processing prompt`() = runTest {
        val events = mutableListOf<String>()
        val ingestion = ImageEvidenceIngestion(RecordingStore(events)) { open, _ ->
            events += "ocr"
            open().close()
            listOf(OcrTextCandidate("天气预报", "天气预报", emptyList()))
        }

        ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            onProcessingStarted = { events += "processing" },
            isLikelyTransaction = { false },
            capture = { _, _ -> events += "capture"; ScreenshotCaptureDecision.IMPORTED },
            deleteExternal = { events += "delete"; true }
        )

        assertFalse(events.contains("processing"))
        assertFalse(events.contains("capture"))
    }

    @Test
    fun `external screenshot deletion requires verified private reopen and imported decision`() = runTest {
        val events = mutableListOf<String>()
        val store = RecordingStore(events)
        val ingestion = ImageEvidenceIngestion(store) { open, _ ->
            events += "ocr"
            open().close()
            transactionCandidates()
        }

        val result = ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            isLikelyTransaction = { true },
            capture = { asset, _ ->
                events += "capture:${asset.assetId}"
                ScreenshotCaptureDecision.IMPORTED
            },
            deleteExternal = { events += "delete"; true }
        )

        assertTrue(result is AutomaticImageIngestionResult.Captured)
        assertEquals(listOf("copy", "ocr", "open", "capture:asset-1", "open", "delete"), events)
    }

    @Test
    fun `unverified insert conflict keeps external image and discards only unreferenced private asset`() = runTest {
        val events = mutableListOf<String>()
        val ingestion = ImageEvidenceIngestion(RecordingStore(events)) { open, _ ->
            events += "ocr"
            open().close()
            transactionCandidates()
        }

        val result = ingestion.runAutomatic(
            input = input(),
            hasAllFilesAccess = true,
            isLikelyTransaction = { true },
            capture = { _, _ -> events += "capture-conflict"; ScreenshotCaptureDecision.REQUIRES_REVIEW },
            deleteExternal = { events += "delete"; true }
        )

        assertTrue(result is AutomaticImageIngestionResult.Captured)
        assertEquals(
            listOf("copy", "ocr", "open", "capture-conflict", "open", "discard"),
            events
        )
        assertFalse(events.contains("delete"))
    }

    private fun input() = EvidenceInput(
        open = { ByteArrayInputStream(byteArrayOf(1, 2, 3)) },
        mimeType = "image/png",
        source = EvidenceAssetSource.AUTO_SCREENSHOT,
        capturedAt = 10L
    )

    private fun transactionCandidates() = listOf(
        OcrTextCandidate("支付成功\n金额 12.34", "支付成功\n金额 12.34", emptyList())
    )
}

private class RecordingStore(
    private val events: MutableList<String>,
    private val importFailure: String? = null
) : ImageEvidenceStore {
    private val asset = EvidenceAssetEntity(
        assetId = "asset-1",
        sha256 = "a".repeat(64),
        relativePath = "originals/hash.png",
        mimeType = "image/png",
        extension = "png",
        byteSize = 3,
        width = 1,
        height = 1,
        source = EvidenceAssetSource.AUTO_SCREENSHOT,
        status = EvidenceAssetStatus.AVAILABLE,
        createdAt = 10L,
        updatedAt = 10L
    )

    override suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult {
        events += "copy"
        return importFailure?.let(EvidenceImportResult::Failed)
            ?: EvidenceImportResult.Stored(asset, reused = false)
    }

    override fun open(asset: EvidenceAssetEntity): InputStream {
        events += "open"
        return ByteArrayInputStream(byteArrayOf(1, 2, 3))
    }

    override suspend fun discardIfUnreferenced(assetId: String): Boolean {
        events += "discard"
        return true
    }
}
