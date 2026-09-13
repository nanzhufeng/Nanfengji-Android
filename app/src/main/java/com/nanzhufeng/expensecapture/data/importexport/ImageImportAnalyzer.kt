package com.nanzhufeng.expensecapture.data.importexport

import android.net.Uri
import com.nanzhufeng.expensecapture.data.parser.ImageCandidateParsePath
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisEngine
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.time.ZoneId

data class ImageImportTrace(
    val index: Int,
    val report: ImportReport,
    val candidates: List<OcrTextCandidate>,
    val parseResult: ImageTextParseResult,
    val dayReconciliations: List<ImageImportDayReconciliation> = emptyList(),
    val failureStage: ImageImportFailureStage? = null,
    val decisionRoute: ImageImportDecisionRoute,
    val disposition: ImageImportDisposition,
    val readyEvents: List<ParsedExpenseEvent> = emptyList()
)

enum class ImageImportFailureStage {
    OCR
}

data class ImageImportAnalysisResult(
    val report: ImportReport,
    val traces: List<ImageImportTrace>
)

/**
 * Shared, write-free part of manual image import. Both preview and diagnostic callers must
 * consume this result before any user-confirmed persistence is attempted.
 */
class ImageImportAnalyzer(
    private val recognize: (suspend (Uri) -> List<OcrTextCandidate>)? = null,
    private val importedAt: () -> Long = System::currentTimeMillis
) {
    suspend fun analyze(uris: List<Uri>): ImageImportAnalysisResult {
        val recognizer = requireNotNull(recognize) { "URI analysis requires an OCR recognizer" }
        val traces = uris.mapIndexed { index, uri ->
            runCatching { analyzeCandidates(index + 1, recognizer(uri)) }
                .getOrElse { error -> failedTrace(index + 1, "图片识别失败：${error.message.orEmpty()}") }
        }
        return combine(traces)
    }

    fun combine(traces: List<ImageImportTrace>): ImageImportAnalysisResult =
        ImageImportAnalysisResult(
            report = ImportReport.combineImageReports(traces.map(ImageImportTrace::report)),
            traces = traces
        )

    fun analyzeCandidates(
        index: Int, candidates: List<OcrTextCandidate>,
        aiCandidate: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate? = null,
        modelRequired: Boolean = false,
        modelFailureReason: String? = null,
        categoryCatalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog =
            com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.defaults()
    ): ImageImportTrace {
        val recognizedTexts = candidates.flatMap { it.textVariants() }
        val importedAtMillis = importedAt()
        val zoneId = ZoneId.systemDefault()
        val parseResult = if (modelRequired) ImageTextParseResult(null, "", recognizedTexts.joinToString("\n").take(2000))
        else ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = candidates,
            importedAt = importedAtMillis,
            zoneId = zoneId
        )
        val expectedDayTotals = if (modelRequired) emptyMap() else ImageTextExpenseParser.recognizedLedgerDayTotalsForDiagnostics(
            candidates = candidates,
            importedAt = importedAtMillis,
            zoneId = zoneId
        )
        val recognizedLedgerSummary = if (modelRequired) null else ImportReport.extractRecognizedLedgerSummary(recognizedTexts)
        // 月账单列表与单笔交易截图分别裁决；列表一旦已有逐条证据，不再受单笔页面门槛否定。
        val decision = if (modelRequired) ImageImportDecisionCore.decideSingleTransaction(
            ScreenshotAnalysisEngine.analyze(candidates, importedAtMillis, aiCandidate = aiCandidate,
                modelRequired = true, categoryCatalog = categoryCatalog, modelFailureReason = modelFailureReason)
        ) else ImageImportDecisionCore.decideLedgerBatch(
            parseResult = parseResult,
            hasRecognizedDayTotals = expectedDayTotals.isNotEmpty(),
            hasRecognizedLedgerSummary = recognizedLedgerSummary != null
        ) ?: ImageImportDecisionCore.decideSingleTransaction(
            ScreenshotAnalysisEngine.analyze(
                candidates = candidates,
                capturedAt = importedAtMillis
            )
        )
        val events = decision.readyEvents
        val disposition = decision.disposition
        val dayReconciliations = ImageImportDailyReconciliation.from(
            expectedDayTotals = expectedDayTotals,
            events = events,
            zoneId = zoneId
        )
        val imageDayEvidence = dayReconciliations.map { reconciliation ->
            ImageImportDayEvidence(
                imageIndex = index,
                date = reconciliation.date,
                expectedCents = reconciliation.expectedCents,
                parsedCents = reconciliation.parsedCents,
                parsedCount = reconciliation.parsedCount
            )
        }
        val diagnostic = ImageImportDiagnostic(
            index = index,
            candidateCount = candidates.size,
            recognizedLineCount = recognizedTexts.flatMap { it.lines() }
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .size,
            parsedCount = events.size,
            message = if (modelRequired) decision.reason else parseResult.message.ifBlank {
                if (events.isNotEmpty()) "识别出 ${events.size} 条，待确认导入" else "未解析到可导入明细"
            },
            recognizedTextPreview = parseResult.recognizedTextPreview,
            parsedPreview = events.toImportPreview(),
            recognizedLedgerMonth = recognizedLedgerSummary?.month,
            recognizedLedgerTotal = recognizedLedgerSummary?.totalAmount,
            recognizedLedgerCount = recognizedLedgerSummary?.entryCount,
            candidateDecisions = parseResult.candidateDecisions.map { decision ->
                ImageCandidateDecisionDiagnostic(
                    groupId = decision.groupId,
                    status = decision.status.name,
                    candidateCount = decision.candidates.size,
                    selectedSource = decision.selectedSource,
                    selectedPosition = decision.selectedPosition,
                    reason = decision.reason,
                    candidates = decision.candidates.mapIndexed { candidateIndex, candidate ->
                        ImageImportReviewCandidate(
                            id = "image:$index|group:${decision.groupId}|candidate:$candidateIndex",
                            event = candidate.event,
                            sourceSummary = candidate.toReviewSourceSummary(),
                            imageIndex = index,
                            isAggregateFallback = candidate.parsePath == ImageCandidateParsePath.TEXT_AGGREGATE
                        )
                    }
                )
            }
        )
        val unresolvedCount = diagnostic.candidateDecisions.count { it.status == "UNRESOLVED" }
        val outcomes = buildList {
            when (disposition) {
                ImageImportDisposition.READY_TO_IMPORT -> add(
                    ImageImportOutcome(index, ImageImportOutcomeKind.READY_TO_IMPORT, events.size)
                )
                ImageImportDisposition.REQUIRES_REVIEW -> add(
                    ImageImportOutcome(
                        index,
                        ImageImportOutcomeKind.REQUIRES_REVIEW,
                        unresolvedCount.coerceAtLeast(1),
                        decision.reason
                    )
                )
                ImageImportDisposition.RETRYABLE_FAILURE -> Unit
                ImageImportDisposition.IGNORED -> add(
                    ImageImportOutcome(index, ImageImportOutcomeKind.IGNORED, reason = decision.reason)
                )
            }
            if (disposition == ImageImportDisposition.READY_TO_IMPORT && unresolvedCount > 0) {
                add(
                    ImageImportOutcome(
                        index,
                        ImageImportOutcomeKind.REQUIRES_REVIEW,
                        unresolvedCount,
                        "仍有 $unresolvedCount 组候选需要人工核对"
                    )
                )
            }
        }
        val report = if (events.isEmpty()) {
            ImportReport(
                changedCount = 0,
                parsedCount = 0,
                message = if (modelRequired) decision.reason else parseResult.message,
                recognizedTextPreview = parseResult.recognizedTextPreview,
                imageDiagnostics = listOf(diagnostic),
                imageReviewEntries = events.mapIndexed { eventIndex, event ->
                    ImageImportReviewEntry("image:$index|parsed:$eventIndex", event, index)
                },
                imageDayEvidence = imageDayEvidence,
                imageOutcomes = outcomes
            )
        } else {
            ImportReport(
                changedCount = 0,
                parsedCount = events.size,
                message = "第 $index 张识别出 ${events.size} 条，待确认导入",
                recognizedTextPreview = parseResult.recognizedTextPreview,
                imageDiagnostics = listOf(diagnostic),
                pendingImageEvents = events,
                imageReviewEntries = events.mapIndexed { eventIndex, event ->
                    ImageImportReviewEntry("image:$index|parsed:$eventIndex", event, index)
                },
                imageDayEvidence = imageDayEvidence,
                imageOutcomes = outcomes
            )
        }
        return ImageImportTrace(
            index = index,
            report = report,
            candidates = candidates,
            parseResult = parseResult,
            dayReconciliations = dayReconciliations,
            decisionRoute = decision.route,
            disposition = disposition,
            readyEvents = events
        )
    }

    private fun failedTrace(index: Int, message: String): ImageImportTrace = ImageImportTrace(
        index = index,
        report = ImportReport(
            changedCount = 0,
            parsedCount = 0,
            message = "第 $index 张图片识别失败：$message",
            failedCount = 1,
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = index,
                    candidateCount = 0,
                    recognizedLineCount = 0,
                    parsedCount = 0,
                    message = message,
                    recognizedTextPreview = "",
                    parsedPreview = ""
                )
            ),
            imageOutcomes = listOf(
                ImageImportOutcome(index, ImageImportOutcomeKind.RETRYABLE_FAILURE, reason = message)
            )
        ),
        candidates = emptyList(),
        parseResult = ImageTextParseResult(null, message, ""),
        failureStage = ImageImportFailureStage.OCR,
        decisionRoute = ImageImportDecisionRoute.OCR_FAILURE,
        disposition = ImageImportDisposition.RETRYABLE_FAILURE
    )

    private fun List<ParsedExpenseEvent>.toImportPreview(maxItems: Int = 8): String =
        take(maxItems).joinToString("\n") { ImageImportPreviewFormatter.line(it) }

    private fun com.nanzhufeng.expensecapture.data.parser.ImageExpenseCandidate.toReviewSourceSummary(): String =
        listOfNotNull(
            origin.toDisplaySummary(),
            dateTimeEvidence.rowIndex?.let { "OCR 行 $it" },
            dateTimeEvidence.lineBox?.let { box -> "位置 ${box.left},${box.top}-${box.right},${box.bottom}" },
            parsePath.name
        ).joinToString("；")
}
