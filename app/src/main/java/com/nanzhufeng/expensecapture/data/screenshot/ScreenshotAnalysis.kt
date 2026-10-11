package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog

/** 兼容现有调用方的纯分析状态；最终事实和动作来自 [orderDecision]. */
internal enum class ScreenshotAnalysisDecision {
    IRRELEVANT,
    READY_TO_WRITE,
    REQUIRES_REVIEW
}

internal data class ScreenshotAnalysisResult(
    val rawText: String,
    val orderEvidence: ScreenshotOrderPageEvidence,
    val event: ParsedExpenseEvent?,
    val additionalEvents: List<ParsedExpenseEvent> = emptyList(),
    val decision: ScreenshotAnalysisDecision,
    val reason: String,
    val hasUnresolvedCandidateEvidence: Boolean,
    val transactionTimestamp: ScreenshotTransactionTimestamp,
    val orderDecision: ScreenshotOrderDecisionResult
)

/** 所有截图入口只通过唯一裁决核心；本对象仅保留旧调用签名。 */
internal object ScreenshotAnalysisEngine {
    fun analyzeRawText(
        rawText: String,
        capturedAt: Long,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
    ): ScreenshotAnalysisResult = analyze(
        candidates = listOf(
            OcrTextCandidate(
                text = rawText,
                spatialText = rawText,
                lines = emptyList()
            )
        ),
        capturedAt = capturedAt,
        categoryCatalog = categoryCatalog
    )

    fun analyze(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long,
        historicalOrders: List<HistoricalOrderFacts> = emptyList(),
        aiCandidate: ScreenshotAiFieldCandidate? = null,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults(),
        personalPreference: CategoryChoice? = null,
        modelRequired: Boolean = false,
        modelFailureReason: String? = null,
        personalEventType: com.nanzhufeng.expensecapture.domain.model.EventType? = null,
        personalFields: com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference = com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference()
    ): ScreenshotAnalysisResult {
        val orderDecision = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = capturedAt,
                candidates = candidates,
                historicalOrders = historicalOrders,
                aiCandidate = aiCandidate,
                categoryCatalog = categoryCatalog,
                personalPreference = personalPreference,
                modelRequired = modelRequired,
                modelFailureReason = modelFailureReason,
                personalEventType = personalEventType,
                personalFields = personalFields
            )
        )
        val orderEvidence = ScreenshotOrderPageEvidenceExtractor.extract(candidates, capturedAt)
        val events = orderDecision.eventDecisions.map(ScreenshotEventDecision::event)
        val decision = when (orderDecision.overallAction) {
            ScreenshotLedgerAction.NEW_ORDER,
            ScreenshotLedgerAction.DUPLICATE_ORDER -> ScreenshotAnalysisDecision.READY_TO_WRITE
            ScreenshotLedgerAction.NOT_TRANSACTION -> ScreenshotAnalysisDecision.IRRELEVANT
            ScreenshotLedgerAction.REVIEW_REQUIRED,
            ScreenshotLedgerAction.EXTRACTION_DEFECT -> ScreenshotAnalysisDecision.REQUIRES_REVIEW
        }
        val reason = orderDecision.userFacingReason()
        val transactionTimestamp = orderDecision.facts?.let { facts ->
            ScreenshotTransactionTimestamp(facts.transactionTimestamp, facts.timeSource)
        } ?: orderEvidence.timestamp
        return ScreenshotAnalysisResult(
            rawText = orderDecision.rawText,
            orderEvidence = orderEvidence,
            event = events.firstOrNull(),
            additionalEvents = events.drop(1),
            decision = decision,
            reason = reason,
            hasUnresolvedCandidateEvidence = orderDecision.reasonCode in setOf(
                ScreenshotDecisionReason.FIELD_CONFLICT,
                ScreenshotDecisionReason.EXTRACTION_DEFECT
            ),
            transactionTimestamp = transactionTimestamp,
            orderDecision = orderDecision
        )
    }
}
