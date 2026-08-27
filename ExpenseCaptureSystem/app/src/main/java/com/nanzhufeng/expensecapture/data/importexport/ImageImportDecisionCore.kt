package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.parser.ImageCandidateDecisionStatus
import com.nanzhufeng.expensecapture.data.parser.ImageCandidateParsePath
import com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotLedgerAction
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

/** 手动图片导入先区分“月账单列表”和“单笔交易截图”，再各走自己的裁决路径。 */
enum class ImageImportDecisionRoute {
    LEDGER_BATCH,
    SINGLE_TRANSACTION,
    NON_TRANSACTION,
    OCR_FAILURE
}

internal data class ImageImportDecisionResult(
    val route: ImageImportDecisionRoute,
    val disposition: ImageImportDisposition,
    val readyEvents: List<ParsedExpenseEvent>,
    val reason: String
)

internal object ImageImportDecisionCore {
    fun decideLedgerBatch(
        parseResult: ImageTextParseResult,
        hasRecognizedDayTotals: Boolean,
        hasRecognizedLedgerSummary: Boolean
    ): ImageImportDecisionResult? {
        val candidateEvidence = parseResult.candidateDecisions
            .flatMap { it.candidates }
            .any { candidate ->
                candidate.parsePath == ImageCandidateParsePath.SPATIAL_ROW ||
                    candidate.hasDayTotalSupport
            }
        val isLedgerBatch = candidateEvidence || hasRecognizedDayTotals || hasRecognizedLedgerSummary
        if (!isLedgerBatch) return null

        val unresolvedCount = parseResult.candidateDecisions.count {
            it.status == ImageCandidateDecisionStatus.UNRESOLVED
        }
        return if (parseResult.events.isNotEmpty()) {
            ImageImportDecisionResult(
                route = ImageImportDecisionRoute.LEDGER_BATCH,
                disposition = ImageImportDisposition.READY_TO_IMPORT,
                readyEvents = parseResult.events,
                reason = if (unresolvedCount > 0) {
                    "已确认 ${parseResult.events.size} 条月账单明细，另有 $unresolvedCount 组候选待核对"
                } else {
                    "已确认 ${parseResult.events.size} 条月账单明细"
                }
            )
        } else {
            ImageImportDecisionResult(
                route = ImageImportDecisionRoute.LEDGER_BATCH,
                disposition = ImageImportDisposition.REQUIRES_REVIEW,
                readyEvents = emptyList(),
                reason = "识别到月账单结构，但尚未形成可自动录入的逐条明细"
            )
        }
    }

    fun decideSingleTransaction(analysis: ScreenshotAnalysisResult): ImageImportDecisionResult {
        val readyEvents = analysis.orderDecision.eventDecisions
            .filter { decision ->
                decision.ledgerAction == ScreenshotLedgerAction.NEW_ORDER ||
                    decision.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER
            }
            .map { it.event }
        return when (analysis.orderDecision.overallAction) {
            ScreenshotLedgerAction.NEW_ORDER,
            ScreenshotLedgerAction.DUPLICATE_ORDER -> ImageImportDecisionResult(
                route = ImageImportDecisionRoute.SINGLE_TRANSACTION,
                disposition = if (readyEvents.isEmpty()) {
                    ImageImportDisposition.REQUIRES_REVIEW
                } else {
                    ImageImportDisposition.READY_TO_IMPORT
                },
                readyEvents = readyEvents,
                reason = analysis.reason
            )
            ScreenshotLedgerAction.REVIEW_REQUIRED,
            ScreenshotLedgerAction.EXTRACTION_DEFECT -> ImageImportDecisionResult(
                route = ImageImportDecisionRoute.SINGLE_TRANSACTION,
                disposition = ImageImportDisposition.REQUIRES_REVIEW,
                readyEvents = emptyList(),
                reason = analysis.reason
            )
            ScreenshotLedgerAction.NOT_TRANSACTION -> ImageImportDecisionResult(
                route = ImageImportDecisionRoute.NON_TRANSACTION,
                disposition = ImageImportDisposition.IGNORED,
                readyEvents = emptyList(),
                reason = analysis.reason
            )
        }
    }
}
