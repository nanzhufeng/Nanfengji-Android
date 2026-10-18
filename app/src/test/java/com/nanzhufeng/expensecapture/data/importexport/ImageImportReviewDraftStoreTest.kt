package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageImportReviewDraftStoreTest {
    private val day = LocalDate.of(2025, 11, 12)

    @Test
    fun codecRestoresSourceEvidenceAndReviewDraftWithoutCreatingLedgerRows() {
        val parsed = event(amount = 19.95, merchant = "滴滴出租车服务", hour = 19, minute = 49)
            .copy(ledgerNote = "出租车行程", modelAuthoritative = true)
        val manual = event(amount = 22.0, merchant = "滴滴出租车服务", hour = 10, minute = 34)
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 1,
            message = "待复核",
            pendingImageEvents = listOf(parsed),
            imageReviewEntries = listOf(ImageImportReviewEntry("parsed-1", parsed, imageIndex = 1)),
            imageDayEvidence = listOf(ImageImportDayEvidence(1, day, 6_815L, 1_995L, 1)),
            imageOutcomes = listOf(
                ImageImportOutcome(
                    imageIndex = 1,
                    kind = ImageImportOutcomeKind.REQUIRES_REVIEW,
                    reason = "需要原图复核",
                    evidenceId = 77L
                )
            ),
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 3,
                    parsedCount = 1,
                    message = "候选未决",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "candidate-1",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "需要原图复核",
                            candidates = listOf(
                                ImageImportReviewCandidate("candidate-1-0", manual, "OCR 行 7", 1)
                            )
                        )
                    )
                )
            )
        )
        val draft = ImageImportReviewDraft(
            groupResolutions = mapOf("candidate-1" to ImageImportReviewResolution.Reject(true, "")),
            manualAdditions = listOf(
                ImageImportReviewManualAddition(
                    id = "manual-1",
                    imageIndex = 1,
                    event = manual,
                    reviewedAgainstSource = true,
                    reviewNote = ""
                )
            )
        )
        val session = ImageImportReviewDraftSession(report, draft, day)

        val restored = ImageImportReviewDraftCodec.decode(ImageImportReviewDraftCodec.encode(session))

        assertEquals(session, restored)
        assertEquals(0, restored!!.sourceReport.changedCount)
        assertEquals(77L, restored.sourceReport.imageOutcomes.single().evidenceId)
        assertEquals("滴滴出租车服务", restored.draft.manualAdditions.single().event.merchant)
    }

    @Test
    fun largeDraftRetainsAllEvidenceAndMeasuresCodecWork() {
        val rows = (0 until 14_000).map { event(19.95 + it, "fixture-$it", 19, 49) }
        val session = ImageImportReviewDraftSession(
            ImportReport(changedCount = 0, parsedCount = rows.size, pendingImageEvents = rows),
            ImageImportReviewDraft(), day)
        val start = System.nanoTime()
        val payload = ImageImportReviewDraftCodec.encode(session)
        val encoded = System.nanoTime()
        val restored = ImageImportReviewDraftCodec.decode(payload)
        val decoded = System.nanoTime()
        assertEquals(session, restored)
        assertEquals(14_000, restored!!.sourceReport.pendingImageEvents.size)
        println("DRAFT_SCALE bytes=${payload.length} encodeMs=${(encoded-start)/1_000_000} decodeMs=${(decoded-encoded)/1_000_000}")
    }

    private fun event(amount: Double, merchant: String, hour: Int, minute: Int) = ParsedExpenseEvent(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "原图订单行",
        l1Category = L1Category.OTHER_ABNORMAL,
        region = Region.CN,
        timestamp = day.atTime(hour, minute).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(),
        sourceType = SourceType.IMAGE,
        eventType = EventType.EXPENSE,
        confidence = 1.0
    )
}
