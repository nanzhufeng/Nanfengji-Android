package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecision
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCore
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionInput
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlin.math.abs
import kotlin.math.roundToLong

internal enum class ScreenshotLedgerAction {
    NEW_ORDER,
    DUPLICATE_ORDER,
    REVIEW_REQUIRED,
    EXTRACTION_DEFECT,
    NOT_TRANSACTION
}

internal enum class ScreenshotDecisionReason {
    READY,
    FIELD_CONFLICT,
    INSUFFICIENT_IMAGE_EVIDENCE,
    EXTRACTION_DEFECT,
    NOT_TRANSACTION
}

internal data class HistoricalOrderFacts(
    val evidenceId: Long,
    val linkedExpenseId: Long?,
    val capturedAt: Long,
    val rawText: String,
    val parsedAmount: Double?,
    val parsedMerchant: String?,
    val analysisSummary: String,
    /** 只有原始入账证据可授权修复；重复证据只能用于去重。 */
    val repairEligible: Boolean = true
)

internal data class ResolvedOrderFacts(
    val platform: ScreenshotPlatform?,
    val merchant: String,
    val normalizedMerchant: String,
    val settlementAmount: Double,
    val orderId: String?,
    val deliveryAddress: String?,
    val itemCount: Int?,
    val journeySignature: String?,
    val productSignatures: Set<String>,
    val transactionTimestamp: Long,
    val timeSource: ScreenshotTransactionTimeSource,
    val capturedAt: Long
)

internal data class ScreenshotEventDecision(
    val event: ParsedExpenseEvent,
    val ledgerAction: ScreenshotLedgerAction,
    val matchedEvidenceId: Long? = null,
    val matchedExpenseId: Long? = null,
    val repairMatchedExpense: Boolean = false,
    val provenDistinctOrder: Boolean = false
)

internal data class ScreenshotHistoryComparison(
    val evidenceId: Long,
    val result: String,
    val reasons: List<String>
)

internal data class ScreenshotDecisionTrace(
    val acceptedEvidence: List<String> = emptyList(),
    val rejectedEvidence: List<String> = emptyList(),
    val historyComparisons: List<ScreenshotHistoryComparison> = emptyList()
)

internal data class ScreenshotOrderDecisionInput(
    val capturedAt: Long,
    val candidates: List<OcrTextCandidate>,
    val historicalOrders: List<HistoricalOrderFacts>
)

internal data class ScreenshotOrderDecisionResult(
    val rawText: String,
    val facts: ResolvedOrderFacts?,
    val eventDecisions: List<ScreenshotEventDecision>,
    val overallAction: ScreenshotLedgerAction,
    val reasonCode: ScreenshotDecisionReason,
    val trace: ScreenshotDecisionTrace,
    val reviewSuggestion: CaptureReviewSuggestion? = null
)

/** 用户提示、证据摘要和调试页都只从最终裁决结果取同一条原因。 */
internal fun ScreenshotOrderDecisionResult.userFacingReason(): String = when (reasonCode) {
    ScreenshotDecisionReason.READY -> "已取得可确认商户和唯一结算总额"
    ScreenshotDecisionReason.FIELD_CONFLICT -> reviewSuggestion?.issues
        ?.joinToString("；") { it.message }
        ?: "字段证据不一致，已保留待核对"
    ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE -> when {
        trace.rejectedEvidence.contains("merchant") -> "缺少可确认商户"
        trace.rejectedEvidence.contains("settlementAmount") -> "缺少唯一结算总额"
        else -> "图片证据不足，已保留待核对"
    }
    ScreenshotDecisionReason.EXTRACTION_DEFECT -> "可信 OCR 字段在内部裁决中丢失"
    ScreenshotDecisionReason.NOT_TRANSACTION -> "未识别为订单详情截图"
}

/**
 * 截图订单字段、事件和订单身份的唯一裁决入口。
 * 页面状态只保留在原始 OCR 中，绝不进入字段有效性或去重分支。
 */
internal object ScreenshotOrderDecisionCore {
    private data class FieldResolution<T>(
        val value: T?,
        val conflict: Boolean,
        val candidates: List<T> = emptyList()
    )

