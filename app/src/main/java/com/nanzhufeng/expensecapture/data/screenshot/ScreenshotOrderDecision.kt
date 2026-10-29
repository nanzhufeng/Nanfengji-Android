package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.CategorySemanticCatalog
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
) {
    // Immutable, per-capture facts: reuse parsing across learning's two decision passes.
    val decodedSummary by lazy { ScreenshotAnalysisSummaryCodec.decode(analysisSummary) }
    val orderIdentity by lazy { ScreenshotOrderEvidence.from(rawText, parsedAmount) }
    val orderId: String? get() = decodedSummary?.resolvedFacts?.orderId ?: orderIdentity?.orderId
}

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
    val historicalOrders: List<HistoricalOrderFacts>,
    val aiCandidate: ScreenshotAiFieldCandidate? = null,
    val categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults(),
    /** 由本地个人记忆预先解析，仍必须进入唯一分类核心裁决。 */
    val personalPreference: CategoryChoice? = null,
    val modelRequired: Boolean = false,
    val modelFailureReason: String? = null,
    val personalEventType: EventType? = null,
    val personalFields: com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference = com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference()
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
        "model-required" in trace.rejectedEvidence -> reviewSuggestion?.issues?.firstOrNull()?.message ?: "模型识别未完成，已保留待处理"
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
        val result = decideFields(input)
        val finalRemark = input.personalFields.remark
            ?: LedgerRemarkComposer.compose(input.aiCandidate?.ledgerRemark).takeIf(String::isNotBlank)
            ?: return result
        // One final remark accompanies one model transaction, never a local multi-row parse.
        if (result.eventDecisions.size > 1 || result.overallAction == ScreenshotLedgerAction.NOT_TRANSACTION) return result
        return result.copy(
            eventDecisions = result.eventDecisions.map { it.copy(event = it.event.copy(userRemark = finalRemark)) },
            reviewSuggestion = result.reviewSuggestion?.let { it.copy(draft = it.draft.copy(userRemark = finalRemark)) }
        )
    }

    private fun decideFields(input: ScreenshotOrderDecisionInput): ScreenshotOrderDecisionResult {
        // 模型的字段是结构化补充，不得再伪装成一页 OCR 文本回灌页面解析器。否则模型的
        // “商户/实付/分类”标签会反过来污染旧正则与页面角色判断，造成多商家、错金额和错平台。
        val localCandidates = input.candidates.filterNot { candidate ->
            candidate.origin.recognizerKind == OcrRecognizerKind.AI &&
                candidate.origin.preprocessKind == OcrPreprocessKind.AI_STRUCTURED
        }
        val rawText = localCandidates
            .flatMap(OcrTextCandidate::textVariants)
            .joinToString("\n")
            .trim()
        if (input.modelRequired) return decideModel(input, rawText)
        val unvalidatedAiFields = input.aiCandidate
            ?.toAiStructuredFields(input.capturedAt, input.categoryCatalog)
            ?: input.candidates.aiStructuredFields(input.capturedAt, input.categoryCatalog)
        val aiFields = unvalidatedAiFields.copy(
            ledgerNote = LedgerRemarkComposer.groundedInEvidence(unvalidatedAiFields.ledgerNote, rawText)
        )
        val pageEvidence = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = localCandidates,
            capturedAt = input.capturedAt
        )
        val rideOrderEvidence = ScreenshotRideOrderEvidenceExtractor.extract(rawText, input.capturedAt)
        val compatibilityEvents = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = localCandidates,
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
                            event.sourceType in setOf(SourceType.IMAGE, SourceType.ONE_SHOT_CAPTURE) || event.sourceType == platformSource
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
            // 模型与本地 OCR 是并列输入，必须无条件加入融合层。此前错误地把它放在
            // “非行程页”分支中，任何命中行程提取器的页面都会丢失模型结果。
            aiFields.merchant?.let { merchant ->
                add(ScreenshotFieldContribution.Merchant(merchant, ScreenshotContributionSource.MODEL, 20, listOf(merchant)))
            }
            aiFields.amount?.let { amount ->
                add(ScreenshotFieldContribution.SettlementAmount(amount, ScreenshotContributionSource.MODEL, 20, listOf(amount.toString())))
            }
            aiFields.transactionTimestamp?.let { timestamp ->
                add(
                    ScreenshotFieldContribution.Timestamp(
                        timestamp.epochMillis,
                        timestamp.source,
                        ScreenshotContributionSource.MODEL,
                        20,
                        emptyList()
                    )
                )
            }
            aiFields.platform?.let { platform ->
                add(ScreenshotFieldContribution.Platform(platform, ScreenshotContributionSource.MODEL, 20, listOf(platform.name)))
            }
            // 模型备注属于模型层补充，不能伪装成本地商品证据。否则备注语义会先于
            // 模型明确分类被裁决，造成“模型调用成功但分类字段没有生效”。备注与模型
            // 分类的关系由下方 AutomaticCategoryDecisionCore 在同一证据层统一比较。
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
            return decideCompatibilityEvents(
                rawText,
                compatibilityEvents,
                input.historicalOrders,
                input.categoryCatalog
            )
        }
        // 完整模型草稿不是把模型伪装成 OCR 再与广告、优惠、收款方逐行投票。
        // 当模型已经从整页返回唯一商户和实付时，它就是可编辑自动入账草稿的主字段；
        // 本地 OCR 的冲突仅保留在审计信息中，不能再一票把模型结果打回待核对。
        val completeModelDraft = aiFields.merchant != null && aiFields.amount != null
        val merchantResolution = if (completeModelDraft) {
            contributions.modelMerchantResolution(aiFields.merchant)
        } else {
            contributions.resolveMerchant()
        }
        val amountResolution = if (completeModelDraft) {
            contributions.modelAmountResolution(aiFields.amount)
        } else {
            contributions.resolveAmount()
        }
        val platform = contributions.resolvePlatform()
        val merchantEvidence = merchantResolution.value
        val amountEvidence = amountResolution.value
        val merchant = merchantEvidence?.value
        val amount = amountEvidence?.value
        val modelSupplement = aiFields.toSupplement()
        val hasModelIdentityFields = aiFields.merchant != null || aiFields.amount != null
        val exactLinkedHistoricalOrderIdMatch = ScreenshotOrderEvidence.from(rawText, amount)
            ?.orderId
            ?.let { currentOrderId ->
                input.historicalOrders.firstOrNull { historical ->
                    historical.linkedExpenseId != null &&
                    historical.orderIdentity?.orderId == currentOrderId
                }
            }
        if (pageEvidence.merchantConflict && !hasModelIdentityFields && exactLinkedHistoricalOrderIdMatch == null) {
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = null,
                eventDecisions = emptyList(),
                overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                reasonCode = ScreenshotDecisionReason.FIELD_CONFLICT,
                trace = ScreenshotDecisionTrace(rejectedEvidence = listOf("merchant-conflict")),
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
                    merchantConflict = true,
                    amountConflict = false,
                    extractionDefect = false,
                    resolvedPlatform = platform,
                    ledgerNote = modelSupplement.ledgerNote
                )
            )
        }
        if (merchant == null || amount == null) {
            if (!rawText.hasTransactionStructure() && !hasModelIdentityFields) {
                return ScreenshotOrderDecisionResult(
                    rawText = rawText,
                    facts = null,
                    eventDecisions = emptyList(),
                    overallAction = ScreenshotLedgerAction.NOT_TRANSACTION,
                    reasonCode = ScreenshotDecisionReason.NOT_TRANSACTION,
                    trace = ScreenshotDecisionTrace(rejectedEvidence = listOf("no-direct-transaction-fields"))
                )
            }
            val merchantConflict = merchantResolution.conflict || (!hasModelIdentityFields && pageEvidence.merchantConflict)
            val amountConflict = amountResolution.conflict || (!hasModelIdentityFields && pageEvidence.settlementAmountConflict)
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
                        resolvedPlatform = platform,
                        ledgerNote = modelSupplement.ledgerNote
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
                    resolvedPlatform = platform,
                    ledgerNote = modelSupplement.ledgerNote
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
        val paymentDetailProductHints = contributions.filterIsInstance<ScreenshotFieldContribution.ProductHint>()
            .filter { it.source == ScreenshotContributionSource.PAYMENT_DETAIL }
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
        val categoryProductTexts = buildList {
            addAll(productHints)
        }.distinct()
        val modelRemarkCategory = modelSupplement.ledgerNote
            .takeIf(String::isNotBlank)
            ?.let { remark -> CategorySemanticCatalog.evidenceFor("", listOf(remark)) }
            ?.map { evidence -> evidence.choice }
            ?.distinct()
            ?.singleOrNull()
        val inferredCategoryDecision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = merchant,
                productTexts = categoryProductTexts,
                sourceType = sourceType,
                modelSuggestion = modelSupplement.category
                    ?.takeUnless { choice -> choice.l1 == L1Category.OTHER_ABNORMAL },
                modelSemanticSuggestion = modelRemarkCategory,
                isFoodDeliveryOrder = rawText.hasFoodDeliveryFulfillmentCue(sourceType) &&
                    (hasMealDeliverySemantics || rawText.contains("餐具") || rawText.contains("备餐")),
                primaryCategory = compatibilityCategory?.l1?.label.orEmpty(),
                secondaryCategory = compatibilityCategory?.l2.orEmpty(),
                amount = amount,
                categoryCatalog = input.categoryCatalog,
                personalPreference = input.personalPreference
            )
        )
        val categoryDecision = if (
            eventType == EventType.TRANSFER && inferredCategoryDecision is AutomaticCategoryDecision.ReviewRequired
        ) {
            // 非消费转账允许用“其他消费”作为数据库兼容占位；一旦页面存在 Apple Gift Card
            // 等具体语义，则必须保留实际分类，不能被转账分支无条件覆盖。
            AutomaticCategoryDecision.Resolved(
                com.nanzhufeng.expensecapture.domain.model.CategoryChoice(
                    L1Category.OTHER_ABNORMAL,
                    "其他消费"
                ),
                emptyList()
            )
        } else {
            inferredCategoryDecision
        }
        if (categoryDecision is AutomaticCategoryDecision.ReviewRequired) {
            val hasConflictingCandidates = categoryDecision.candidates.isNotEmpty()
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = facts,
                eventDecisions = emptyList(),
                overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                reasonCode = if (hasConflictingCandidates) {
                    ScreenshotDecisionReason.FIELD_CONFLICT
                } else {
                    ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE
                },
                trace = ScreenshotDecisionTrace(
                    acceptedEvidence = merchantEvidence.snippets + amountEvidence.snippets,
                    rejectedEvidence = listOf(
                        if (hasConflictingCandidates) "category-conflict" else "category-missing"
                    )
                ),
                reviewSuggestion = CaptureReviewSuggestion(
                    draft = CaptureReviewDraft(
                        amount = amount,
                        merchant = merchant,
                        timestamp = facts.transactionTimestamp,
                        sourceType = sourceType,
                        region = region,
                        eventType = eventType,
                        ledgerNote = modelSupplement.ledgerNote
                            .ifBlank { LedgerRemarkComposer.fromStructuredProductHints(paymentDetailProductHints) }
                            .ifBlank { rawText.toCaptureLedgerNote() },
                        rawText = rawText
                    ),
                    issues = listOf(
                        CaptureReviewIssue(
                            CaptureReviewIssueCode.CATEGORY_CONFLICT,
                            if (hasConflictingCandidates) {
                                "商品分类证据不一致，请确认消费分类"
                            } else {
                                "尚未识别出具体消费分类，请选择后录入"
                            },
                            categoryDecision.candidates.map { it.l2 }
                        )
                    )
                )
            )
        }
        val category = (categoryDecision as AutomaticCategoryDecision.Resolved).choice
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
            ledgerNote = modelSupplement.ledgerNote
                .ifBlank { LedgerRemarkComposer.fromStructuredProductHints(paymentDetailProductHints) }
                .ifBlank { rawText.toCaptureLedgerNote() }
        )

        val comparisons = mutableListOf<ScreenshotHistoryComparison>()
        val primaryDecision = decideEvent(event, facts, input.historicalOrders, comparisons)
        val splitResult = splitMeituanCouponPackageEvents(rawText, event, input.categoryCatalog)
        if (splitResult is CouponPackageSplitResult.CategoryReviewRequired) {
            return ScreenshotOrderDecisionResult(
                rawText = rawText,
                facts = facts,
                eventDecisions = emptyList(),
                overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                reasonCode = ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE,
                trace = ScreenshotDecisionTrace(
                    acceptedEvidence = merchantEvidence.snippets + amountEvidence.snippets,
                    rejectedEvidence = listOf("coupon-category-missing")
                ),
                reviewSuggestion = CaptureReviewSuggestion(
                    draft = CaptureReviewDraft(
                        amount = event.amount,
                        merchant = event.merchant,
                        timestamp = event.timestamp,
                        sourceType = event.sourceType,
                        region = event.region,
                        eventType = event.eventType,
                        ledgerNote = event.ledgerNote,
                        rawText = rawText
                    ),
                    issues = listOf(
                        CaptureReviewIssue(
                            CaptureReviewIssueCode.CATEGORY_CONFLICT,
                            "神券包附加交易没有可用分类，请选择后录入",
                            splitResult.candidates.map { it.l2 }
                        )
                    )
                )
            )
        }
        val splitEvents = (splitResult as? CouponPackageSplitResult.Resolved)?.events
        val eventDecisions = when {
            pageEvidence.merchantConflict && !hasModelIdentityFields && exactLinkedHistoricalOrderIdMatch != null -> {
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

    /** 模型负责交易字段；本地只做字段合法性校验与订单去重。 */
    private fun decideModel(input: ScreenshotOrderDecisionInput, rawText: String): ScreenshotOrderDecisionResult {
        val candidate = input.aiCandidate
        if (candidate?.eventType == "NOT_TRANSACTION") return ScreenshotOrderDecisionResult(
            rawText, null, emptyList(), ScreenshotLedgerAction.NOT_TRANSACTION,
            ScreenshotDecisionReason.NOT_TRANSACTION, ScreenshotDecisionTrace(acceptedEvidence = listOf("model-not-transaction"))
        )
        val fields = candidate?.toAiStructuredFields(input.capturedAt, input.categoryCatalog)
        val merchant = fields?.merchant.orEmpty()
        val amount = fields?.amount
        val modelCategory = input.categoryCatalog.canonicalAutomaticChoice(fields?.category)
        // 用户已经修正并沉淀的分类规则高于模型本次猜测；模型只负责提供原图中的交易事实。
        val semanticCategory = candidate?.let { model ->
            val evidence = CategorySemanticCatalog.evidenceFor(merchant, listOfNotNull(model.productName, model.ledgerRemark), includeIndustryFallback = true)
            val productEvidence = evidence.filter { it.kind == com.nanzhufeng.expensecapture.domain.model.CategoryEvidenceKind.PRODUCT }
            productEvidence.ifEmpty { evidence }
                .mapNotNull { input.categoryCatalog.canonicalAutomaticChoice(it.choice) }
                .distinct().singleOrNull()
        }
        val specificCategory = input.categoryCatalog.canonicalAutomaticChoice(input.personalPreference) ?: modelCategory ?: semanticCategory
        val eventType = input.personalEventType?.takeUnless { it == EventType.ABNORMAL } ?: candidate?.eventType?.let { value ->
            EventType.entries.firstOrNull { it.name == value && it != EventType.ABNORMAL }
        }
        // Explicit user policy: known transactions may be recorded before their category is known.
        // Keep this fallback in the final decision owner, after learned/model/semantic categories.
        // It cannot fill money, direction, content, remark or a missing/invalid transaction time,
        // and must resolve the actual enabled Other category (including a user rename).
        val unclassifiedCategory = if (specificCategory == null && candidate != null &&
            fields?.transactionTimestamp != null &&
            com.nanzhufeng.expensecapture.data.ai.ScreenshotAiCandidateUsefulness.missingFields(
                candidate.copy(eventType = eventType?.name), input.categoryCatalog) == listOf("分类")) {
            input.categoryCatalog.canonicalChoice(CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费"))
        } else null
        val category = specificCategory ?: unclassifiedCategory
        // 回退调用的历史错误只说明当时不完整；个人偏好补齐分类后，按最终字段重新判定。
        // 仍要求金额、收支方向和可用模型交易内容，不用本地猜测补造交易事实。
        val unresolvedModelFailure = unclassifiedCategory == null && !input.modelFailureReason.isNullOrBlank() &&
            (candidate == null || !com.nanzhufeng.expensecapture.data.ai.ScreenshotAiCandidateUsefulness.isComplete(
                candidate.copy(categoryHint = category?.let { "${it.l1.label}/${it.l2}" }, eventType = eventType?.name),
                input.categoryCatalog
            ))
        val hasTransactionContent = merchant.isNotBlank() || !candidate?.productName.isNullOrBlank() ||
            !candidate?.ledgerRemark.isNullOrBlank()
        if (amount == null || category == null || eventType == null || !hasTransactionContent ||
            (!candidate?.transactionTimeText.isNullOrBlank() && fields?.transactionTimestamp == null) ||
            unresolvedModelFailure) {
            return ScreenshotOrderDecisionResult(
                rawText, null, emptyList(), ScreenshotLedgerAction.REVIEW_REQUIRED,
                ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE,
                ScreenshotDecisionTrace(rejectedEvidence = listOf("model-required")),
                CaptureReviewSuggestion(
                    CaptureReviewDraft(rawText = rawText, merchant = merchant, amount = amount,
                        l1Category = category?.l1, l2Category = category?.l2,
                        ledgerNote = fields?.ledgerNote.orEmpty(),
                        userRemark = candidate?.ledgerRemark?.let(LedgerRemarkComposer::compose)?.takeIf(String::isNotBlank),
                        timestamp = fields?.transactionTimestamp?.epochMillis ?: input.capturedAt,
                        sourceType = fields?.platform?.sourceType ?: SourceType.IMAGE,
                        eventType = eventType ?: EventType.ABNORMAL),
                    listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE,
                        input.modelFailureReason?.takeIf(String::isNotBlank) ?: "模型未返回完整有效结果，已保留待处理"))
                )
            )
        }
        val identity = ScreenshotOrderEvidence.from(rawText, amount)
        val timestamp = fields.transactionTimestamp
            ?: ScreenshotTransactionTimestamp(input.capturedAt, ScreenshotTransactionTimeSource.CAPTURED_AT)
        val normalized = MerchantNormalizer.normalize(merchant)
        val facts = ResolvedOrderFacts(
            fields.platform, merchant, normalized, amount, candidate?.orderId?.trim()?.takeIf { it.matches(Regex("[A-Za-z0-9-]{8,80}")) } ?: identity?.orderId,
            identity?.deliveryAddress, identity?.itemCount, identity?.journeySignature,
            identity?.productSignatures.orEmpty(), timestamp.epochMillis, timestamp.source, input.capturedAt
        )
        val event = ParsedExpenseEvent(
            amount = amount, merchant = merchant, normalizedMerchant = normalized, rawText = rawText,
            l1Category = category.l1, l2Category = category.l2, region = Region.CN,
            timestamp = facts.transactionTimestamp, sourceType = fields.platform?.sourceType ?: SourceType.IMAGE,
            eventType = eventType, confidence = 0.9, ledgerNote = fields.ledgerNote,
            userRemark = candidate?.ledgerRemark?.let(LedgerRemarkComposer::compose)?.takeIf(String::isNotBlank),
            modelAuthoritative = true,
            merchantAliases = fields.merchantAliases
        ).let(input.personalFields::applyTo)
        val comparisons = mutableListOf<ScreenshotHistoryComparison>()
        val decision = decideEvent(event, facts, input.historicalOrders, comparisons)
        return ScreenshotOrderDecisionResult(rawText, facts, listOf(decision), decision.ledgerAction,
            ScreenshotDecisionReason.READY,
            ScreenshotDecisionTrace(
                acceptedEvidence = listOfNotNull(
                    "model-authoritative",
                    "unclassified-category".takeIf { unclassifiedCategory != null },
                    "personal-category-learning".takeIf { input.categoryCatalog.canonicalAutomaticChoice(input.personalPreference) != null }
                ),
                historyComparisons = comparisons
            ))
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
                (facts.timeSource == ScreenshotTransactionTimeSource.ORDER_TIME ||
                    (facts.timeSource == ScreenshotTransactionTimeSource.ORDER_DATE &&
                        duplicate.decodedSummary?.timeSource == ScreenshotTransactionTimeSource.CAPTURED_AT.name &&
                        facts.orderId != null && facts.orderId == duplicate.orderId)) &&
                duplicate.parsedAmount?.let { abs(it - facts.settlementAmount) <= AMOUNT_TOLERANCE } == true &&
                duplicate.parsedMerchant?.let(MerchantNormalizer::normalize) == facts.normalizedMerchant,
            provenDistinctOrder = duplicate == null && comparisons.none { it.result == INSUFFICIENT }
        )
    }

    private fun decideCompatibilityEvents(
        rawText: String,
        compatibilityEvents: List<ParsedExpenseEvent>,
        history: List<HistoricalOrderFacts>,
        categoryCatalog: CategoryRuntimeCatalog
    ): ScreenshotOrderDecisionResult {
        val classified = compatibilityEvents.map { sourceEvent ->
            sourceEvent to AutomaticCategoryDecisionCore.decide(
                AutomaticCategoryDecisionInput(
                    merchant = sourceEvent.merchant,
                    productTexts = listOf(sourceEvent.rawText),
                    sourceType = sourceEvent.sourceType,
                    primaryCategory = sourceEvent.l1Category.label,
                    secondaryCategory = sourceEvent.l2Category,
                    amount = sourceEvent.amount,
                    categoryCatalog = categoryCatalog
                )
            )
        }
        classified.firstOrNull { (_, decision) -> decision is AutomaticCategoryDecision.ReviewRequired }
            ?.let { (sourceEvent, decision) ->
                decision as AutomaticCategoryDecision.ReviewRequired
                return ScreenshotOrderDecisionResult(
                    rawText = rawText,
                    facts = null,
                    eventDecisions = emptyList(),
                    overallAction = ScreenshotLedgerAction.REVIEW_REQUIRED,
                    reasonCode = if (decision.candidates.isEmpty()) {
                        ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE
                    } else {
                        ScreenshotDecisionReason.FIELD_CONFLICT
                    },
                    trace = ScreenshotDecisionTrace(rejectedEvidence = listOf("compatibility-category")),
                    reviewSuggestion = CaptureReviewSuggestion(
                        draft = CaptureReviewDraft(
                            amount = sourceEvent.amount,
                            merchant = sourceEvent.merchant,
                            timestamp = sourceEvent.timestamp,
                            sourceType = sourceEvent.sourceType,
                            region = sourceEvent.region,
                            eventType = sourceEvent.eventType,
                            ledgerNote = sourceEvent.ledgerNote,
                            rawText = rawText
                        ),
                        issues = listOf(
                            CaptureReviewIssue(
                                CaptureReviewIssueCode.CATEGORY_CONFLICT,
                                "尚未识别出具体消费分类，请选择后录入",
                                decision.candidates.map { it.l2 }
                            )
                        )
                    )
                )
            }
        val rebuilt = classified.map { (sourceEvent, decision) ->
            val category = (decision as AutomaticCategoryDecision.Resolved).choice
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
            val summary = historical.decodedSummary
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
        historical.decodedSummary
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
        if (values.none { it.source == ScreenshotContributionSource.MODEL }) {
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
        return values.resolveByConsensus(
            keyOf = { MerchantNormalizer.normalize(it.value) },
            candidateOf = { it }
        )
    }

    private fun List<ScreenshotFieldContribution>.modelMerchantResolution(
        merchant: String?
    ): FieldResolution<ScreenshotFieldContribution.Merchant> {
        val model = filterIsInstance<ScreenshotFieldContribution.Merchant>()
            .firstOrNull { it.source == ScreenshotContributionSource.MODEL && it.value == merchant }
            ?: return FieldResolution(null, conflict = false)
        val candidates = filterIsInstance<ScreenshotFieldContribution.Merchant>()
            .filter { ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(it.value) }
        return FieldResolution(value = model, conflict = false, candidates = candidates)
    }

    private fun List<ScreenshotFieldContribution>.resolveAmount(): FieldResolution<ScreenshotFieldContribution.SettlementAmount> {
        val values = filterIsInstance<ScreenshotFieldContribution.SettlementAmount>()
        if (values.isEmpty()) return FieldResolution(null, conflict = false)
        if (values.none { it.source == ScreenshotContributionSource.MODEL }) {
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
        return values.resolveByConsensus(
            keyOf = { kotlin.math.round(it.value * 100).toLong() },
            candidateOf = { it }
        )
    }

    private fun List<ScreenshotFieldContribution>.modelAmountResolution(
        amount: Double?
    ): FieldResolution<ScreenshotFieldContribution.SettlementAmount> {
        val model = filterIsInstance<ScreenshotFieldContribution.SettlementAmount>()
            .firstOrNull { contribution ->
                contribution.source == ScreenshotContributionSource.MODEL &&
                    amount != null && abs(contribution.value - amount) <= AMOUNT_TOLERANCE
            }
            ?: return FieldResolution(null, conflict = false)
        return FieldResolution(
            value = model,
            conflict = false,
            candidates = filterIsInstance<ScreenshotFieldContribution.SettlementAmount>()
        )
    }

    private fun List<ScreenshotFieldContribution>.resolvePlatform(): ScreenshotPlatform? {
        val values = filterIsInstance<ScreenshotFieldContribution.Platform>()
        if (values.isEmpty()) return null
        val groups = values.groupBy(ScreenshotFieldContribution.Platform::value)
        val ranked = groups.entries.sortedWith(
            compareByDescending<Map.Entry<ScreenshotPlatform, List<ScreenshotFieldContribution.Platform>>> { entry ->
                entry.value.map(ScreenshotFieldContribution.Platform::source).distinct().size
            }.thenByDescending { entry -> entry.value.size }
        )
        val winner = ranked.firstOrNull() ?: return null
        val runnerUp = ranked.getOrNull(1)
        return winner.key.takeIf { candidate ->
            runnerUp == null ||
                winner.value.map(ScreenshotFieldContribution.Platform::source).distinct().size >
                runnerUp.value.map(ScreenshotFieldContribution.Platform::source).distinct().size ||
                winner.value.size > runnerUp.value.size
        }
    }

    /**
     * 不存在“页面 OCR 一票否决模型”或“模型一票否决页面 OCR”：每个独立解析器贡献一票。
     * 同一个值得到更多独立来源支持时才自动收敛；并列才是真实待核对。
     */
    private fun <T, K> List<T>.resolveByConsensus(
        keyOf: (T) -> K,
        candidateOf: (T) -> ScreenshotFieldContribution
    ): FieldResolution<T> {
        val groups = groupBy(keyOf).filterKeys { key -> key.toString().isNotBlank() }
        val ranked = groups.entries.sortedWith(
            compareByDescending<Map.Entry<K, List<T>>> { entry ->
                entry.value.map { candidateOf(it).source }.distinct().size
            }.thenByDescending { entry -> entry.value.size }
        )
        val winner = ranked.firstOrNull() ?: return FieldResolution(null, conflict = false)
        val runnerUp = ranked.getOrNull(1)
        val winnerSources = winner.value.map { candidateOf(it).source }.distinct().size
        val runnerSources = runnerUp?.value?.map { candidateOf(it).source }?.distinct()?.size ?: 0
        val winnerCount = winner.value.size
        val runnerCount = runnerUp?.value?.size ?: 0
        val wins = runnerUp == null || winnerSources > runnerSources || winnerCount > runnerCount
        return FieldResolution(
            value = winner.value.first().takeIf { wins },
            conflict = !wins,
            candidates = ranked.map { entry -> entry.value.first() }
        )
    }

    private sealed interface CouponPackageSplitResult {
        data class Resolved(val events: List<ParsedExpenseEvent>) : CouponPackageSplitResult
        data class CategoryReviewRequired(
            val candidates: List<com.nanzhufeng.expensecapture.domain.model.CategoryChoice>
        ) : CouponPackageSplitResult
    }

    private fun splitMeituanCouponPackageEvents(
        rawText: String,
        primaryEvent: ParsedExpenseEvent,
        categoryCatalog: CategoryRuntimeCatalog
    ): CouponPackageSplitResult? {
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
        val couponCategoryDecision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "神券包",
                productTexts = listOf("神券包"),
                sourceType = primaryEvent.sourceType,
                amount = couponAmount,
                categoryCatalog = categoryCatalog
            )
        )
        val couponCategory = when (couponCategoryDecision) {
            is AutomaticCategoryDecision.Resolved -> couponCategoryDecision.choice
            is AutomaticCategoryDecision.ReviewRequired -> return CouponPackageSplitResult.CategoryReviewRequired(
                couponCategoryDecision.candidates
            )
        }
        return CouponPackageSplitResult.Resolved(listOf(
            primaryEvent.copy(amount = primaryAmount),
            primaryEvent.copy(
                amount = couponAmount,
                merchant = "神券包",
                normalizedMerchant = MerchantNormalizer.normalize("神券包"),
                l1Category = couponCategory.l1,
                l2Category = couponCategory.l2,
                confidence = 0.9,
                ledgerNote = ""
            )
        ))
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

    private data class AiStructuredFields(
        val merchant: String? = null,
        val merchantAliases: List<String> = emptyList(),
        val amount: Double? = null,
        val transactionTimestamp: ScreenshotTransactionTimestamp? = null,
        val platform: ScreenshotPlatform? = null,
        val category: com.nanzhufeng.expensecapture.domain.model.CategoryChoice? = null,
        val ledgerNote: String = ""
    ) {
        fun toSupplement(): AiStructuredSupplement = AiStructuredSupplement(category, ledgerNote)
    }

    private data class AiStructuredSupplement(
        val category: com.nanzhufeng.expensecapture.domain.model.CategoryChoice? = null,
        val ledgerNote: String = ""
    )

    private fun ScreenshotAiFieldCandidate.toAiStructuredFields(
        capturedAt: Long,
        categoryCatalog: CategoryRuntimeCatalog
    ): AiStructuredFields =
        AiStructuredFields(
            // 模型字段不再重走 OCR 的页面结构解析，但仍必须通过同一份“非页面操作词”
            // 过滤。否则模型偶然复述“收起 / 查看详情”等控件时，会把操作文案直接写成商户。
            merchant = merchant
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.takeIf(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant),
            merchantAliases = buildList {
                merchant?.trim()?.takeIf(String::isNotBlank)?.let(::add)
                merchantAliases
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .filter(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant)
                    .forEach(::add)
            }.distinctBy(MerchantNormalizer::normalize),
            // 银行/账单页和模型有时会把借记金额输出为负数，但南枫记的事件金额
            // 统一保存为正的绝对值；收入/退款方向仍由页面业务语义决定，不能把符号
            // 当成字段有效性的门槛。
            amount = amount?.let(::abs)?.takeIf { it.isFinite() && it > 0.0 },
            transactionTimestamp = transactionTimeText
                ?.modelTransactionTimestamp(capturedAt, transactionYearVisible),
            platform = platform?.toScreenshotPlatform(),
            category = categoryHint?.let(categoryCatalog::resolveLabel),
            ledgerNote = LedgerRemarkComposer.compose(productName ?: remark)
        )

    private fun List<OcrTextCandidate>.aiStructuredFields(
        capturedAt: Long,
        categoryCatalog: CategoryRuntimeCatalog
    ): AiStructuredFields {
        val lines = asSequence()
            .filter { candidate ->
                candidate.origin.recognizerKind == OcrRecognizerKind.AI &&
                    candidate.origin.preprocessKind == OcrPreprocessKind.AI_STRUCTURED
            }
            .flatMap { candidate -> candidate.textVariants().asSequence() }
            .flatMap { text -> text.lineSequence() }
            .map(String::trim)
            .toList()
        fun valueAfter(label: String): String? = lines.firstNotNullOfOrNull { line ->
            Regex("^${Regex.escape(label)}\\s*[:：]\\s*(.+)$")
                .find(line)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?.takeIf(String::isNotBlank)
        }
        val merchant = valueAfter("商户")
            ?.takeIf(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant)
        val amount = (valueAfter("实付金额") ?: valueAfter("实付"))
            ?.replace("¥", "")
            ?.replace("￥", "")
            ?.replace(",", "")
            ?.toDoubleOrNull()
            ?.let(::abs)
            ?.takeIf { it > 0.0 }
        val transactionTimestamp = valueAfter("交易时间")
            ?.modelTransactionTimestamp(capturedAt)
        val platform = valueAfter("平台")?.toScreenshotPlatform()
        val category = valueAfter("分类建议")?.let(categoryCatalog::resolveLabel)
        val ledgerNote = LedgerRemarkComposer.compose(valueAfter("备注"))
        return AiStructuredFields(
            merchant = merchant,
            amount = amount,
            transactionTimestamp = transactionTimestamp,
            platform = platform,
            category = category,
            ledgerNote = ledgerNote
        )
    }

    private fun String.toScreenshotPlatform(): ScreenshotPlatform? {
        val normalized = trim().lowercase()
        return when {
            "支付宝" in normalized || "alipay" in normalized -> ScreenshotPlatform.ALIPAY
            "微信" in normalized || "wechat" in normalized -> ScreenshotPlatform.WECHAT_PAY
            "京东" in normalized || "jd" in normalized -> ScreenshotPlatform.JD
            "淘宝" in normalized || "taobao" in normalized -> ScreenshotPlatform.TAOBAO
            "美团" in normalized || "meituan" in normalized -> ScreenshotPlatform.MEITUAN
            "高德" in normalized || "gaode" in normalized -> ScreenshotPlatform.GAODE
            "拼多多" in normalized || "pinduoduo" in normalized -> ScreenshotPlatform.PINDUODUO
            "滴滴" in normalized || "didi" in normalized -> ScreenshotPlatform.DIDI
            "银行卡" in normalized || "bank" in normalized -> ScreenshotPlatform.BANK_CARD
            else -> null
        }
    }

    private fun Double.roundToCents(): Double = (this * 100.0).roundToLong() / 100.0

    private fun compare(
        current: ResolvedOrderFacts,
        historical: HistoricalOrderFacts
    ): ScreenshotHistoryComparison {
        val previousIdentity = historical.orderIdentity
        val previousOrderId = historical.orderId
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
        val exactMerchant = previousMerchant.isNotBlank() && current.normalizedMerchant.isNotBlank() && previousMerchant == current.normalizedMerchant
        val hasStructuralAnchor = current.deliveryAddress != null ||
            previousIdentity?.deliveryAddress != null ||
            current.itemCount != null ||
            previousIdentity?.itemCount != null
        val hasMatchingStructuralAnchor = sameAddress || sameCount || sameProductContent
        val merchantCompatible = exactMerchant || (
            hasMatchingStructuralAnchor && previousMerchant.isNotBlank() && current.normalizedMerchant.isNotBlank() && (
                merchantSimilarity(current.normalizedMerchant, previousMerchant) >= MIN_MERCHANT_SIMILARITY ||
                    merchantEditDistance(current.normalizedMerchant, previousMerchant) <= MAX_MERCHANT_OCR_EDIT_DISTANCE
                )
            )
        if (!merchantCompatible) {
            return if (previousMerchant.isBlank() || current.normalizedMerchant.isBlank()) comparison(historical, INSUFFICIENT, "missing-subject")
            else comparison(historical, DISTINCT_ORDER, "different-merchant")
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
        resolvedPlatform: ScreenshotPlatform?,
        ledgerNote: String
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
                ledgerNote = ledgerNote,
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
        this != null && l1 == L1Category.FOOD && CategoryCatalog.canonicalL2Name(l1, l2) in setOf("早中晚餐", "外卖")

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
