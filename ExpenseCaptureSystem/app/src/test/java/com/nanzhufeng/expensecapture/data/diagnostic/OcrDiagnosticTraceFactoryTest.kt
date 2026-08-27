package com.nanzhufeng.expensecapture.data.diagnostic

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.ImageImportDayReconciliation
import com.nanzhufeng.expensecapture.data.parser.ImageCandidateDecision
import com.nanzhufeng.expensecapture.data.parser.ImageCandidateDecisionStatus
import com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

class OcrDiagnosticTraceFactoryTest {
    @Test
    fun `completed maps OCR candidates parsed events and arbitration decisions`() {
        val candidate = OcrTextCandidate(
            text = "商户：测试商店",
            spatialText = "商户：测试商店",
            lines = listOf(OcrLineBox("商户：测试商店", 10, 120, 180, 150)),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.DARK_LEDGER_CROP,
                segmentIndex = 2,
                segmentCount = 3,
                segmentTop = 120,
                segmentBottom = 420,
                sourceImageWidth = 1080,
                sourceImageHeight = 2400,
                sourceCropLeft = 86,
                sourceCropTop = 120,
                sourceCropRight = 994,
                sourceCropBottom = 420,
                inputImageWidth = 1816,
                inputImageHeight = 600
            )
        )
        val event = ParsedExpenseEvent(
            amount = 17.50,
            merchant = "测试商店",
            normalizedMerchant = "测试商店",
            rawText = "商户：测试商店\n金额：17.50",
            l1Category = L1Category.FOOD,
            l2Category = "早餐",
            region = Region.CN,
            timestamp = 1_720_000_000_000,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.93
        )
        val decision = ImageCandidateDecision(
            groupId = "group-1",
            status = ImageCandidateDecisionStatus.RESOLVED,
            candidates = emptyList(),
            selectedEvent = event,
            selectedSource = "CHINESE/DARK_LEDGER_CROP",
            selectedPosition = "行 3",
            reason = "空间行证据完整"
        )
        val parseResult = ImageTextParseResult(
            event = event,
            message = "识别完成",
            recognizedTextPreview = "测试商店 17.50",
            events = listOf(event),
            candidateDecisions = listOf(decision)
        )

        val trace = OcrDiagnosticTraceFactory.completed(
            runId = "run-1",
            sourceName = "sample.jpg",
            sourceSha256 = "abc123",
            sourceImageWidth = 1080,
            sourceImageHeight = 2400,
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 1_720_000_000_000,
            completedAtMillis = 1_720_000_000_100,
            candidates = listOf(candidate),
            parseResult = parseResult
        )

