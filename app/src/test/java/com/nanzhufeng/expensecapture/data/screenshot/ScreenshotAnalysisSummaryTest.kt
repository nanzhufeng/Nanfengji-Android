package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAnalysisSummaryTest {
    @Test
    fun persistedScreenshotEvidenceBatchCanReplayWithoutEmbeddingPrivateDataInTests() {
        val inputPath = System.getenv("NANFENGJI_SCREENSHOT_BATCH_REPLAY_FILE") ?: return
        val outputPath = checkNotNull(System.getenv("NANFENGJI_SCREENSHOT_BATCH_REPLAY_OUTPUT"))
        val output = File(outputPath)
        val rows = File(inputPath).useLines { lines ->
            lines.filter(String::isNotBlank)
                .map { line -> Json.parseToJsonElement(line).jsonObject }
                .toList()
        }
        val history = rows.map { row ->
            HistoricalOrderFacts(
                evidenceId = row.getValue("id").jsonPrimitive.content.toLong(),
                linkedExpenseId = null,
                capturedAt = row.getValue("capturedAt").jsonPrimitive.content.toLong(),
                rawText = row["rawText"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                parsedAmount = row["parsedAmount"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                parsedMerchant = row["parsedMerchant"]?.jsonPrimitive?.contentOrNull,
                analysisSummary = row["analysisSummary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                repairEligible = false
            )
        }

        output.bufferedWriter().use { writer ->
            writer.appendLine("id\tmode\tcandidateCount\taction\treasonCode\tmerchant\tamount\ttimestamp\torderId\tevents\tl1\tl2\teventType\tregion\tissues")
            rows.forEach { row ->
                    val id = row.getValue("id").jsonPrimitive.content
                    val capturedAt = row.getValue("capturedAt").jsonPrimitive.content.toLong()
                    val rawText = row["rawText"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val stored = row["analysisSummary"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf(String::isNotBlank)
                        ?.let(ScreenshotAnalysisSummaryCodec::decode)
                    val candidates = stored?.ocrCandidates.orEmpty()
                    val mode = if (candidates.isNotEmpty()) "EXACT_CANDIDATES" else "LEGACY_RAW_TEXT"
                    val replay = if (candidates.isNotEmpty()) {
                        ScreenshotAnalysisEngine.analyze(
                            candidates = candidates.map(ScreenshotOcrCandidateSummary::toOcrTextCandidate),
                            capturedAt = capturedAt,
                            historicalOrders = history.filterNot { it.evidenceId.toString() == id }
                        )
                    } else {
                        ScreenshotAnalysisEngine.analyze(
                            candidates = listOf(OcrTextCandidate(text = rawText, spatialText = rawText, lines = emptyList())),
                            capturedAt = capturedAt,
                            historicalOrders = history.filterNot { it.evidenceId.toString() == id }
                        )
                    }
                    val facts = replay.orderDecision.facts
                    val draft = replay.orderDecision.reviewSuggestion?.draft
                    val merchant = facts?.merchant ?: draft?.merchant
                    val amount = facts?.settlementAmount ?: draft?.amount
                    val timestamp = facts?.transactionTimestamp ?: draft?.timestamp
                    val primaryEvent = replay.orderDecision.eventDecisions.firstOrNull()?.event
                    val issues = replay.orderDecision.reviewSuggestion?.issues.orEmpty()
                        .joinToString(",") { it.code.name }

                    writer.appendLine(
                        listOf(
                            id,
                            mode,
                            candidates.size.toString(),
                            replay.orderDecision.overallAction.name,
                            replay.orderDecision.reasonCode.name,
                            merchant.tsvSafe(),
                            amount?.toString().orEmpty(),
                            timestamp?.toString().orEmpty(),
                            facts?.orderId.orEmpty(),
                            replay.orderDecision.eventDecisions.joinToString(",") { decision ->
                                "${decision.ledgerAction.name}:${decision.event.amount}:${decision.event.merchant}"
                            }.tsvSafe(),
                            primaryEvent?.l1Category?.name.orEmpty(),
                            primaryEvent?.l2Category.orEmpty(),
                            primaryEvent?.eventType?.name.orEmpty(),
                            primaryEvent?.region?.name.orEmpty(),
                            issues
                        ).joinToString("\t")
                    )
            }
        }

        assertTrue(output.isFile)
        assertTrue(output.readLines().size > 1)
    }

    @Test
    fun persistedRealFailureCanReplayExactOcrTopologyUnderCurrentRules() {
        val path = System.getenv("NANFENGJI_SCREENSHOT_REPLAY_FILE") ?: return
        val expectedMerchant = checkNotNull(System.getenv("NANFENGJI_SCREENSHOT_REPLAY_EXPECTED_MERCHANT"))
        val expectedAmount = checkNotNull(System.getenv("NANFENGJI_SCREENSHOT_REPLAY_EXPECTED_AMOUNT")).toDouble()
        val stored = checkNotNull(ScreenshotAnalysisSummaryCodec.decode(File(path).readText()))

        val replay = ScreenshotAnalysisEngine.analyze(
            candidates = stored.ocrCandidates.map(ScreenshotOcrCandidateSummary::toOcrTextCandidate),
            capturedAt = stored.capturedAt
        )
        val merchant = replay.orderDecision.facts?.merchant ?: replay.orderDecision.reviewSuggestion?.draft?.merchant
        val amount = replay.orderDecision.facts?.settlementAmount ?: replay.orderDecision.reviewSuggestion?.draft?.amount

        assertEquals(expectedMerchant, merchant)
        assertEquals(expectedAmount, amount ?: 0.0, 0.001)
        assertTrue(replay.orderDecision.reviewSuggestion?.issues.orEmpty().none { it.code.name.endsWith("_CONFLICT") })
    }

    @Test
    fun `real Find N5 multi-name bill replays to one merchant instead of false conflict`() {
        val candidates = ScreenshotFindN5OrderFixtures.wechatBill159Candidates()
        val first = ScreenshotAnalysisEngine.analyze(candidates, capturedAt = 2_000L)
        val persisted = ScreenshotAnalysisSummaryCodec.encode(
            analysis = first,
            capturedAt = 2_000L,
            candidates = candidates
        )
        val replayCandidates = checkNotNull(ScreenshotAnalysisSummaryCodec.decode(persisted))
            .ocrCandidates
            .map { it.toOcrTextCandidate() }

        val replay = ScreenshotAnalysisEngine.analyze(replayCandidates, capturedAt = 2_000L)

        assertEquals(ScreenshotDecisionReason.READY, replay.orderDecision.reasonCode)
        assertEquals("古茗科技集团有限公司", replay.orderDecision.facts?.merchant)
        assertEquals(113.0, replay.orderDecision.facts?.settlementAmount ?: 0.0, 0.001)
        assertNull(replay.orderDecision.reviewSuggestion)
    }

    @Test
    fun `stored OCR candidates rebuild recognizer source and line topology for real replay`() {
        val original = OcrTextCandidate(
            text = "订单信息\n商品费用\n满佳喜超市(相城中心店)>\n实付款 ¥27.25",
            spatialText = "订单信息 | 商品费用 | 满佳喜超市(相城中心店)> | 实付款 ¥27.25",
            lines = listOf(
                OcrLineBox("商品费用", 40, 100, 180, 140),
                OcrLineBox("满佳喜超市(相城中心店)>", 40, 150, 420, 196)
            ),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.LONG_ORDER_HEADER,
                segmentIndex = 2,
                segmentCount = 4,
                segmentTop = 900,
                segmentBottom = 1500,
                sourceImageWidth = 1140,
                sourceImageHeight = 2616
            )
        )
        val analysis = ScreenshotAnalysisEngine.analyze(listOf(original), capturedAt = 2_000L)
        val summary = checkNotNull(
            ScreenshotAnalysisSummaryCodec.decode(
                ScreenshotAnalysisSummaryCodec.encode(analysis, capturedAt = 2_000L, candidates = listOf(original))
            )
        )

        val replay = summary.ocrCandidates.single().toOcrTextCandidate()

        assertEquals(original.text, replay.text)
        assertEquals(original.spatialText, replay.spatialText)
        assertEquals(original.lines, replay.lines)
        assertEquals(original.origin.recognizerKind, replay.origin.recognizerKind)
        assertEquals(original.origin.preprocessKind, replay.origin.preprocessKind)
        assertEquals(original.origin.segmentIndex, replay.origin.segmentIndex)
        assertEquals(original.origin.segmentCount, replay.origin.segmentCount)
        assertEquals(original.origin.segmentTop, replay.origin.segmentTop)
        assertEquals(original.origin.segmentBottom, replay.origin.segmentBottom)
        assertEquals(original.origin.sourceImageWidth, replay.origin.sourceImageWidth)
        assertEquals(original.origin.sourceImageHeight, replay.origin.sourceImageHeight)
    }

    @Test
    fun `summary persists only the unique core facts actions and trace`() {
        val candidates = ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates()
        val rawText = candidates.joinToString("\n") { it.text }
        val analysis = ScreenshotAnalysisEngine.analyze(
            candidates = candidates,
            capturedAt = 2_000L,
            historicalOrders = listOf(
                HistoricalOrderFacts(
                    evidenceId = 213L,
                    linkedExpenseId = 99L,
                    capturedAt = 1_000L,
                    rawText = rawText,
                    parsedAmount = 32.93,
                    parsedMerchant = "福来魏·凉皮大王肉夹馍(泰元商业街店)",
                    analysisSummary = ""
                )
            )
        )

        val summary = ScreenshotAnalysisSummaryCodec.decode(
            ScreenshotAnalysisSummaryCodec.encode(analysis, capturedAt = 2_000L)
        )

        assertEquals(ScreenshotDecisionReason.READY.name, summary?.reasonCode)
        assertEquals(listOf(213L), summary?.comparedEvidenceIds)
        assertEquals(
            listOf(ScreenshotLedgerAction.DUPLICATE_ORDER.name),
            summary?.eventDecisions?.map(ScreenshotEventDecisionSummary::action)
        )
        assertEquals(32.93, summary?.resolvedFacts?.settlementAmount ?: 0.0, 0.001)
        assertTrue(summary?.fieldTrace?.acceptedEvidence.orEmpty().isNotEmpty())
    }

    @Test
    fun `summary retains the exact events decided from Find N5 evidence 208`() {
        val analysis = ScreenshotAnalysisEngine.analyze(
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates(),
            capturedAt = 2_000L
        )

        val summary = ScreenshotAnalysisSummaryCodec.decode(
            ScreenshotAnalysisSummaryCodec.encode(analysis, capturedAt = 2_000L)
        )

        assertEquals(listOf(24.8, 12.0), summary?.events?.map(ScreenshotAnalysisEventSummary::amount))
        assertEquals(
            listOf("福来魏·凉皮大王肉夹馍(泰元商业街衔店)", "神券包"),
            summary?.events?.map(ScreenshotAnalysisEventSummary::merchant)
        )
        assertTrue(summary?.events.orEmpty().all { it.timestamp != null })
        assertEquals(analysis.orderDecision.userFacingReason(), analysis.reason)
        assertEquals(analysis.reason, summary?.reason)
    }

    @Test
    fun storesAndReadsTheFieldEvidenceForAReviewableScreenshot() {
        val analysis = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                OcrTextCandidate(
                    text = "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n实付款\n¥27.65\n安心闪购",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                        OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                        OcrLineBox("实付款", 83, 941, 266, 1003),
                        OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                        OcrLineBox("安心闪购", 70, 1100, 280, 1150)
                    )
                )
            ),
            capturedAt = 2_000L
        )

        val stored = ScreenshotAnalysisSummaryCodec.encode(analysis, capturedAt = 2_000L)
        val summary = ScreenshotAnalysisSummaryCodec.decode(stored)

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE.name, summary?.decision)
        assertEquals("满佳喜超市(相城中心店)", summary?.merchant)
        assertEquals(27.65, summary?.settlementAmount ?: 0.0, 0.001)
        assertTrue(summary?.toDisplayText().orEmpty().contains("实付款"))
    }

    @Test
    fun paymentDetailSummaryFallsBackToTheSharedEventFields() {
        val analysis = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                OcrTextCandidate(
                    text = "付款完成\n收款方：苏州供电公司\n支付金额 10.00",
                    spatialText = "付款完成\n收款方：苏州供电公司\n支付金额 10.00",
                    lines = emptyList()
                )
            ),
            capturedAt = 2_000L
        )

        val summary = ScreenshotAnalysisSummaryCodec.decode(
            ScreenshotAnalysisSummaryCodec.encode(analysis, capturedAt = 2_000L)
        )

        assertEquals("苏州供电公司", summary?.merchant)
        assertEquals(10.0, summary?.settlementAmount ?: 0.0, 0.001)
        assertTrue(summary?.toDisplayText().orEmpty().contains("商户：苏州供电公司"))
        assertFalse(summary?.toDisplayText().orEmpty().contains(ScreenshotAnalysisDecision.READY_TO_WRITE.name))
    }
}

private fun String?.tsvSafe(): String = this.orEmpty()
    .replace('\t', ' ')
    .replace('\r', ' ')
    .replace('\n', ' ')
