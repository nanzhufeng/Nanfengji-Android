package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportReportTest {
    @Test
    fun finalizedReviewDoesNotResurfaceHistoricalUnresolvedDiagnostics() {
        val report = ImportReport(
            changedCount = 10,
            parsedCount = 10,
            message = "图片对账修复完成：写入 10 条，待复核 0 项，识别失败 0 张，已忽略 0 张",
            imageOutcomes = listOf(ImageImportOutcome(1, ImageImportOutcomeKind.IMPORTED, 10)),
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 10,
                    parsedCount = 10,
                    message = "",
                    recognizedTextPreview = "",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "image:1:historical",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "旧版遗留诊断"
                        )
                    )
                )
            )
        )

        assertEquals(0, report.imageReviewCount)
        assertFalse(report.hasImageReviewWork)
        assertTrue(ImageImportReviewSourceFactory.fromReport(report).unresolvedGroups.isEmpty())
        val restored = ImageImportReviewEngine.reconcile(
            ImageImportReviewSourceFactory.fromReport(report),
            ImageImportReviewDraft()
        )
        assertEquals(report.message, restored.report.message)
        assertEquals(0, restored.report.imageReviewCount)
        assertTrue(restored.remainingBlockers.isEmpty())
    }

    @Test
    fun mergeImageImportResultsKeepsOlderReviewWorkWhileAddingNewSuccesses() {
        val old = ImportReport(
            changedCount = 2,
            parsedCount = 2,
            imageOutcomes = listOf(
                ImageImportOutcome(1, ImageImportOutcomeKind.IMPORTED, 2, evidenceId = 11L),
                ImageImportOutcome(2, ImageImportOutcomeKind.REQUIRES_REVIEW, reason = "候选冲突", evidenceId = 12L)
            )
        )
        val newer = ImportReport(
            changedCount = 1,
            parsedCount = 1,
            imageOutcomes = listOf(
                ImageImportOutcome(3, ImageImportOutcomeKind.IMPORTED, evidenceId = 13L)
            )
        )

        val merged = ImportReport.mergeImageImportResults(listOf(old, newer))

        assertEquals(3, merged.imageImportedCount)
        assertEquals(1, merged.imageReviewCount)
        assertEquals(setOf(11L, 12L, 13L), merged.imageOutcomes.mapNotNull { it.evidenceId }.toSet())
        assertTrue(merged.hasImageReviewWork)
    }

    @Test
    fun combineImageReportsPreservesDayEvidencePerSourceImage() {
        val first = ImageImportDayEvidence(
            imageIndex = 1,
            date = LocalDate.of(2026, 5, 20),
            expectedCents = 28_027L,
            parsedCents = 28_027L,
            parsedCount = 4
        )
        val second = first.copy(imageIndex = 2, expectedCents = 17_165_48L)

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(changedCount = 0, parsedCount = 0, imageDayEvidence = listOf(first)),
                ImportReport(changedCount = 0, parsedCount = 0, imageDayEvidence = listOf(second))
            )
        )

        assertEquals(listOf(first, second), report.imageDayEvidence)
    }

    @Test
    fun summaryMarksUnmatchedRefunds() {
        val report = ImportReport(
            changedCount = 8,
            parsedCount = 10,
            unmatchedRefunds = listOf(
                UnmatchedRefundReportItem(
                    timestamp = 1_788_332_400_000,
                    merchant = "Apple",
                    amount = 40.0,
                    category = "通信网络",
                    note = "#退款#"
                )
            )
        )

        assertEquals(1, report.unmatchedRefundCount)
        assertTrue(report.toastMessage().contains("未匹配退款 1 条"))
    }

    @Test
    fun summaryKeepsTableRejectedRows() {
        val report = ImportReport(
            changedCount = 1,
            parsedCount = 2,
            tableRejectedRows = listOf(
                TableImportRowDiagnostic(
                    fileType = "XLSX",
                    sheetName = "支出",
                    rowNumber = 7,
                    reason = "金额无效"
                )
            )
        )

        assertEquals(1, report.tableRejectedCount)
        assertEquals("XLSX", report.tableRejectedRows.single().fileType)
        assertEquals("支出", report.tableRejectedRows.single().sheetName)
        assertEquals(7, report.tableRejectedRows.single().rowNumber)
        assertEquals("金额无效", report.tableRejectedRows.single().reason)
    }

    @Test
    fun combineImageReportsDedupesOverlappingImageRows() {
        val timestamp = 1_767_152_340_000L
        val weakEvent = parsedEvent(
            timestamp = timestamp,
            amount = 35.77,
            merchant = "1 双枪碳化抑菌筷",
            confidence = 0.70
        )
        val cleanEvent = parsedEvent(
            timestamp = timestamp,
            amount = 35.77,
            merchant = "双枪碳化抑菌筷",
            confidence = 0.90
        )

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(changedCount = 0, parsedCount = 1, pendingImageEvents = listOf(weakEvent)),
                ImportReport(changedCount = 0, parsedCount = 1, pendingImageEvents = listOf(cleanEvent))
            )
        )

        assertEquals(1, report.parsedCount)
        assertEquals(listOf(cleanEvent), report.pendingImageEvents)
        assertTrue(report.toastMessage().contains("可直接处理 1 条"))
    }

    @Test
    fun combineImageReportsUsesTrustedDayTotalToDropOnlyTheLowerQualityExtraRow() {
        val zone = ZoneId.systemDefault()
        val date = LocalDate.of(2026, 3, 18)
        val timestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val correct = parsedEvent(timestamp, 20.0, "老乡鸡", 0.90)
        val second = parsedEvent(timestamp + 60_000L, 30.0, "网约车服务", 0.90)
        val noisyExtra = parsedEvent(timestamp, 20.0, "自动记账|识别残片", 0.35)

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 3,
                    pendingImageEvents = listOf(correct, second, noisyExtra),
                    imageDayEvidence = listOf(
                        ImageImportDayEvidence(
                            imageIndex = 1,
                            date = date,
                            expectedCents = 5_000L,
                            parsedCents = 7_000L,
                            parsedCount = 3
                        )
                    )
                )
            )
        )

        assertEquals(setOf(correct, second), report.pendingImageEvents.toSet())
    }

    @Test
    fun canonicalizationKeepsSameMerchantSameMinuteDistinctAmounts() {
        val timestamp = 1_763_284_620_000L
        val events = listOf(
            parsedEvent(timestamp, 0.3, "老醋三样、炭烤鸡皮、尖椒包香肠", 0.90),
            parsedEvent(timestamp, 6.0, "老醋三样、炭烤鸡皮、尖椒包香肠", 0.90),
            parsedEvent(timestamp, 2.3, "老醋三样、炭烤鸡皮、尖椒包香肠", 0.90)
        )

        val canonical = ImportReport.canonicalizeReviewedImageEvents(events)

        assertEquals(listOf(0.3, 2.3, 6.0), canonical.map { it.amount }.sorted())
    }

    @Test
    fun combineOverlappingImagesKeepsMaximumSameAmountMultiplicity() {
        val timestamp = 1_778_391_220_000L
        val firstImageEvents = listOf(
            parsedEvent(timestamp, 1.88, "烤肠", 0.90),
            parsedEvent(timestamp, 1.88, "卤蛋", 0.90)
        )
        val secondImageEvents = listOf(
            parsedEvent(timestamp, 1.88, "烤腸", 0.80),
            parsedEvent(timestamp, 1.88, "滷蛋", 0.80)
        )
        fun report(index: Int, events: List<ParsedExpenseEvent>) = ImportReport(
            changedCount = 0,
            parsedCount = events.size,
            pendingImageEvents = events,
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = index,
                    candidateCount = 1,
                    recognizedLineCount = 20,
                    parsedCount = events.size,
                    message = "",
                    recognizedTextPreview = "",
                    parsedPreview = "",
                    recognizedLedgerMonth = 5,
                    recognizedLedgerTotal = 3.76,
                    recognizedLedgerCount = 2
                )
            )
        )

        val combined = ImportReport.combineImageReports(
            listOf(report(1, firstImageEvents), report(2, secondImageEvents))
        )

        assertEquals(2, combined.pendingImageEvents.size)
        assertEquals(3.76, combined.pendingImageEvents.sumOf { it.amount }, 0.001)
    }

    @Test
    fun combineImageReportsDropsSameMinutePrefixedAmountVariant() {
        val timestamp = 1_771_839_600_000L
        val correct = parsedEvent(timestamp, 3121.00, "房租", 0.90)
        val prefixed = parsedEvent(timestamp, 43121.00, "房租", 0.70)

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 1,
                    pendingImageEvents = listOf(correct),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 2,
                            recognizedLineCount = 100,
                            parsedCount = 1,
                            message = "",
                            recognizedTextPreview = "",
                            parsedPreview = "",
                            recognizedLedgerMonth = 2,
                            recognizedLedgerTotal = 3121.00,
                            recognizedLedgerCount = 1
                        )
                    )
                ),
                ImportReport(changedCount = 0, parsedCount = 1, pendingImageEvents = listOf(prefixed))
            )
        )

        assertEquals(listOf(correct), report.pendingImageEvents)
        assertEquals(1, report.parsedCount)
        assertTrue(report.canConfirmImageImport)
        assertTrue(report.imageReconciliationBlockingReason.isBlank())
        assertTrue(report.validatedImageMonthKeys.isEmpty())
        assertFalse(report.canReplaceExistingImageMonths)
    }

    @Test
    fun monthTotalAndCountMismatchBecomesAdvisoryWithoutBlockingReadyRows() {
        val event = parsedEvent(1_771_839_600_000L, 3121.00, "房租", 0.90)
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 1,
                    pendingImageEvents = listOf(event),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 2,
                            recognizedLineCount = 100,
                            parsedCount = 1,
                            message = "",
                            recognizedTextPreview = "",
                            parsedPreview = "",
                            recognizedLedgerMonth = 2,
                            recognizedLedgerTotal = 9587.08,
                            recognizedLedgerCount = 72
                        )
                    )
                )
            )
        )

        assertTrue(report.canConfirmImageImport)
        assertTrue(report.imageReconciliationSummary.contains("2月对账未通过"))
        assertTrue(report.imageReconciliationBlockingReason.isBlank())
        assertFalse(report.message.contains("阻止"))
        assertEquals(1, report.imageReviewCount)
        assertTrue(report.hasImageReviewWork)
    }

    @Test
    fun monthlyMismatchKeepsEveryReadyCandidateWithoutEnablingMonthReplacement() {
        val zone = ZoneId.systemDefault()
        fun march(day: Int): Long = LocalDateTime.of(2026, 3, day, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val generic = parsedEvent(march(15), 20.00, "缴费机构", 0.50)
        val tea = parsedEvent(march(5), 20.00, "苏州相城美好荟百分茶", 0.90)
        val ride = parsedEvent(march(4), 10.00, "滴滴快车服务", 0.90)
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 3,
                    pendingImageEvents = listOf(generic, tea, ride),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 3,
                            recognizedLineCount = 80,
                            parsedCount = 3,
                            message = "",
                            recognizedTextPreview = "",
                            parsedPreview = "",
                            recognizedLedgerMonth = 3,
                            recognizedLedgerTotal = 30.00,
                            recognizedLedgerCount = 2
                        )
                    )
                )
            )
        )

        assertEquals(setOf(generic, tea, ride), report.pendingImageEvents.toSet())
        assertEquals(50.00, report.pendingImageEvents.sumOf { it.amount }, 0.001)
        assertTrue(report.canConfirmImageImport)
        assertTrue(report.imageReconciliationSummary.contains("3月对账未通过"))
        assertTrue(report.imageReconciliationBlockingReason.isBlank())
        assertFalse(report.canReplaceExistingImageMonths)
        assertEquals(1, report.imageReviewCount)
    }

    @Test
    fun unresolvedCandidateDecisionCreatesReviewWorkWithoutRejectingTheBatch() {
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 0,
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 2,
                            recognizedLineCount = 4,
                            parsedCount = 0,
                            message = "",
                            recognizedTextPreview = "",
                            parsedPreview = "",
                            candidateDecisions = listOf(
                                ImageCandidateDecisionDiagnostic(
                                    groupId = "group-1",
                                    status = "UNRESOLVED",
                                    candidateCount = 2,
                                    reason = "候选证据不足或冲突未决"
                                )
                            )
                        )
                    )
                )
            )
        )

        assertFalse(report.canConfirmImageImport)
        assertEquals(1, report.unresolvedImageCandidateCount)
        assertTrue(report.hasImageReviewWork)
        assertEquals(1, report.imageReviewCount)
        assertTrue(report.imageReconciliationBlockingReason.isBlank())
        assertFalse(report.message.contains("阻止"))
    }

    private fun parsedEvent(
        timestamp: Long,
        amount: Double,
        merchant: String,
        confidence: Double
    ): ParsedExpenseEvent =
        ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = merchant,
            l1Category = L1Category.SHOPPING,
            l2Category = "日用百货",
            region = Region.CN,
            timestamp = timestamp,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = confidence
        )
}
