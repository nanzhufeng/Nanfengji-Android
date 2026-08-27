package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 保存在截图证据中的结构化摘要；完整 OCR 仍单独保留在 rawText。 */
@Serializable
internal data class ScreenshotAnalysisSummary(
    val capturedAt: Long,
    val decision: String,
    val reason: String,
    val completion: Boolean? = null,
    val completionSnippets: List<String> = emptyList(),
    val merchant: String? = null,
    val merchantSnippets: List<String> = emptyList(),
    val settlementAmount: Double? = null,
    val settlementSnippets: List<String> = emptyList(),
    val timestamp: Long? = null,
    val timeSource: String? = null,
    val platform: String? = null,
    val platformSnippets: List<String> = emptyList(),
    /** 以下字段全部来自唯一订单裁决核心；旧摘要缺失这些字段时仍可正常读取。 */
    val reasonCode: String = "",
    val resolvedFacts: ScreenshotResolvedFactsSummary? = null,
    val eventDecisions: List<ScreenshotEventDecisionSummary> = emptyList(),
    val fieldTrace: ScreenshotFieldTraceSummary = ScreenshotFieldTraceSummary(),
    val comparedEvidenceIds: List<Long> = emptyList(),
    /** 分析层已确认的全部事件，用于回放“候选 → 判定 → 写入”是否在同一边界。 */
    val events: List<ScreenshotAnalysisEventSummary> = emptyList(),
    val ocrCandidates: List<ScreenshotOcrCandidateSummary> = emptyList(),
    val reviewSuggestion: CaptureReviewSuggestion? = null
) {
    fun toDisplayText(): String = buildList {
        add("截图时间：${displayTime(capturedAt)}")
        add("处理结果：$reason")
        completion?.let { add("完成状态：${if (it) "已完成" else "未完成"}") }
        merchant?.let { add("商户：$it") }
        settlementAmount?.let { add("结算总额：¥${"%.2f".format(java.util.Locale.US, it)}") }
        if (timestamp != null && timeSource != null) add("记账时间：${displayTime(timestamp)}（$timeSource）")
        platform?.let { add("平台：$it") }
        settlementSnippets.firstOrNull()?.let { add("结算依据：$it") }
    }.joinToString("\n")

    private fun displayTime(value: Long): String = Instant.ofEpochMilli(value)
        .atZone(ZoneId.systemDefault())
        .format(screenshotAnalysisSummaryTimeFormat)
}

@Serializable
internal data class ScreenshotAnalysisEventSummary(
    val amount: Double,
    val merchant: String,
    val source: String,
    val eventType: String,
    val timestamp: Long? = null
)

@Serializable
internal data class ScreenshotResolvedFactsSummary(
    val platform: String? = null,
    val merchant: String,
    val normalizedMerchant: String,
    val settlementAmount: Double,
    val orderId: String? = null,
    val deliveryAddress: String? = null,
    val itemCount: Int? = null,
    val transactionTimestamp: Long,
    val timeSource: String,
    val capturedAt: Long
)

@Serializable
internal data class ScreenshotEventDecisionSummary(
    val action: String,
    val amount: Double,
    val merchant: String,
    val source: String,
    val eventType: String,
    val matchedEvidenceId: Long? = null,
    val matchedExpenseId: Long? = null,
    val repairMatchedExpense: Boolean = false,
    val timestamp: Long? = null,
    val provenDistinctOrder: Boolean = false
)

@Serializable
internal data class ScreenshotHistoryComparisonSummary(
    val evidenceId: Long,
    val result: String,
    val reasons: List<String> = emptyList()
)

@Serializable
internal data class ScreenshotFieldTraceSummary(
    val acceptedEvidence: List<String> = emptyList(),
    val rejectedEvidence: List<String> = emptyList(),
    val historyComparisons: List<ScreenshotHistoryComparisonSummary> = emptyList()
)

