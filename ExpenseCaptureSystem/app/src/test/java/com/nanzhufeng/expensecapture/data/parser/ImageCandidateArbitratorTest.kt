package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageCandidateArbitratorTest {
    @Test
    fun resolvesSpatialRowEvidenceOverTextOnlyDuplicate() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(spatialCandidate("滴滴出行", 35.0), textOnlyCandidate("滴滴出行", 35.0))
        )

        assertEquals(listOf(35.0), result.acceptedEvents.map { it.amount })
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
        assertTrue(result.decisions.single().reason.contains("空间行"))
    }

    @Test
    fun resolvesExactShortMerchantConsensusFromIndependentSpatialRecognizers() {
        val firstOrigin = OcrRecognitionEvidence(
            preprocessKind = com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind.DARK_LEDGER_CROP,
            segmentTop = 6_448,
            segmentBottom = 9_048,
            sourceImageWidth = 2_248,
            sourceImageHeight = 16_953
        )
        val secondOrigin = firstOrigin.copy(
            preprocessKind = com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind.DARK_HIGH_CONTRAST
        )
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("转账", 3_000.0, origin = firstOrigin, quality = ImageMerchantQuality.DAMAGED),
                spatialCandidate("转账", 3_000.0, origin = secondOrigin, quality = ImageMerchantQuality.DAMAGED)
            )
        )

        assertEquals(listOf(3_000.0), result.acceptedEvents.map { it.amount })
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
        assertTrue(result.decisions.single().reason.contains("独立空间识别"))
    }

    @Test
    fun keepsSameAmountDifferentReadableMerchantsAsSeparateEvents() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(spatialCandidate("滴滴出行", 35.0, row = 2), spatialCandidate("美团外卖", 35.0, row = 7))
        )

        assertEquals(2, result.acceptedEvents.size)
        assertTrue(result.decisions.all { it.status == ImageCandidateDecisionStatus.PASSTHROUGH })
    }

    @Test
    fun damagedLatinVariantsDoNotBridgeDifferentSourceRowsWithTheSameMinuteAndAmount() {
        val source = OcrRecognitionEvidence(
            segmentTop = 14_508,
            segmentBottom = 17_108,
            sourceImageWidth = 2_248,
            sourceImageHeight = 17_309
        )
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("无印良品A类枕套", 49.5, row = 10, origin = source, boxRow = 408),
                spatialCandidate("EED R A", 49.5, row = 10, origin = source, boxRow = 408, quality = ImageMerchantQuality.DAMAGED),
                spatialCandidate("EED S", 49.5, row = 18, origin = source, boxRow = 416, quality = ImageMerchantQuality.DAMAGED),
                spatialCandidate("无印良品新疆棉枕套", 49.5, row = 18, origin = source, boxRow = 416)
            )
        )

        assertEquals(
            setOf("无印良品A类枕套", "无印良品新疆棉枕套"),
            result.acceptedEvents.map { it.merchant }.toSet()
        )
        assertEquals(2, result.acceptedEvents.size)
    }

    @Test
    fun keepsSameMerchantSameMinuteDifferentAmountsOnDifferentRowsAsSeparateEvents() {
        val source = OcrRecognitionEvidence(
            segmentTop = 11_284,
            segmentBottom = 13_884,
            sourceImageWidth = 2_248,
            sourceImageHeight = 17_309
        )
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("老醋三样、炭烤鸡皮、尖椒包香肠", 0.3, row = 10, origin = source, boxRow = 100),
                spatialCandidate("老醋三样、炭烤鸡皮、尖椒包香肠", 6.0, row = 11, origin = source, boxRow = 104),
                spatialCandidate("老醋三样、炭烤鸡皮、尖椒包香肠", 2.3, row = 12, origin = source, boxRow = 108)
            )
        )

        assertEquals(listOf(0.3, 2.3, 6.0), result.acceptedEvents.map { it.amount }.sorted())
        assertTrue(result.decisions.all { it.status == ImageCandidateDecisionStatus.PASSTHROUGH })
    }

    @Test
    fun keepsSpatialRowsButRoutesConflictingAggregateAmountsToReview() {
        val source = OcrRecognitionEvidence(
            segmentTop = 11_284,
            segmentBottom = 13_884,
            sourceImageWidth = 2_248,
            sourceImageHeight = 17_309
        )
        val merchant = "老醋三样、炭烤鸡皮、尖椒包香肠"
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate(merchant, 0.3, row = 10, origin = source, boxRow = 100),
                spatialCandidate(merchant, 6.0, row = 11, origin = source, boxRow = 104),
                spatialCandidate(merchant, 2.3, row = 12, origin = source, boxRow = 108),
                aggregateCandidate(merchant, 18.0),
                aggregateCandidate(merchant, 0.0)
            )
        )

        assertEquals(listOf(0.3, 2.3, 6.0), result.acceptedEvents.map { it.amount }.sorted())
        assertEquals(1, result.decisions.count { it.status == ImageCandidateDecisionStatus.UNRESOLVED })
        assertTrue(result.decisions.single { it.status == ImageCandidateDecisionStatus.UNRESOLVED }
            .reason.contains("仅供人工复核"))
    }

    @Test
    fun prefersTheBestSupportedSpatialIdentityWhenOneRecognizerAddsAnAmountDigit() {
        val baseOrigin = OcrRecognitionEvidence(
            segmentTop = 9_898,
            segmentBottom = 12_178,
            sourceImageWidth = 2_248,
            sourceImageHeight = 16_953
        )
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("党费", 45.0, origin = baseOrigin, boxRow = 260),
                spatialCandidate(
                    "党费",
                    5.0,
                    origin = baseOrigin.copy(
                        preprocessKind = com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind.DARK_HIGH_CONTRAST
                    ),
                    boxRow = 260
                ),
                spatialCandidate(
                    "党费",
                    5.0,
                    origin = baseOrigin.copy(
                        recognizerKind = com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind.LATIN
                    ),
                    boxRow = 260
                ),
                spatialCandidate(
                    "党费",
                    5.0,
                    origin = baseOrigin.copy(
                        recognizerKind = com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind.LATIN,
                        preprocessKind = com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind.DARK_HIGH_CONTRAST,
                    ),
                    boxRow = 260
                ),
                aggregateCandidate("党费", 45.0),
                aggregateCandidate("党费", 5.0)
            )
        )

        assertEquals(listOf(5.0), result.acceptedEvents.map { it.amount })
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
    }

    @Test
    fun keepsDifferentAmountsOnTheSameSpatialRowForManualReview() {
        val source = OcrRecognitionEvidence(
            segmentTop = 1_414,
            segmentBottom = 3_694,
            sourceImageWidth = 1_140,
            sourceImageHeight = 6_971
        )
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("苏州大学附属医院", 22.0, row = 10, origin = source, boxRow = 100),
                spatialCandidate("苏州大学附属医院", 476.0, row = 11, origin = source, boxRow = 100)
            )
        )

        assertTrue(result.acceptedEvents.isEmpty())
        assertEquals(ImageCandidateDecisionStatus.UNRESOLVED, result.decisions.single().status)
    }

    @Test
    fun marksConflictingTextOnlyCandidatesUnresolved() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(textOnlyCandidate("滴滴出行", 35.0), textOnlyCandidate("滴滴出行", 53.0))
        )

        assertTrue(result.acceptedEvents.isEmpty())
        assertEquals(ImageCandidateDecisionStatus.UNRESOLVED, result.decisions.single().status)
        assertTrue(result.decisions.single().reason.contains("证据不足"))
    }

    @Test
    fun mergesReadableMerchantVariantsOnlyWhenTheyShareTheSameSpatialLedgerRow() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("牛肉烫饭羊肉串", 43.8, row = 44),
                spatialCandidate("牛肉饭羊肉", 43.8, row = 44)
            )
        )

        assertEquals(1, result.acceptedEvents.size)
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
    }

    @Test
    fun mergesReadableMerchantVariantsWhenOcrMovesTheSameLedgerRowByOneLine() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("巴菲特致股东的信,巴菲特之道", 107.2, row = 18),
                spatialCandidate("巴菲特致股东的信已菲特之道", 107.2, row = 19)
            )
        )

        assertEquals(1, result.acceptedEvents.size)
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
    }

    @Test
    fun mergesOneCharacterMerchantVariantsOnlyWhenTheirSourceSegmentsOverlap() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate(
                    merchant = "香港大火香港红十字会捐款",
                    amount = 454.0,
                    row = 27,
                    origin = OcrRecognitionEvidence(segmentTop = 0, segmentBottom = 2585, sourceImageWidth = 2248, sourceImageHeight = 17309)
                ),
                spatialCandidate(
                    merchant = "香港大义香港红十字会捐款",
                    amount = 454.0,
                    row = 7,
                    origin = OcrRecognitionEvidence(segmentTop = 1612, segmentBottom = 4212, sourceImageWidth = 2248, sourceImageHeight = 17309)
                )
            )
        )

        assertEquals(1, result.acceptedEvents.size)
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
    }

    @Test
    fun sameSourceCoordinatesAcrossLongImageSegmentsUseMerchantOcrConsensus() {
        val source = OcrRecognitionEvidence(
            segmentTop = 1_414,
            segmentBottom = 3_694,
            sourceImageWidth = 1_140,
            sourceImageHeight = 9_953
        )
        val overlapping = source.copy(segmentTop = 0, segmentBottom = 2_280)
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(
                spatialCandidate("香辣毛豆,奇多,旺旺蔬菜卷", 22.28, row = 10, origin = source, boxRow = 54),
                spatialCandidate("香辣毛豆,奇多,旺旺蔬菜薯卷", 22.28, row = 12, origin = source, boxRow = 54),
                spatialCandidate("香辣毛豆,奇多旺旺蔬菜薯卷", 22.28, row = 26, origin = overlapping, boxRow = 54)
            )
        )

        assertEquals(1, result.acceptedEvents.size)
        assertEquals("香辣毛豆,奇多,旺旺蔬菜薯卷", result.acceptedEvents.single().merchant)
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
    }

    private fun spatialCandidate(
        merchant: String,
        amount: Double,
        row: Int = 2,
        origin: OcrRecognitionEvidence = OcrRecognitionEvidence(),
        boxRow: Int = row,
        quality: ImageMerchantQuality = ImageMerchantQuality.READABLE
    ): ImageExpenseCandidate =
        candidate(
            merchant = merchant,
            amount = amount,
            path = ImageCandidateParsePath.SPATIAL_ROW,
            quality = quality,
            dateTimeBox = OcrLineBox("12/19 20:45", 20, boxRow * 40, 180, boxRow * 40 + 32),
            merchantBox = OcrLineBox(merchant, 20, boxRow * 40 + 35, 240, boxRow * 40 + 67),
            amountBox = OcrLineBox("$amount", 500, boxRow * 40 + 35, 650, boxRow * 40 + 67),
            origin = origin,
            row = row
        )

    private fun textOnlyCandidate(merchant: String, amount: Double): ImageExpenseCandidate =
        candidate(merchant, amount, ImageCandidateParsePath.TEXT, ImageMerchantQuality.DAMAGED, null, null, null)

    private fun aggregateCandidate(merchant: String, amount: Double): ImageExpenseCandidate =
        candidate(merchant, amount, ImageCandidateParsePath.TEXT_AGGREGATE, ImageMerchantQuality.DAMAGED, null, null, null)

    private fun candidate(
        merchant: String,
        amount: Double,
        path: ImageCandidateParsePath,
        quality: ImageMerchantQuality,
        dateTimeBox: OcrLineBox?,
        merchantBox: OcrLineBox?,
        amountBox: OcrLineBox?,
        origin: OcrRecognitionEvidence = OcrRecognitionEvidence(),
        row: Int = 2
    ): ImageExpenseCandidate {
        val event = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            rawText = merchant,
            l1Category = L1Category.TRANSPORT,
            region = Region.CN,
            timestamp = 1766151900000L,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.72
        )
        return ImageExpenseCandidate(
            event = event,
            origin = origin,
            parsePath = path,
            dateTimeEvidence = ImageCandidateFieldEvidence("12/19 20:45", row, dateTimeBox),
            merchantEvidence = ImageCandidateFieldEvidence(merchant, row, merchantBox),
            amountEvidence = ImageCandidateFieldEvidence(amount.toString(), row, amountBox),
            merchantQuality = quality,
            hasDayTotalSupport = false
        )
    }
}
