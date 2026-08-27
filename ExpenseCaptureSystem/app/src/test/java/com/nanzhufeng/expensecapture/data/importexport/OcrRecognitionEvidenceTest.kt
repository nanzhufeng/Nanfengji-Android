package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrRecognitionEvidenceTest {
    @Test
    fun legacyOcrCandidateGetsUnknownSingleSegmentOrigin() {
        val candidate = OcrTextCandidate(
            text = "12/19 20:45 滴滴出行 35.00",
            spatialText = "12/19 20:45 | 滴滴出行 | 35.00",
            lines = emptyList()
        )

        assertEquals(OcrRecognizerKind.UNKNOWN, candidate.origin.recognizerKind)
        assertEquals(OcrPreprocessKind.UNKNOWN, candidate.origin.preprocessKind)
        assertEquals(0, candidate.origin.segmentIndex)
        assertEquals(1, candidate.origin.segmentCount)
    }

    @Test
    fun originSummaryIncludesRecognizerPreprocessAndSegmentRange() {
        val origin = OcrRecognitionEvidence(
            recognizerKind = OcrRecognizerKind.CHINESE,
            preprocessKind = OcrPreprocessKind.DARK_LEDGER_CROP,
            segmentIndex = 2,
            segmentCount = 4,
            segmentTop = 1200,
            segmentBottom = 2800
        )

        assertEquals("中文/深色账本裁剪/分块 2/4 [1200-2800]", origin.toDisplaySummary())
    }

    @Test
    fun originRetainsCropAndInputGeometry() {
        val origin = OcrRecognitionEvidence(
            preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP,
            sourceImageWidth = 1080,
            sourceImageHeight = 2616,
            sourceCropLeft = 0,
            sourceCropTop = 1778,
            sourceCropRight = 1080,
            sourceCropBottom = 2563,
            inputImageWidth = 3456,
            inputImageHeight = 2512
        )

        assertEquals(1778, origin.sourceCropTop)
        assertEquals(2563, origin.sourceCropBottom)
        assertEquals(3456, origin.inputImageWidth)
        assertEquals(2512, origin.inputImageHeight)
    }
}