/** 自动截图的原始 OCR 候选，供失败证据按真实输入回放；不参与用户账本备注。 */
@Serializable
internal data class ScreenshotOcrCandidateSummary(
    val recognizer: String,
    val preprocess: String,
    val segmentIndex: Int,
    val segmentCount: Int,
    val segmentTop: Int,
    val segmentBottom: Int,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int,
    val text: String,
    val spatialText: String,
    val lines: List<ScreenshotOcrLineSummary>
)

@Serializable
internal data class ScreenshotOcrLineSummary(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

/**
 * Rebuilds the exact persisted OCR topology for read-only failure replay.
 * Unknown enum values deliberately degrade to UNKNOWN so historical evidence remains replayable.
 */
internal fun ScreenshotOcrCandidateSummary.toOcrTextCandidate(): OcrTextCandidate = OcrTextCandidate(
    text = text,
    spatialText = spatialText,
    lines = lines.map { line ->
        OcrLineBox(line.text, line.left, line.top, line.right, line.bottom)
    },
    origin = OcrRecognitionEvidence(
        recognizerKind = enumValueOrUnknown(recognizer, OcrRecognizerKind.UNKNOWN),
        preprocessKind = enumValueOrUnknown(preprocess, OcrPreprocessKind.UNKNOWN),
        segmentIndex = segmentIndex,
        segmentCount = segmentCount,
        segmentTop = segmentTop,
        segmentBottom = segmentBottom,
        sourceImageWidth = sourceImageWidth,
        sourceImageHeight = sourceImageHeight
    )
)

private inline fun <reified T : Enum<T>> enumValueOrUnknown(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

private val screenshotAnalysisSummaryTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal object ScreenshotAnalysisSummaryCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(
        analysis: ScreenshotAnalysisResult,
        capturedAt: Long,
        candidates: List<OcrTextCandidate> = emptyList()
    ): String {
        val decision = analysis.orderDecision
        val facts = decision.facts
        val decidedEvents = decision.eventDecisions
        val firstEvent = decidedEvents.firstOrNull()?.event
        val acceptedEvidence = decision.trace.acceptedEvidence
        val settlementSnippets = acceptedEvidence.filter(String::looksLikeSettlementEvidence)
        val merchantSnippets = acceptedEvidence.filterNot(String::looksLikeSettlementEvidence)
        return json.encodeToString(
            ScreenshotAnalysisSummary(
            capturedAt = capturedAt,
            decision = decision.overallAction.toLegacyAnalysisDecisionName(),
            reason = decision.userFacingReason(),
            completion = null,
            completionSnippets = emptyList(),
            merchant = facts?.merchant ?: firstEvent?.merchant,
            merchantSnippets = merchantSnippets,
            settlementAmount = facts?.settlementAmount ?: firstEvent?.amount,
            settlementSnippets = settlementSnippets,
            timestamp = facts?.transactionTimestamp ?: firstEvent?.timestamp,
            timeSource = facts?.timeSource?.name,
            platform = facts?.platform?.name ?: firstEvent?.sourceType?.displayPlatformName(),
            platformSnippets = emptyList(),
            reasonCode = decision.reasonCode.name,
            resolvedFacts = facts?.toSummary(),
            eventDecisions = decidedEvents.map(ScreenshotEventDecision::toSummary),
            fieldTrace = decision.trace.toSummary(),
            comparedEvidenceIds = decision.trace.historyComparisons.map(ScreenshotHistoryComparison::evidenceId).distinct(),
            events = decidedEvents.map { eventDecision ->
                val event = eventDecision.event
                ScreenshotAnalysisEventSummary(
                    amount = event.amount,
                    merchant = event.merchant,
                    source = event.sourceType.name,
                    eventType = event.eventType.name,
                    timestamp = event.timestamp
                )
            },
            ocrCandidates = candidates.map(OcrTextCandidate::toSummary),
            reviewSuggestion = decision.reviewSuggestion
        )
        )
    }

    /** 历史证据可没有摘要；格式损坏时交由 UI 显示原裁决原因，不影响账本。 */
    fun decode(value: String): ScreenshotAnalysisSummary? {
        if (value.isBlank()) return null
        return try {
            json.decodeFromString<ScreenshotAnalysisSummary>(value)
        } catch (_: SerializationException) {
            null
        }
    }
}

private fun ResolvedOrderFacts.toSummary() = ScreenshotResolvedFactsSummary(
    platform = platform?.name,
    merchant = merchant,
    normalizedMerchant = normalizedMerchant,
    settlementAmount = settlementAmount,
    orderId = orderId,
    deliveryAddress = deliveryAddress,
    itemCount = itemCount,
    transactionTimestamp = transactionTimestamp,
    timeSource = timeSource.name,
    capturedAt = capturedAt
)

private fun ScreenshotEventDecision.toSummary() = ScreenshotEventDecisionSummary(
    action = ledgerAction.name,
    amount = event.amount,
    merchant = event.merchant,
    source = event.sourceType.name,
    eventType = event.eventType.name,
    matchedEvidenceId = matchedEvidenceId,
    matchedExpenseId = matchedExpenseId,
    repairMatchedExpense = repairMatchedExpense,
    timestamp = event.timestamp,
    provenDistinctOrder = provenDistinctOrder
)

private fun ScreenshotDecisionTrace.toSummary() = ScreenshotFieldTraceSummary(
    acceptedEvidence = acceptedEvidence,
    rejectedEvidence = rejectedEvidence,
    historyComparisons = historyComparisons.map { comparison ->
        ScreenshotHistoryComparisonSummary(
            evidenceId = comparison.evidenceId,
            result = comparison.result,
            reasons = comparison.reasons
        )
    }
)

private fun ScreenshotLedgerAction.toLegacyAnalysisDecisionName(): String = when (this) {
    ScreenshotLedgerAction.NEW_ORDER,
    ScreenshotLedgerAction.DUPLICATE_ORDER -> ScreenshotAnalysisDecision.READY_TO_WRITE.name
    ScreenshotLedgerAction.NOT_TRANSACTION -> ScreenshotAnalysisDecision.IRRELEVANT.name
    ScreenshotLedgerAction.REVIEW_REQUIRED,
    ScreenshotLedgerAction.EXTRACTION_DEFECT -> ScreenshotAnalysisDecision.REQUIRES_REVIEW.name
}

private fun String.looksLikeSettlementEvidence(): Boolean =
    contains("实付") || contains("合计") || contains("金额") || contains('¥') || contains('￥')

private fun OcrTextCandidate.toSummary(): ScreenshotOcrCandidateSummary = ScreenshotOcrCandidateSummary(
    recognizer = origin.recognizerKind.name,
    preprocess = origin.preprocessKind.name,
    segmentIndex = origin.segmentIndex,
    segmentCount = origin.segmentCount,
    segmentTop = origin.segmentTop,
    segmentBottom = origin.segmentBottom,
    sourceImageWidth = origin.sourceImageWidth,
    sourceImageHeight = origin.sourceImageHeight,
    text = text,
    spatialText = spatialText,
    lines = lines.map(OcrLineBox::toSummary)
)

private fun OcrLineBox.toSummary(): ScreenshotOcrLineSummary = ScreenshotOcrLineSummary(
    text = text,
    left = left,
    top = top,
    right = right,
    bottom = bottom
)

private fun SourceType.displayPlatformName(): String? = when (this) {
    SourceType.ALIPAY -> "支付宝"
    SourceType.WECHAT_PAY -> "微信支付"
    SourceType.JD_BAITIAO -> "京东"
    SourceType.MEITUAN_MONTHLY_PAY -> "美团"
    SourceType.PINDUODUO -> "拼多多"
    SourceType.BANK_CARD -> "银行卡"
    SourceType.IMAGE -> null
    else -> null
}