        assertEquals("sample.jpg", trace.sourceName)
        assertEquals("abc123", trace.sourceSha256)
        assertEquals(OcrDiagnosticMode.IMAGE_IMPORT, trace.mode)
        assertEquals("CHINESE", trace.candidates.single().recognizer)
        assertEquals("DARK_LEDGER_CROP", trace.candidates.single().preprocess)
        assertEquals(120, trace.candidates.single().segmentTop)
        assertEquals(86, trace.candidates.single().sourceCropLeft)
        assertEquals(120, trace.candidates.single().sourceCropTop)
        assertEquals(1816, trace.candidates.single().inputImageWidth)
        assertEquals("商户：测试商店", trace.candidates.single().lines.single().text)
        assertEquals(17.50, trace.parse.events.single().amount, 0.001)
        assertEquals("EXPENSE", trace.parse.events.single().eventType)
        assertTrue(trace.parse.events.single().includedInSpending)
        assertEquals("RESOLVED", trace.parse.decisions.single().status)
        assertNull(trace.failure)
    }

    @Test
    fun `failed stores safe failure details without exception stack`() {
        val trace = OcrDiagnosticTraceFactory.failed(
            runId = "run-2",
            sourceName = "sample.jpg",
            sourceSha256 = "abc123",
            sourceImageWidth = 1080,
            sourceImageHeight = 2400,
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 1_720_000_000_000,
            completedAtMillis = 1_720_000_000_100,
            stage = "OCR",
            reason = "模型处理失败"
        )

        assertEquals(OcrDiagnosticFailure("OCR", "模型处理失败"), trace.failure)
    }

    @Test
    fun `completed maps screenshot decision and evidence reason`() {
        val trace = OcrDiagnosticTraceFactory.completed(
            runId = "run-screenshot",
            sourceName = "payment.png",
            sourceSha256 = "screenshot-sha",
            sourceImageWidth = 1080,
            sourceImageHeight = 1920,
            mode = OcrDiagnosticMode.TRANSACTION_SCREENSHOT,
            startedAtMillis = 1_720_000_000_000,
            completedAtMillis = 1_720_000_000_100,
            candidates = emptyList(),
            parseResult = ImageTextParseResult(null, "待核对", "支付成功"),
            screenshotDecision = ScreenshotCaptureDecision.IMPORTED,
            screenshotEvidence = ScreenshotEvidenceEntity(
                mediaStoreId = 42L,
                contentUri = "content://media/external/images/media/42",
                capturedAt = 1_720_000_000_000,
                observedAt = 1_720_000_000_100,
                rawText = "支付成功",
                parsedAmount = 12.34,
                parsedMerchant = "测试商店",
                decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                decisionReason = "订单证据已保存，等待确认"
            )
        )

        assertEquals("IMPORTED", trace.parse.screenshotDecision)
        assertEquals("订单证据已保存，等待确认", trace.parse.screenshotReason)
        assertEquals("测试商店", trace.parse.screenshotMerchant)
        assertEquals(12.34, trace.parse.screenshotAmount ?: 0.0, 0.001)
        assertNull(trace.imageImportSummary)
    }

    @Test
    fun `completed exposes image import report summary`() {
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 3,
            failedCount = 1,
            pendingImageEvents = emptyList(),
            imageReconciliationSummary = "7月对账通过",
            imageReconciliationBlockingReason = "候选证据不足"
        )

        val trace = OcrDiagnosticTraceFactory.completed(
            runId = "run-import-report",
            sourceName = "ledger.jpg",
            sourceSha256 = "report-sha",
            sourceImageWidth = 1080,
            sourceImageHeight = 2400,
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 1,
            completedAtMillis = 2,
            candidates = emptyList(),
            parseResult = ImageTextParseResult(null, "", ""),
            imageImportReport = report
        )

        assertEquals(3, trace.imageImportSummary?.parsedCount)
        assertEquals(1, trace.imageImportSummary?.failedCount)
        assertEquals("候选证据不足", trace.imageImportSummary?.blockingReason)
        assertSame(report, trace.imageImportReport)
    }

    @Test
    fun `completed writes daily reconciliation evidence into the serializable trace`() {
        val trace = OcrDiagnosticTraceFactory.completed(
            runId = "run-day-reconciliation",
            sourceName = "ledger.jpg",
            sourceSha256 = "day-sha",
            sourceImageWidth = 1080,
            sourceImageHeight = 2400,
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 1,
            completedAtMillis = 2,
            candidates = emptyList(),
            parseResult = ImageTextParseResult(null, "", ""),
            imageImportDayReconciliations = listOf(
                ImageImportDayReconciliation(
                    date = LocalDate.of(2026, 11, 12),
                    expectedCents = 6_815L,
                    parsedCents = 6_815L,
                    parsedCount = 3
                )
            )
        )

        assertEquals("2026-11-12", trace.imageImportDayReconciliations.single().date)
        assertEquals(0L, trace.imageImportDayReconciliations.single().differenceCents)
        assertEquals(3, trace.imageImportDayReconciliations.single().parsedCount)
    }

    @Test
    fun `trace survives Json round trip with Chinese raw OCR`() {
        val trace = OcrDiagnosticTrace(
            runId = "run-json",
            sourceName = "收据.png",
            sourceSha256 = "json-sha",
            sourceImageWidth = 800,
            sourceImageHeight = 1200,
            mode = OcrDiagnosticMode.IMAGE_IMPORT,
            startedAtMillis = 1_720_000_000_000,
            completedAtMillis = 1_720_000_000_100,
            candidates = listOf(
                OcrDiagnosticCandidateTrace(
                    recognizer = "CHINESE",
                    preprocess = "SOURCE",
                    segmentIndex = 1,
                    segmentCount = 1,
                    segmentTop = 0,
                    segmentBottom = 1200,
                    sourceImageWidth = 800,
                    sourceImageHeight = 1200,
                    text = "商户：测试商店",
                    spatialText = "商户：测试商店",
                    lines = listOf(OcrDiagnosticLineTrace("商户：测试商店", 10, 20, 300, 60))
                )
            ),
            parse = OcrDiagnosticParseTrace(
                message = "识别完成",
                recognizedTextPreview = "测试商店 17.50",
                events = listOf(
                    OcrDiagnosticEventTrace(
                        amount = 17.50,
                        merchant = "测试商店",
                        normalizedMerchant = "测试商店",
                        timestamp = 1_720_000_000_000,
                        l1Category = "FOOD",
                        l2Category = "早餐",
                        region = "CN",
                        sourceType = "IMAGE",
                        eventType = "EXPENSE",
                        includedInSpending = true,
                        confidence = 0.93,
                        rawText = "原始 OCR：商户：测试商店\\n金额：17.50"
                    )
                ),
                decisions = emptyList()
            )
        )
        val json = Json { encodeDefaults = true }
        val serialized = json.encodeToString(trace)

        assertTrue(serialized.contains("原始 OCR：商户：测试商店"))
        assertEquals(trace, json.decodeFromString<OcrDiagnosticTrace>(serialized))
    }
}
