package com.nanzhufeng.expensecapture.data.diagnostic

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.ImageImportDayReconciliation
import com.nanzhufeng.expensecapture.data.parser.ImageCandidateDecision
import com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

/** Converts runtime OCR results into a trace that can be serialized without Android objects. */
object OcrDiagnosticTraceFactory {
    fun completed(
        runId: String,
        sourceName: String,
        sourceSha256: String,
        sourceImageWidth: Int,
        sourceImageHeight: Int,
        mode: OcrDiagnosticMode,
        startedAtMillis: Long,
        completedAtMillis: Long,
        candidates: List<OcrTextCandidate>,
        parseResult: ImageTextParseResult,
        imageImportReport: ImportReport? = null,
        imageImportDayReconciliations: List<ImageImportDayReconciliation> = emptyList(),
        screenshotDecision: ScreenshotCaptureDecision? = null,
        screenshotEvidence: ScreenshotEvidenceEntity? = null
    ): OcrDiagnosticTrace = OcrDiagnosticTrace(
        runId = runId,
        sourceName = sourceName,
        sourceSha256 = sourceSha256,
        sourceImageWidth = sourceImageWidth,
        sourceImageHeight = sourceImageHeight,
        mode = mode,
        startedAtMillis = startedAtMillis,
        completedAtMillis = completedAtMillis,
        candidates = candidates.map { candidate -> candidate.toTrace() },
        parse = parseResult.toTrace(screenshotDecision, screenshotEvidence),
        imageImportSummary = imageImportReport?.let(::imageImportSummary),
        imageImportDayReconciliations = imageImportDayReconciliations.map { reconciliation ->
            OcrDiagnosticImageImportDayReconciliation(
                date = reconciliation.date.toString(),
                expectedCents = reconciliation.expectedCents,
                parsedCents = reconciliation.parsedCents,
                differenceCents = reconciliation.differenceCents,
                parsedCount = reconciliation.parsedCount
            )
        },
        imageImportReport = imageImportReport
    )

    fun failed(
        runId: String,
        sourceName: String,
        sourceSha256: String,
        sourceImageWidth: Int,
        sourceImageHeight: Int,
        mode: OcrDiagnosticMode,
        startedAtMillis: Long,
        completedAtMillis: Long,
        stage: String,
        reason: String,
        candidates: List<OcrTextCandidate> = emptyList(),
        parseResult: ImageTextParseResult = ImageTextParseResult(null, "", ""),
        screenshotDecision: ScreenshotCaptureDecision? = null,
        screenshotEvidence: ScreenshotEvidenceEntity? = null
    ): OcrDiagnosticTrace = completed(
        runId = runId,
        sourceName = sourceName,
        sourceSha256 = sourceSha256,
        sourceImageWidth = sourceImageWidth,
        sourceImageHeight = sourceImageHeight,
        mode = mode,
        startedAtMillis = startedAtMillis,
        completedAtMillis = completedAtMillis,
        candidates = candidates,
        parseResult = parseResult,
        screenshotDecision = screenshotDecision,
        screenshotEvidence = screenshotEvidence
    ).copy(failure = OcrDiagnosticFailure(stage = stage, reason = reason))

    private fun OcrTextCandidate.toTrace(): OcrDiagnosticCandidateTrace = OcrDiagnosticCandidateTrace(
        recognizer = origin.recognizerKind.name,
        preprocess = origin.preprocessKind.name,
        segmentIndex = origin.segmentIndex,
        segmentCount = origin.segmentCount,
        segmentTop = origin.segmentTop,
        segmentBottom = origin.segmentBottom,
        sourceImageWidth = origin.sourceImageWidth,
        sourceImageHeight = origin.sourceImageHeight,
        sourceCropLeft = origin.sourceCropLeft,
        sourceCropTop = origin.sourceCropTop,
        sourceCropRight = origin.sourceCropRight,
        sourceCropBottom = origin.sourceCropBottom,
        inputImageWidth = origin.inputImageWidth,
        inputImageHeight = origin.inputImageHeight,
        text = text,
        spatialText = spatialText,
        lines = lines.map { line -> line.toTrace() }
    )

    private fun OcrLineBox.toTrace(): OcrDiagnosticLineTrace = OcrDiagnosticLineTrace(
        text = text,
        left = left,
        top = top,
        right = right,
        bottom = bottom
    )

    private fun ImageTextParseResult.toTrace(
        screenshotDecision: ScreenshotCaptureDecision?,
        screenshotEvidence: ScreenshotEvidenceEntity?
    ): OcrDiagnosticParseTrace = OcrDiagnosticParseTrace(
        message = message,
        recognizedTextPreview = recognizedTextPreview,
        events = events.map { event -> event.toTrace() },
        decisions = candidateDecisions.map { decision -> decision.toTrace() },
        screenshotDecision = screenshotDecision?.name ?: screenshotEvidence?.decision?.name,
        screenshotReason = screenshotEvidence?.decisionReason,
        screenshotMerchant = screenshotEvidence?.parsedMerchant,
        screenshotAmount = screenshotEvidence?.parsedAmount
    )

    private fun ParsedExpenseEvent.toTrace(): OcrDiagnosticEventTrace = OcrDiagnosticEventTrace(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant,
        timestamp = timestamp,
        l1Category = l1Category.name,
        l2Category = l2Category,
        region = region.name,
        sourceType = sourceType.name,
        eventType = eventType.name,
        includedInSpending = includedInSpending,
        confidence = confidence,
        rawText = rawText
    )

    private fun ImageCandidateDecision.toTrace(): OcrDiagnosticDecisionTrace = OcrDiagnosticDecisionTrace(
        groupId = groupId,
        status = status.name,
        candidateCount = candidates.size,
        selectedSource = selectedSource,
        selectedPosition = selectedPosition,
        reason = reason
    )

    fun imageImportSummary(report: ImportReport): OcrDiagnosticImageImportSummary =
        OcrDiagnosticImageImportSummary(
            parsedCount = report.parsedCount,
            failedCount = report.failedCount,
            pendingCount = report.pendingImageEvents.size,
            reconciliationSummary = report.imageReconciliationSummary,
            blockingReason = report.imageReconciliationBlockingReason,
            validatedMonthKeys = report.validatedImageMonthKeys.sorted()
        )
}