    fun decide(input: ScreenshotOrderDecisionInput): ScreenshotOrderDecisionResult {
        val rawText = input.candidates
            .flatMap(OcrTextCandidate::textVariants)
            .joinToString("\n")
            .trim()
        val pageEvidence = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = input.candidates,
            capturedAt = input.capturedAt
        )
        val rideOrderEvidence = ScreenshotRideOrderEvidenceExtractor.extract(rawText, input.capturedAt)
        val compatibilityEvents = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = input.candidates,
            importedAt = input.capturedAt
        ).events
        val compatibilityMerchant = compatibilityEvents.singleOrNull()
            ?.takeIf { event ->
                rideOrderEvidence == null &&
                    pageEvidence.merchant == null &&
                    !pageEvidence.merchantConflict &&
                    !pageEvidence.settlementAmountConflict &&
                    pageEvidence.settlementAmount?.value?.let { amount ->
                        abs(amount - event.amount) <= AMOUNT_TOLERANCE
                    } == true &&
                    rawText.hasTransactionStructure() &&
                    rawText.hasMerchantFieldShape(event.merchant) &&
                    ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(event.merchant) &&
                    pageEvidence.platform?.value?.sourceType
                        ?.let { platformSource ->
                            event.sourceType == SourceType.IMAGE || event.sourceType == platformSource
                        } != false
            }
        val contributions = buildList {
            rideOrderEvidence?.fields?.let(::addAll)
            if (rideOrderEvidence == null) {
                val hasOrderPageFields = pageEvidence.merchant != null || pageEvidence.settlementAmount != null
                pageEvidence.merchant?.let { evidence ->
                    add(ScreenshotFieldContribution.Merchant(evidence.value, ScreenshotContributionSource.ORDER_PAGE, 0, evidence.snippets))
                }
                pageEvidence.settlementAmount?.let { evidence ->
                    add(ScreenshotFieldContribution.SettlementAmount(evidence.value, ScreenshotContributionSource.ORDER_PAGE, 0, evidence.snippets))
                }
                pageEvidence.platform
                    ?.takeIf { evidence -> evidence.confidence >= MIN_FINAL_PLATFORM_CONFIDENCE }
                    ?.let { evidence ->
                    add(ScreenshotFieldContribution.Platform(evidence.value, ScreenshotContributionSource.ORDER_PAGE, 0, evidence.snippets))
                }
                if (hasOrderPageFields) {
                    add(
                        ScreenshotFieldContribution.Timestamp(
                            pageEvidence.timestamp.epochMillis,
                            pageEvidence.timestamp.source,
                            ScreenshotContributionSource.ORDER_PAGE,
                            0,
                            emptyList()
                        )
                    )
                    pageEvidence.productHints.forEach { hint ->
                        add(ScreenshotFieldContribution.ProductHint(hint, ScreenshotContributionSource.ORDER_PAGE, 0, listOf(hint)))
                    }
                }
            }
            ScreenshotCompactOrderEvidenceExtractor.extract(rawText, input.candidates, input.capturedAt)?.fields?.let(::addAll)
            ScreenshotCommerceOrderEvidenceExtractor.extract(rawText, input.capturedAt)?.fields?.let(::addAll)
            ScreenshotPaymentDetailEvidenceExtractor.extract(rawText, input.capturedAt)?.fields?.let(::addAll)
            compatibilityMerchant?.let { event ->
                add(
                    ScreenshotFieldContribution.Merchant(
                        event.merchant,
                        ScreenshotContributionSource.COMPATIBILITY,
                        50,
                        listOf(event.merchant, "compatibility-amount-agrees-with-order-page")
                    )
                )
            }
            compatibilityEvents.singleOrNull()
                ?.takeIf { rawText.hasExplicitMerchantAndAmountLabels() || rawText.hasLedgerRowStructure() }
                ?.let { event ->
                val source = ScreenshotContributionSource.COMPATIBILITY
                add(ScreenshotFieldContribution.Merchant(event.merchant, source, 50, listOf(event.merchant)))
                add(ScreenshotFieldContribution.SettlementAmount(event.amount, source, 50, listOf(event.amount.toString())))
                add(ScreenshotFieldContribution.Timestamp(event.timestamp, ScreenshotTransactionTimeSource.CAPTURED_AT, source, 50, emptyList()))
                add(ScreenshotFieldContribution.SourceTypeValue(event.sourceType, source, 50, listOf(event.sourceType.name)))
                add(ScreenshotFieldContribution.EventTypeValue(event.eventType, source, 50, listOf(event.eventType.name)))
                add(ScreenshotFieldContribution.RegionValue(event.region, source, 50, listOf(event.region.name)))
                event.rawText.takeIf(String::isNotBlank)?.let { hint ->
                    add(ScreenshotFieldContribution.ProductHint(hint, source, 50, listOf(hint)))
                }
                }
        }
        val hasSpecializedFields = contributions.any { it.source != ScreenshotContributionSource.COMPATIBILITY }
        if (!hasSpecializedFields && compatibilityEvents.size > 1) {
            return decideCompatibilityEvents(rawText, compatibilityEvents, input.historicalOrders)
        }
        val merchantResolution = contributions.resolveMerchant()
        val amountResolution = contributions.resolveAmount()
        val platform = contributions.resolvePlatform()
        val merchantEvidence = merchantResolution.value
        val amountEvidence = amountResolution.value
        val merchant = merchantEvidence?.value
        val amount = amountEvidence?.value
        val exactLinkedHistoricalOrderIdMatch = ScreenshotOrderEvidence.from(rawText, amount)
            ?.orderId
            ?.let { currentOrderId ->
                input.historicalOrders.firstOrNull { historical ->
                    historical.linkedExpenseId != null &&
                    ScreenshotOrderEvidence.from(historical.rawText, historical.parsedAmount)?.orderId == currentOrderId
                }
            }
        // 页面层已经看到商家身份冲突时，任何紧凑解析器或兼容回退都不得用一个标量
        // “治愈”冲突。金额不能在这里一刀拦截：优惠券/随单购页面本来就会同时出现
        // 主单、附单与总实付，必须先交给多事件协调器按角色和加总关系核对。
        // 唯一例外是稳定订单号已精确命中历史证据：该路径只允许输出“重复、零写入”，
        // 不能授权新建或修复原账，因此不需要让损坏的商家 OCR 阻断判重。
        if (pageEvidence.merchantConflict && exactLinkedHistoricalOrderIdMatch == null) {
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = null,
                eventDecisions = emptyList(),
                overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                reasonCode = ScreenshotDecisionReason.FIELD_CONFLICT,
                trace = ScreenshotDecisionTrace(
                    rejectedEvidence = listOf("merchant-conflict")
                ),
                reviewSuggestion = reviewSuggestion(
                    rawText = rawText,
                    capturedAt = input.capturedAt,
                    pageEvidence = pageEvidence,
                    merchantEvidence = merchantEvidence,
                    amountEvidence = amountEvidence,
                    merchantCandidates = ScreenshotMerchantTextRoleClassifier.distinctEligibleCandidates(
                        merchantResolution.candidates.map { it.value } +
                            pageEvidence.merchantCandidateEvidence
                    ),
                    amountCandidates = (
                        amountResolution.candidates.map { it.value.toString() } +
                            pageEvidence.settlementCandidateEvidence
                        ).distinct(),
                    merchantConflict = true,
                    amountConflict = false,
                    extractionDefect = false,
                    resolvedPlatform = platform
                )
            )
        }
        if (merchant == null || amount == null) {
            if (!rawText.hasTransactionStructure()) {
                return ScreenshotOrderDecisionResult(
                    rawText = rawText,
                    facts = null,
                    eventDecisions = emptyList(),
                    overallAction = ScreenshotLedgerAction.NOT_TRANSACTION,
                    reasonCode = ScreenshotDecisionReason.NOT_TRANSACTION,
                    trace = ScreenshotDecisionTrace(rejectedEvidence = listOf("no-direct-transaction-fields"))
                )
            }
            val merchantConflict = merchantResolution.conflict || pageEvidence.merchantConflict
            val amountConflict = amountResolution.conflict || pageEvidence.settlementAmountConflict
            if (merchantConflict || amountConflict) {
                return ScreenshotOrderDecisionResult(
                    rawText = rawText,
                    facts = null,
                    eventDecisions = emptyList(),
                    overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                    reasonCode = ScreenshotDecisionReason.FIELD_CONFLICT,
                    trace = ScreenshotDecisionTrace(
                        rejectedEvidence = listOfNotNull(
                            "merchant-conflict".takeIf { merchantConflict },
                            "settlement-amount-conflict".takeIf { amountConflict }
                        )
                    ),
                    reviewSuggestion = reviewSuggestion(
                        rawText = rawText,
                        capturedAt = input.capturedAt,
                        pageEvidence = pageEvidence,
                        merchantEvidence = merchantEvidence,
                        amountEvidence = amountEvidence,
                        merchantCandidates = ScreenshotMerchantTextRoleClassifier.distinctEligibleCandidates(
                            merchantResolution.candidates.map { it.value } + pageEvidence.merchantCandidateEvidence
                        ),
                        amountCandidates = (
                            amountResolution.candidates.map { it.value.toString() } + pageEvidence.settlementCandidateEvidence
                            ).distinct(),
                        merchantConflict = merchantConflict,
                        amountConflict = amountConflict,
                        extractionDefect = false,
                        resolvedPlatform = platform
                    )
                )
            }
            val directFieldWasLost = rawText.hasDirectOrderMerchantAndAmount()
            val action = if (directFieldWasLost) {
                ScreenshotLedgerAction.EXTRACTION_DEFECT
            } else {
                ScreenshotLedgerAction.REVIEW_REQUIRED
            }
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = null,
                eventDecisions = emptyList(),
                overallAction = action,
                reasonCode = if (directFieldWasLost) {
                    ScreenshotDecisionReason.EXTRACTION_DEFECT
                } else {
                    ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE
                },
                trace = ScreenshotDecisionTrace(
                    acceptedEvidence = listOfNotNull(
                        merchantEvidence?.snippets?.joinToString(" | "),
                        amountEvidence?.snippets?.joinToString(" | ")
                    ),
                    rejectedEvidence = listOfNotNull(
                        "merchant".takeIf { merchant == null },
                        "settlementAmount".takeIf { amount == null }
                    )
                ),
                reviewSuggestion = reviewSuggestion(
                    rawText = rawText,
                    capturedAt = input.capturedAt,
                    pageEvidence = pageEvidence,
                    merchantEvidence = merchantEvidence,
                    amountEvidence = amountEvidence,
                    merchantCandidates = ScreenshotMerchantTextRoleClassifier.distinctEligibleCandidates(
                        merchantResolution.candidates.map { it.value } + pageEvidence.merchantCandidateEvidence
                    ),
                    amountCandidates = (
                        amountResolution.candidates.map { it.value.toString() } + pageEvidence.settlementCandidateEvidence
                        ).distinct(),
                    merchantConflict = false,
                    amountConflict = false,
                    extractionDefect = directFieldWasLost,
                    resolvedPlatform = platform
                )
            )
        }

        val identity = ScreenshotOrderEvidence.from(rawText, amount)
        val normalizedMerchant = MerchantNormalizer.normalize(merchant)
        val timestamp = contributions.filterIsInstance<ScreenshotFieldContribution.Timestamp>()
            .minByOrNull(ScreenshotFieldContribution.Timestamp::priority)
            ?: ScreenshotFieldContribution.Timestamp(
                input.capturedAt,
                ScreenshotTransactionTimeSource.CAPTURED_AT,
                ScreenshotContributionSource.COMPATIBILITY,
                100,
                emptyList()
            )
        val facts = ResolvedOrderFacts(
            platform = platform,
            merchant = merchant,
            normalizedMerchant = normalizedMerchant,
            settlementAmount = amount,
            orderId = identity?.orderId,
            deliveryAddress = identity?.deliveryAddress,
            itemCount = identity?.itemCount,
            journeySignature = identity?.journeySignature,
            productSignatures = identity?.productSignatures.orEmpty(),
            transactionTimestamp = timestamp.value,
            timeSource = timestamp.timeSource,
            capturedAt = input.capturedAt
        )
        val sourceType = platform?.sourceType
            ?: contributions.filterIsInstance<ScreenshotFieldContribution.SourceTypeValue>()
                .minByOrNull(ScreenshotFieldContribution.SourceTypeValue::priority)
                ?.value
            ?: SourceType.IMAGE
        val contributedEventType = contributions.filterIsInstance<ScreenshotFieldContribution.EventTypeValue>()
            .minByOrNull(ScreenshotFieldContribution.EventTypeValue::priority)
            ?.value
        val eventType = if (ScreenshotRefundEvidenceExtractor.isRefund(rawText)) {
            EventType.REFUND
        } else {
            contributedEventType ?: EventType.EXPENSE
        }
        val region = contributions.filterIsInstance<ScreenshotFieldContribution.RegionValue>()
            .minByOrNull(ScreenshotFieldContribution.RegionValue::priority)
            ?.value
            ?: Region.CN
        val productHints = contributions.filterIsInstance<ScreenshotFieldContribution.ProductHint>()
            .filter { it.priority == contributions.filterIsInstance<ScreenshotFieldContribution.ProductHint>().minOfOrNull(ScreenshotFieldContribution.ProductHint::priority) }
            .map(ScreenshotFieldContribution.ProductHint::value)
            .distinct()
        val compatibilityCategory = compatibilityEvents.singleOrNull()?.let { event ->
            com.nanzhufeng.expensecapture.domain.model.CategoryChoice(event.l1Category, event.l2Category)
        }
        val merchantCategory = CategoryClassifier.legacyClassifyExpense(
                merchant = merchant,
                note = "",
                sourceType = SourceType.UNKNOWN
            )
        val hasMealDeliverySemantics = compatibilityCategory.isMealDeliveryDefault() ||
            merchantCategory.isMealDeliveryDefault()
        val categoryDecision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = merchant,
                productTexts = productHints,
                sourceType = sourceType,
                isFoodDeliveryOrder = rawText.hasFoodDeliveryFulfillmentCue(sourceType) &&
                    hasMealDeliverySemantics,
                amount = amount
            )
        )
        if (categoryDecision is AutomaticCategoryDecision.ReviewRequired && categoryDecision.candidates.isNotEmpty()) {
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = facts,
                eventDecisions = emptyList(),
                overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                reasonCode = ScreenshotDecisionReason.FIELD_CONFLICT,
                trace = ScreenshotDecisionTrace(
                    acceptedEvidence = merchantEvidence.snippets + amountEvidence.snippets,
                    rejectedEvidence = listOf("category-conflict")
                ),
                reviewSuggestion = CaptureReviewSuggestion(
                    draft = CaptureReviewDraft(
                        amount = amount,
                        merchant = merchant,
                        timestamp = facts.transactionTimestamp,
                        sourceType = sourceType,
                        region = region,
                        eventType = eventType,
                        rawText = rawText
                    ),
                    issues = listOf(
                        CaptureReviewIssue(
                            CaptureReviewIssueCode.CATEGORY_CONFLICT,
                            "商品分类证据不一致，请确认消费分类",
                            categoryDecision.candidates.map { it.l2 }
                        )
                    )
                )
            )
        }
        val category = when (categoryDecision) {
            is AutomaticCategoryDecision.Resolved -> categoryDecision.choice
            is AutomaticCategoryDecision.ReviewRequired -> CategoryClassifier.classifyExpense(
                merchant = merchant,
                note = productHints.joinToString(" "),
                amount = amount,
                sourceType = sourceType
            )
        }
        val event = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalizedMerchant,
            rawText = rawText,
            l1Category = category.l1,
            l2Category = category.l2,
            region = region,
            timestamp = facts.transactionTimestamp,
            sourceType = sourceType,
            eventType = eventType,
            confidence = 0.9,
            ledgerNote = rawText.toCaptureLedgerNote()
        )

        val comparisons = mutableListOf<ScreenshotHistoryComparison>()
        val primaryDecision = decideEvent(event, facts, input.historicalOrders, comparisons)
        val splitEvents = splitMeituanCouponPackageEvents(rawText, event)
        val eventDecisions = when {
            pageEvidence.merchantConflict && exactLinkedHistoricalOrderIdMatch != null -> {
                // 商家 OCR 已冲突时，稳定订单号只能证明“这张图处理过”，不能授权任何新写入。
                // 即使页面还能拆出券包等附加事件，也必须全部沿用同一历史证据判重，且禁止修复旧账。
                (splitEvents ?: listOf(event)).map { duplicateEvent ->
                    ScreenshotEventDecision(
                        event = duplicateEvent,
                        ledgerAction = ScreenshotLedgerAction.DUPLICATE_ORDER,
                        matchedEvidenceId = exactLinkedHistoricalOrderIdMatch.evidenceId,
                        matchedExpenseId = exactLinkedHistoricalOrderIdMatch.linkedExpenseId,
                        repairMatchedExpense = false,
                        provenDistinctOrder = false
                    )
                }
            }
            splitEvents == null -> listOf(primaryDecision)
            else -> listOf(primaryDecision.copy(event = splitEvents.first())) + splitEvents.drop(1).map { additional ->
                decideAdditionalEvent(additional, facts, input.historicalOrders)
            }
        }
        val overallAction = when {
            eventDecisions.all { it.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER } -> {
                ScreenshotLedgerAction.DUPLICATE_ORDER
            }
            eventDecisions.any { it.ledgerAction == ScreenshotLedgerAction.NEW_ORDER } -> {
                ScreenshotLedgerAction.NEW_ORDER
            }
            else -> primaryDecision.ledgerAction
        }
        return ScreenshotOrderDecisionResult(
            rawText = rawText,
            facts = facts,
            eventDecisions = eventDecisions,
            overallAction = overallAction,
            reasonCode = ScreenshotDecisionReason.READY,
            trace = ScreenshotDecisionTrace(
                acceptedEvidence = buildList {
                    addAll(merchantEvidence.snippets)
                    addAll(amountEvidence.snippets)
                    facts.orderId?.let { add("orderId=$it") }
                    facts.deliveryAddress?.let { add("deliveryAddress=$it") }
                    facts.itemCount?.let { add("itemCount=$it") }
                },
                historyComparisons = comparisons
            )
        )
    }

    private fun decideEvent(
        event: ParsedExpenseEvent,
        facts: ResolvedOrderFacts,
        history: List<HistoricalOrderFacts>,
        comparisons: MutableList<ScreenshotHistoryComparison>
    ): ScreenshotEventDecision {
        var duplicate: HistoricalOrderFacts? = null
        for (historical in history) {
            val comparison = compare(facts, historical)
            comparisons += comparison
            if (comparison.result == SAME_ORDER) {
                duplicate = historical
                break
            }
        }
        return ScreenshotEventDecision(
            event = event,
            ledgerAction = if (duplicate == null) ScreenshotLedgerAction.NEW_ORDER else ScreenshotLedgerAction.DUPLICATE_ORDER,
            matchedEvidenceId = duplicate?.evidenceId,
            matchedExpenseId = duplicate?.linkedExpenseId,
            repairMatchedExpense = duplicate?.linkedExpenseId != null &&
                duplicate.repairEligible &&
                facts.timeSource == ScreenshotTransactionTimeSource.ORDER_TIME &&
                duplicate.parsedAmount?.let { abs(it - facts.settlementAmount) <= AMOUNT_TOLERANCE } == true &&
                duplicate.parsedMerchant?.let(MerchantNormalizer::normalize) == facts.normalizedMerchant,
            provenDistinctOrder = duplicate == null && comparisons.none { it.result == INSUFFICIENT }
        )
    }

    private fun decideCompatibilityEvents(
        rawText: String,
        compatibilityEvents: List<ParsedExpenseEvent>,
        history: List<HistoricalOrderFacts>
    ): ScreenshotOrderDecisionResult {
        val rebuilt = compatibilityEvents.map { sourceEvent ->
            val category = CategoryClassifier.classifyExpense(
                merchant = sourceEvent.merchant,
                note = sourceEvent.rawText,
                amount = sourceEvent.amount,
                sourceType = sourceEvent.sourceType
            )
            sourceEvent.copy(
                normalizedMerchant = MerchantNormalizer.normalize(sourceEvent.merchant),
                l1Category = category.l1,
                l2Category = category.l2,
                rawText = rawText
            )
        }
        val eventDecisions = rebuilt.map { event ->
            val duplicate = findHistoricalEvent(event, history)
            ScreenshotEventDecision(
                event = event,
                ledgerAction = if (duplicate == null) ScreenshotLedgerAction.NEW_ORDER else ScreenshotLedgerAction.DUPLICATE_ORDER,
                matchedEvidenceId = duplicate?.evidenceId,
                matchedExpenseId = duplicate?.linkedExpenseId,
                provenDistinctOrder = false
            )
        }
        return ScreenshotOrderDecisionResult(
            rawText = rawText,
            facts = null,
            eventDecisions = eventDecisions,
            overallAction = if (eventDecisions.any { it.ledgerAction == ScreenshotLedgerAction.NEW_ORDER }) {
                ScreenshotLedgerAction.NEW_ORDER
            } else {
                ScreenshotLedgerAction.DUPLICATE_ORDER
            },
            reasonCode = ScreenshotDecisionReason.READY,
            trace = ScreenshotDecisionTrace(
                acceptedEvidence = listOf("compatibility-events=${rebuilt.size}"),
                historyComparisons = eventDecisions.mapNotNull { decision ->
                    decision.matchedEvidenceId?.let { evidenceId ->
                        ScreenshotHistoryComparison(evidenceId, SAME_ORDER, listOf("same-event-facts"))
                    }
                }.distinctBy(ScreenshotHistoryComparison::evidenceId)
            )
        )
    }

    private fun decideAdditionalEvent(
        event: ParsedExpenseEvent,
        facts: ResolvedOrderFacts,
        history: List<HistoricalOrderFacts>
    ): ScreenshotEventDecision {
        val duplicate = history.firstOrNull { historical ->
            val summary = ScreenshotAnalysisSummaryCodec.decode(historical.analysisSummary)
            summary?.events.orEmpty().any { previous ->
                previous.matches(event) && (
                    compare(facts, historical).result == SAME_ORDER ||
                        previous.timestamp?.let { abs(it - event.timestamp) <= ORDER_EVIDENCE_WINDOW_MS } == true ||
                        abs(historical.capturedAt - event.timestamp) <= ORDER_EVIDENCE_WINDOW_MS
                    )
            }
        }
        return ScreenshotEventDecision(
            event = event,
            ledgerAction = if (duplicate == null) ScreenshotLedgerAction.NEW_ORDER else ScreenshotLedgerAction.DUPLICATE_ORDER,
            matchedEvidenceId = duplicate?.evidenceId,
            matchedExpenseId = duplicate?.linkedExpenseId
        )
    }

    private fun findHistoricalEvent(
        event: ParsedExpenseEvent,
        history: List<HistoricalOrderFacts>
    ): HistoricalOrderFacts? = history.firstOrNull { historical ->
        ScreenshotAnalysisSummaryCodec.decode(historical.analysisSummary)
            ?.events
            .orEmpty()
            .any { previous ->
                previous.matches(event) && (
                    previous.timestamp?.let { abs(it - event.timestamp) <= ORDER_EVIDENCE_WINDOW_MS } == true ||
                        abs(historical.capturedAt - event.timestamp) <= ORDER_EVIDENCE_WINDOW_MS
                    )
            }
    }

    private fun ScreenshotAnalysisEventSummary.matches(event: ParsedExpenseEvent): Boolean =
        MerchantNormalizer.normalize(merchant) == event.normalizedMerchant &&
            abs(amount - event.amount) <= AMOUNT_TOLERANCE &&
            eventType == event.eventType.name &&
            source == event.sourceType.name

    private fun List<ScreenshotFieldContribution>.resolveMerchant(): FieldResolution<ScreenshotFieldContribution.Merchant> {
        val values = filterIsInstance<ScreenshotFieldContribution.Merchant>()
            .filter { ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(it.value) }
        if (values.isEmpty()) return FieldResolution(null, conflict = false)
        val canonical = values.filter { it.source == ScreenshotContributionSource.ORDER_PAGE }
        val considered = canonical.ifEmpty { values }
        val winners = considered
            .groupBy { MerchantNormalizer.normalize(it.value) }
            .filterKeys(String::isNotBlank)
        return FieldResolution(
            value = winners.values.singleOrNull()?.first(),
            conflict = winners.size > 1,
            candidates = winners.values.map { it.first() }
        )
    }

    private fun List<ScreenshotFieldContribution>.resolveAmount(): FieldResolution<ScreenshotFieldContribution.SettlementAmount> {
        val values = filterIsInstance<ScreenshotFieldContribution.SettlementAmount>()
        if (values.isEmpty()) return FieldResolution(null, conflict = false)
        val canonical = values.filter { it.source == ScreenshotContributionSource.ORDER_PAGE }
        val considered = canonical.ifEmpty { values }
        val winners = considered
            .groupBy { kotlin.math.round(it.value * 100).toLong() }
        return FieldResolution(
            value = winners.values.singleOrNull()?.first(),
            conflict = winners.size > 1,
            candidates = winners.values.map { it.first() }
        )
    }

    private fun List<ScreenshotFieldContribution>.resolvePlatform(): ScreenshotPlatform? {
        val values = filterIsInstance<ScreenshotFieldContribution.Platform>()
        if (values.isEmpty()) return null
        val canonical = values.filter { it.source == ScreenshotContributionSource.ORDER_PAGE }
        val considered = canonical.ifEmpty { values }
        return considered.map(ScreenshotFieldContribution.Platform::value).distinct().singleOrNull()
    }

    private fun splitMeituanCouponPackageEvents(
        rawText: String,
        primaryEvent: ParsedExpenseEvent
    ): List<ParsedExpenseEvent>? {
        if (primaryEvent.sourceType != SourceType.MEITUAN_MONTHLY_PAY || !rawText.contains("随单购买")) return null
        val paidAmount = Regex("实付\\s*[¥￥]\\s*(\\d+(?:[.．]\\d{1,2})?)")
            .findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.replace('．', '.')?.toDoubleOrNull() }
            .distinct()
            .singleOrNull()
            ?: return null
        val expectedCoupon = paidAmount - primaryEvent.amount
        val directCouponAmount = Regex(
            "神券包.*?(?:(?:合计|台计|合計|台計)\\s*[¥￥]|[>＞]\\s*(?:[|｜]\\s*)?[¥￥*])\\s*(\\d+(?:[.．]\\d{1,2})?)"
        ).findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.replace('．', '.')?.toDoubleOrNull() }
            .filter { expectedCoupon <= 0.0 || abs(it - expectedCoupon) <= AMOUNT_TOLERANCE }
            .distinct()
            .singleOrNull()
        val lines = rawText.lines()
        val nearbyCouponAmounts = lines.withIndex()
            .filter { (_, line) -> line.contains("神券包") }
            .flatMap { (index, _) -> lines.drop(index).take(13).asSequence() }
            .mapNotNull { line ->
                Regex("(?:(?:合计|台计|合計|台計)\\s*[¥￥]?|^[|｜]?\\s*[¥￥*])\\s*(\\d+(?:[.．]\\d{1,2})?)")
                    .find(line)?.groupValues?.getOrNull(1)?.replace('．', '.')?.toDoubleOrNull()
            }
            .filter { expectedCoupon <= 0.0 || abs(it - expectedCoupon) <= AMOUNT_TOLERANCE }
            .distinct()
            .toList()
        val couponAmount = when {
            expectedCoupon > 0.0 -> directCouponAmount ?: nearbyCouponAmounts.singleOrNull()
            nearbyCouponAmounts.size == 2 &&
                abs(nearbyCouponAmounts.sum() - paidAmount) <= AMOUNT_TOLERANCE ->
                // 仅在“实付款 + 神券包区块 + 两个小计恰好对账”同时成立时，末项才是券包金额。
                nearbyCouponAmounts.last()
            else -> directCouponAmount ?: nearbyCouponAmounts.singleOrNull()
        } ?: return null
        val primaryAmount = when {
            abs(primaryEvent.amount - paidAmount) <= AMOUNT_TOLERANCE -> paidAmount - couponAmount
            else -> primaryEvent.amount
        }.roundToCents()
        if (primaryAmount <= 0.0 || abs(primaryAmount + couponAmount - paidAmount) > AMOUNT_TOLERANCE) {
            return null
        }
        return listOf(
            primaryEvent.copy(amount = primaryAmount),
            primaryEvent.copy(
                amount = couponAmount,
                merchant = "神券包",
                normalizedMerchant = MerchantNormalizer.normalize("神券包"),
                l1Category = L1Category.OTHER_ABNORMAL,
                l2Category = "其他消费",
                confidence = 0.9,
                ledgerNote = ""
            )
        )
    }

    private fun String.toCaptureLedgerNote(): String {
        val normalized = replace('費', '费').replace('計', '计')
        val platform = when {
            ScreenshotCommerceOrderEvidenceExtractor.isMarketplaceOrderPage(this) &&
                listOf("抖音", "料音", "音旗").any(normalized::contains) -> "抖音"
            else -> listOf("抖音", "美团", "微信", "支付宝", "京东", "白条", "中国银行", "银联", "淘宝", "滴滴")
                .firstOrNull(::contains)
        }
        val product = when {
            platform == "京东" -> ScreenshotCommerceOrderEvidenceExtractor.jdProduct(this)
            ScreenshotCommerceOrderEvidenceExtractor.isMarketplaceOrderPage(this) ->
                ScreenshotCommerceOrderEvidenceExtractor.marketplaceProduct(this)
            normalized.contains("Apple Gift Card", ignoreCase = true) -> "Apple Gift Card"
            normalized.contains("Gift Card", ignoreCase = true) || normalized.contains("GiftCard", ignoreCase = true) -> "Gift Card"
            normalized.contains("水电") || normalized.contains("电费") || normalized.contains("水费") -> "水电缴费"
            normalized.contains("话费") -> "话费充值"
            normalized.contains("打车") || normalized.contains("实时单") -> "打车行程"
            else -> null
        }
        val foreignFaceValue = Regex("(\\d+(?:[.．]\\d{1,2})?)\\s*美元")
            .find(normalized)?.groupValues?.getOrNull(1)?.replace('．', '.')
        return LedgerRemarkComposer.compose(product, foreignFaceValue?.let { "${it}美元" })
    }

    private fun Double.roundToCents(): Double = (this * 100.0).roundToLong() / 100.0

    private fun compare(
        current: ResolvedOrderFacts,
        historical: HistoricalOrderFacts
    ): ScreenshotHistoryComparison {
        val previousIdentity = ScreenshotOrderEvidence.from(historical.rawText, historical.parsedAmount)
        val previousOrderId = previousIdentity?.orderId
        if (current.orderId != null && previousOrderId != null) {
            return if (current.orderId == previousOrderId) {
                comparison(historical, SAME_ORDER, "same-order-id")
            } else {
                comparison(historical, DISTINCT_ORDER, "different-order-id")
            }
        }
        val previousAmount = historical.parsedAmount
            ?: return comparison(historical, INSUFFICIENT, "missing-historical-amount")
        if (abs(current.settlementAmount - previousAmount) > AMOUNT_TOLERANCE) {
            return comparison(historical, DISTINCT_ORDER, "different-amount")
        }
        if (current.platform != null && previousIdentity?.platform != null) {
            if (previousIdentity.platform != current.platform) {
                return comparison(historical, DISTINCT_ORDER, "different-platform")
            }
        }
        if (current.journeySignature != null && previousIdentity?.journeySignature != null) {
            return if (current.journeySignature == previousIdentity.journeySignature) {
                comparison(historical, SAME_ORDER, "same-ride-time")
            } else {
                comparison(historical, DISTINCT_ORDER, "different-ride-time")
            }
        }

        val sameAddress = current.deliveryAddress != null &&
            previousIdentity?.deliveryAddress != null &&
            current.deliveryAddress == previousIdentity.deliveryAddress
        if (current.deliveryAddress != null && previousIdentity?.deliveryAddress != null && !sameAddress) {
            return comparison(historical, DISTINCT_ORDER, "different-address")
        }
        val sameCount = current.itemCount != null &&
            previousIdentity?.itemCount != null &&
            current.itemCount == previousIdentity.itemCount
        if (current.itemCount != null && previousIdentity?.itemCount != null && !sameCount) {
            return comparison(historical, DISTINCT_ORDER, "different-item-count")
        }

        val matchingProductSignatures = current.productSignatures intersect previousIdentity?.productSignatures.orEmpty()
        val sameProductContent = matchingProductSignatures.size >= MIN_MATCHING_PRODUCT_SIGNATURES

        val previousTimestamp = historical.rawText
            .extractScreenshotTransactionTimestamp(historical.capturedAt)
            .epochMillis
        val previousMerchant = historical.parsedMerchant?.let(MerchantNormalizer::normalize).orEmpty()
        val exactMerchant = previousMerchant == current.normalizedMerchant
        val hasStructuralAnchor = current.deliveryAddress != null ||
            previousIdentity?.deliveryAddress != null ||
            current.itemCount != null ||
            previousIdentity?.itemCount != null
        val hasMatchingStructuralAnchor = sameAddress || sameCount || sameProductContent
        val merchantCompatible = exactMerchant || (
            hasMatchingStructuralAnchor && (
                merchantSimilarity(current.normalizedMerchant, previousMerchant) >= MIN_MERCHANT_SIMILARITY ||
                    merchantEditDistance(current.normalizedMerchant, previousMerchant) <= MAX_MERCHANT_OCR_EDIT_DISTANCE
                )
            )
        if (!merchantCompatible) {
            return comparison(historical, DISTINCT_ORDER, "different-merchant")
        }
        val outsideNormalWindow = abs(current.transactionTimestamp - previousTimestamp) > ORDER_EVIDENCE_WINDOW_MS &&
            abs(current.capturedAt - historical.capturedAt) > ORDER_EVIDENCE_WINDOW_MS
        val withinStrongContentWindow = abs(current.capturedAt - historical.capturedAt) <= STRONG_CONTENT_EVIDENCE_WINDOW_MS
        if (outsideNormalWindow && !(withinStrongContentWindow && sameCount && sameProductContent)) {
            return comparison(historical, DISTINCT_ORDER, "outside-one-hour-window")
        }
        if (!hasStructuralAnchor) {
            return comparison(historical, INSUFFICIENT, "missing-structural-anchor")
        }
        return comparison(
            historical,
            SAME_ORDER,
            *buildList {
                if (exactMerchant) add("same-merchant") else add("merchant-ocr-compatible")
                if (sameAddress) add("same-address")
                if (sameCount) add("same-item-count")
                if (sameProductContent) add("same-product-content")
                add("time-compatible")
            }.toTypedArray()
        )
    }

    private fun reviewSuggestion(
        rawText: String,
        capturedAt: Long,
        pageEvidence: ScreenshotOrderPageEvidence,
        merchantEvidence: ScreenshotFieldContribution.Merchant?,
        amountEvidence: ScreenshotFieldContribution.SettlementAmount?,
        merchantCandidates: List<String>,
        amountCandidates: List<String>,
        merchantConflict: Boolean,
        amountConflict: Boolean,
        extractionDefect: Boolean,
        resolvedPlatform: ScreenshotPlatform?
    ): CaptureReviewSuggestion {
        val issues = buildList {
            if (merchantConflict) add(
                CaptureReviewIssue(
                    CaptureReviewIssueCode.MERCHANT_CONFLICT,
                    "识别到多个商户，无法确认实际收款方",
                    merchantCandidates.ifEmpty {
                        merchantEvidence?.snippets.orEmpty().ifEmpty { pageEvidence.merchantCandidateEvidence }
                    }
                )
            ) else if (merchantEvidence == null) {
                add(CaptureReviewIssue(CaptureReviewIssueCode.MISSING_MERCHANT, "未能确认商户"))
            }
            if (amountConflict) add(
                CaptureReviewIssue(
                    CaptureReviewIssueCode.AMOUNT_CONFLICT,
                    "识别到多个结算金额，无法确认哪个是实付款",
                    amountCandidates.ifEmpty {
                        amountEvidence?.snippets.orEmpty().ifEmpty { pageEvidence.settlementCandidateEvidence }
                    }
                )
            ) else if (amountEvidence == null) {
                add(CaptureReviewIssue(CaptureReviewIssueCode.MISSING_AMOUNT, "未能确认结算金额"))
            }
            if (extractionDefect) add(
                CaptureReviewIssue(CaptureReviewIssueCode.EXTRACTION_DEFECT, "订单字段在识别过程中丢失")
            )
        }
        return CaptureReviewSuggestion(
            draft = CaptureReviewDraft(
                amount = amountEvidence?.value,
                merchant = merchantEvidence?.value,
                timestamp = pageEvidence.timestamp.epochMillis.takeIf { it > 0L } ?: capturedAt,
                sourceType = resolvedPlatform?.sourceType ?: pageEvidence.platform?.value?.sourceType ?: SourceType.IMAGE,
                rawText = rawText
            ),
            issues = issues
        )
    }

    private fun comparison(
        historical: HistoricalOrderFacts,
        result: String,
        vararg reasons: String
    ) = ScreenshotHistoryComparison(historical.evidenceId, result, reasons.toList())

    private fun merchantSimilarity(left: String, right: String): Double {
        if (left.isBlank() || right.isBlank()) return 0.0
        val longest = maxOf(left.length, right.length)
        return 1.0 - merchantEditDistance(left, right).toDouble() / longest
    }

    private fun merchantEditDistance(left: String, right: String): Int {
        if (left.isBlank() || right.isBlank()) return maxOf(left.length, right.length)
        val row = IntArray(right.length + 1) { it }
        left.forEachIndexed { leftIndex, leftChar ->
            var diagonal = row[0]
            row[0] = leftIndex + 1
            right.forEachIndexed { rightIndex, rightChar ->
                val above = row[rightIndex + 1]
                row[rightIndex + 1] = minOf(
                    row[rightIndex + 1] + 1,
                    row[rightIndex] + 1,
                    diagonal + if (leftChar == rightChar) 0 else 1
                )
                diagonal = above
            }
        }
        return row.last()
    }

    private fun String.hasDirectOrderMerchantAndAmount(): Boolean =
        normalizeOrderLabels().contains("商品费") &&
            Regex("(?:实付款|合计|台计|支付金额|付款金额|交易金额).{0,8}[¥￥Yy]?\\s*\\d+(?:[.．,，]\\d{1,2})")
                .containsMatchIn(this) &&
            lines().any { line -> line.contains('>') || line.contains('〉') || line.contains('＞') }

    private fun String.hasExplicitMerchantAndAmountLabels(): Boolean =
        Regex("(?:收款方|商家|商户)\\s*[:：]\\s*[^\\n]{2,48}").containsMatchIn(this) &&
            Regex("(?:实付|支付金额|付款金额|交易金额)\\s*[:：]?\\s*[¥￥]?\\s*\\d+(?:[.．,，]\\d{1,2})")
                .containsMatchIn(this)

    private fun String.hasLedgerRowStructure(): Boolean =
        Regex(
            "(?m)^[O0]?\\d{1,2}/[O0]?\\d{1,2}\\s+\\d{1,2}:\\d{2}.*" +
                "[-−–—]\\s*(?:[¥￥Y])?\\s*\\d+(?:[.．,，]\\d{1,2})\\s*$"
        ).containsMatchIn(this)

    private fun String.hasFoodDeliveryFulfillmentCue(sourceType: SourceType): Boolean {
        if (sourceType !in setOf(SourceType.MEITUAN_MONTHLY_PAY, SourceType.TAOBAO)) return false
        val normalized = replace(" ", "")
        return listOf(
            "外卖", "蜂鸟", "商家正在备餐", "商家正在备货", "骑手", "配送中",
            "已送达", "准时达", "预计送达", "送达时间"
        ).any(normalized::contains)
    }

    /** Compatibility parsing may corroborate a field, but it cannot invent a merchant field. */
    private fun String.hasMerchantFieldShape(merchant: String): Boolean {
        val normalizedMerchant = MerchantNormalizer.normalize(merchant)
        if (normalizedMerchant.isBlank()) return false
        val headerPattern = Regex("(?m)^\\s*(?:[<←]\\s*)?([^>＞〉|｜]{2,64})[>＞〉]")
        val labelPattern = Regex("(?m)^\\s*(?:商家|收款方|商户)\\s*[:：]\\s*([^\\n|｜]{2,64})")
        return (headerPattern.findAll(this) + labelPattern.findAll(this)).any { match ->
            val candidate = match.groupValues.getOrNull(1).orEmpty()
            val normalizedCandidate = MerchantNormalizer.normalize(candidate)
            normalizedCandidate == normalizedMerchant ||
                normalizedCandidate.contains(normalizedMerchant) ||
                normalizedMerchant.contains(normalizedCandidate)
        }
    }

    private fun com.nanzhufeng.expensecapture.domain.model.CategoryChoice?.isMealDeliveryDefault(): Boolean =
        this != null && l1 == L1Category.FOOD && l2 in setOf("早餐", "正餐", "外卖聚餐")

    /** 只看订单、账单、支付或行程的直接字段，不把配送/完成等状态当作交易门槛。 */
    private fun String.hasTransactionStructure(): Boolean {
        if (ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(this)) return true
        val roles = ScreenshotTransactionRoleClassifier.classify(this)
        val corroboratedOrder = roles.has(ScreenshotTransactionRole.ORDER_IDENTITY) &&
            listOf(
                ScreenshotTransactionRole.MERCHANT,
                ScreenshotTransactionRole.SETTLEMENT,
                ScreenshotTransactionRole.PAYMENT_METHOD,
                ScreenshotTransactionRole.PRODUCT,
                ScreenshotTransactionRole.FULFILLMENT
            ).count(roles::has) >= 2
        return corroboratedOrder || Regex(
            "(?:订单信息|商品费用|账单详情|商[户戶]全称|收款方\\s*[:：]?|支付金额|付款金额|交易金额|" +
                "订单(?:号|号码)|交易单号|支付时间|付款时间|行程详情|费用明细|收货地址|配送地址)"
        ).containsMatchIn(normalizeOrderLabels())
    }

    private fun String.normalizeOrderLabels(): String = replace('費', '费').replace("费费用", "费用")

    private const val AMOUNT_TOLERANCE = 0.01
    private const val ORDER_EVIDENCE_WINDOW_MS = 60 * 60 * 1000L
    private const val STRONG_CONTENT_EVIDENCE_WINDOW_MS = 24 * 60 * 60 * 1000L
    private const val MIN_MATCHING_PRODUCT_SIGNATURES = 2
    private const val MIN_MERCHANT_SIMILARITY = 0.6
    private const val MAX_MERCHANT_OCR_EDIT_DISTANCE = 1
    /** 通用订单词只能作为平台提示；只有直接标识或平台专属的相互印证组合可进入最终来源。 */
    private const val MIN_FINAL_PLATFORM_CONFIDENCE = 8
    private const val SAME_ORDER = "SAME_ORDER"
    private const val DISTINCT_ORDER = "DISTINCT_ORDER"
    private const val INSUFFICIENT = "INSUFFICIENT"
}
