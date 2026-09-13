package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFindN5OrderFixtures
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageImportAnalyzerTest {
    @org.junit.Test
    fun modelFailureDoesNotExposeLocalCandidatesForImport() {
        val raw = "订单信息\n湘当有饭>\n实付 ¥35.60\n下单时间 2026-09-12 12:19:40"
        val result = ImageImportAnalyzer().analyzeCandidates(1,
            listOf(OcrTextCandidate(raw, raw, emptyList())), modelRequired = true)
        org.junit.Assert.assertTrue(result.report.pendingImageEvents.isEmpty())
        org.junit.Assert.assertTrue(result.report.imageReviewEntries.isEmpty())
        org.junit.Assert.assertTrue(result.report.imageDiagnostics.single().candidateDecisions.isEmpty())
        org.junit.Assert.assertTrue(result.report.message.contains("模型"))
    }

    @org.junit.Test
    fun modelControlsManualImagePreview() {
        val raw = "订单信息 客服 商品早餐 实付35.6 去申请"
        val result = ImageImportAnalyzer().analyzeCandidates(1,
            listOf(OcrTextCandidate(raw, raw, emptyList())), modelRequired = true,
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "湘当有饭", amount = 35.6, categoryHint = "饮食消费/外卖聚餐", eventType = "EXPENSE"))
        val event = result.report.pendingImageEvents.single()
        org.junit.Assert.assertEquals("外卖聚餐", event.l2Category)
        org.junit.Assert.assertEquals("", event.ledgerNote)
        org.junit.Assert.assertTrue(event.modelAuthoritative)
    }

    @Test
    fun `manual coupon order keeps every event decided by the shared core`() {
        val analyzer = ImageImportAnalyzer(importedAt = { 1_784_001_338_397L })

        val trace = analyzer.analyzeCandidates(
            index = 1,
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates()
        )

        assertEquals(listOf(24.8, 12.0), trace.report.pendingImageEvents.map { it.amount })
    }

    @Test
    fun manualSingleOrderPreviewUsesTheSameCoordinateAwareScreenshotAnalysis() {
        val analyzer = ImageImportAnalyzer(importedAt = { 2_000L })

        val trace = analyzer.analyzeCandidates(
            index = 1,
            candidates = listOf(
                OcrTextCandidate(
                    text = "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n实付款\n¥27.65\n安心闪购\n订单信息\n期望时间 7月12日19:56-20:11",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                        OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                        OcrLineBox("实付款", 83, 941, 266, 1003),
                        OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                        OcrLineBox("安心闪购", 70, 1100, 280, 1150),
                        OcrLineBox("订单信息", 70, 1200, 280, 1250),
                        OcrLineBox("期望时间 7月12日19:56-20:11", 70, 1300, 900, 1350)
                    )
                )
            )
        )

        assertEquals(1, trace.report.pendingImageEvents.size)
        assertEquals(27.65, trace.report.pendingImageEvents.single().amount, 0.001)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, trace.report.pendingImageEvents.single().sourceType)
        assertEquals(ImageImportDecisionRoute.SINGLE_TRANSACTION, trace.decisionRoute)
    }

    @Test
    fun `monthly ledger rows use batch route even when single transaction rules are inapplicable`() {
        val analyzer = ImageImportAnalyzer(importedAt = { 1_752_748_800_000L })
        val ledgerText = """
            7月12日 支出: ¥47.60
            07/12 20:27 | 测试餐厅 | - 30.10
            07/12 00:27 | 测试商店 | - 17.50
        """.trimIndent()

        val trace = analyzer.analyzeCandidates(
            index = 1,
            candidates = listOf(OcrTextCandidate(ledgerText, ledgerText, emptyList()))
        )

        assertEquals(ImageImportDecisionRoute.LEDGER_BATCH, trace.decisionRoute)
        assertEquals(ImageImportDisposition.READY_TO_IMPORT, trace.disposition)
        assertEquals(listOf(30.10, 17.50), trace.readyEvents.map { it.amount })
        assertEquals(trace.readyEvents, trace.report.pendingImageEvents)
    }

    @Test
    fun blankOcr_batchReportIsExactlyTheCombinationOfItsImageReports() {
        val analyzer = ImageImportAnalyzer()

        val result = analyzer.combine(
            listOf(
                analyzer.analyzeCandidates(index = 1, candidates = emptyList()),
                analyzer.analyzeCandidates(index = 2, candidates = emptyList())
            )
        )

        assertEquals(2, result.traces.size)
        assertEquals(
            ImportReport.combineImageReports(result.traces.map { it.report }),
            result.report
        )
        assertFalse(result.report.canConfirmImageImport)
        assertEquals(2, result.report.imageIgnoredCount)
    }

    @Test
    fun `shared screenshot decision exposes ready rows separately from review evidence`() {
        val analyzer = ImageImportAnalyzer(importedAt = { 1_784_001_338_397L })

        val trace = analyzer.analyzeCandidates(
            index = 3,
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates()
        )

        assertTrue(trace.readyEvents.isNotEmpty())
        assertEquals(ImageImportDisposition.READY_TO_IMPORT, trace.disposition)
        assertEquals(trace.readyEvents, trace.report.pendingImageEvents)
    }

    @Test
    fun analyzedImageReportCarriesItsOwnDailyEvidence() {
        val zone = ZoneId.systemDefault()
        val analyzer = ImageImportAnalyzer(
            importedAt = {
                LocalDate.of(2025, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            }
        )

        val trace = analyzer.analyzeCandidates(
            index = 5,
            candidates = listOf(
                OcrTextCandidate(
                    text = "11月30日 支出: ¥23.00",
                    spatialText = "",
                    lines = emptyList()
                )
            )
        )

        assertEquals(
            listOf(
                ImageImportDayEvidence(
                    imageIndex = 5,
                    date = LocalDate.of(2025, 11, 30),
                    expectedCents = 2_300L,
                    parsedCents = 0L,
                    parsedCount = 0
                )
            ),
            trace.report.imageDayEvidence
        )
    }
}
