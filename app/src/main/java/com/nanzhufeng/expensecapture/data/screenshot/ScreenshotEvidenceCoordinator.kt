package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlin.math.abs
import kotlinx.coroutines.ensureActive

interface ScreenshotCapturePersistence {
    suspend fun recordedReceipt(expenseId: Long): CaptureReceipt? = null
    suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long
    suspend fun findEvidenceByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? = null
    suspend fun findEvidenceById(id: Long): ScreenshotEvidenceEntity? = null
    suspend fun pendingWindowCaptures(): List<ScreenshotEvidenceEntity> = emptyList()
    suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity)
    suspend fun saveParsedEvent(
        event: ParsedExpenseEvent,
        provenDistinctOrder: Boolean = false,
        hasExplicitOrderTime: Boolean = false
    ): NotificationLedgerWriteResult
    suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> = emptyList()
    suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> = emptyList()
    suspend fun listAutomaticLedgerCandidates(): List<ScreenshotEvidenceEntity> = emptyList()
    suspend fun repairLinkedAutomaticExpense(
        evidence: ScreenshotEvidenceEntity,
        event: ParsedExpenseEvent
    ): Boolean = false
    suspend fun reconcileLinkedAutomaticCategory(
        evidence: ScreenshotEvidenceEntity,
        category: CategoryChoice
    ): Boolean = false
}

data class CaptureReceipt(val expenseId: Long, val amount: Double, val currencyCode: String,
    val merchant: String, val category: String, val timestamp: Long)

data class ScreenshotCaptureFeedback(
    val decision: ScreenshotCaptureDecision,
    val userFacingReason: String,
    val reviewTaskKey: String? = null,
    /** 仅审计分类由模型还是本地修正学习确定；不包含商户、商品或分类内容。 */
    val categoryDecisionOrigin: String = "NOT_AVAILABLE",
    val receipt: CaptureReceipt? = null
)

/** 不含订单内容的运行诊断；仅由 Android 入口决定是否写入日志。 */
data class ScreenshotDecisionDiagnostic(
    val captureKey: String,
    val hasAiStructuredFields: Boolean,
    val hasTypedAiCandidate: Boolean,
    val typedAiMerchant: Boolean,
    val typedAiNonZeroAmount: Boolean,
    val resolvedCategory: String?,
    val action: String,
    val reason: String,
    val eventCount: Int
)

data class LearnedCaptureFields(val category: CategoryChoice? = null, val eventType: EventType? = null, val fields: com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference = com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference())

class ScreenshotEvidenceCoordinator(
    private val persistence: ScreenshotCapturePersistence,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val mutationGate: LedgerMutationGate = LedgerMutationGate(),
    private val reviewRepository: CaptureReviewRepository? = null,
    private val categoryCatalogProvider: suspend () -> CategoryRuntimeCatalog = { CategoryRuntimeCatalog.defaults() },
    private val personalPreferenceFor: suspend (ParsedExpenseEvent) -> CategoryChoice? = { null },
    private val modelRequired: Boolean = false,
    private val onDecisionDiagnostic: (ScreenshotDecisionDiagnostic) -> Unit = {},
    private val personalEventTypeFor: suspend (ParsedExpenseEvent) -> EventType? = { null },
    private val learnedFieldsFor: (suspend (ParsedExpenseEvent) -> LearnedCaptureFields)? = null,
    private val onTiming: (String, Long) -> Unit = { _, _ -> }
) {
    private suspend fun categoryPreferenceFor(event: ParsedExpenseEvent): CategoryChoice? =
        if (learnedFieldsFor != null) learnedFieldsFor.invoke(event).category else personalPreferenceFor(event)

    internal fun analyze(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long,
        historicalOrders: List<HistoricalOrderFacts> = emptyList(),
        aiCandidate: ScreenshotAiFieldCandidate? = null,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults(),
        modelFailureReason: String? = null
    ): ScreenshotAnalysisResult = ScreenshotAnalysisEngine.analyze(
        candidates,
        capturedAt,
        historicalOrders,
        aiCandidate,
        categoryCatalog,
        modelRequired = modelRequired,
        modelFailureReason = modelFailureReason
    )

    /**
     * 第一遍只解析截图事实；若本地记忆给出近似关键词命中，再把该偏好作为证据重跑唯一分类核心。
     * 不在持久化末端偷偷覆盖，截图录入的最终分类因此可追溯且与其他证据同一优先级。
     */
    private suspend fun analyzeAutomaticCapture(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long,
        historicalOrders: List<HistoricalOrderFacts>,
        aiCandidate: ScreenshotAiFieldCandidate?,
        categoryCatalog: CategoryRuntimeCatalog,
        modelFailureReason: String? = null,
        sourceKind: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT
    ): ScreenshotAnalysisResult {
        val firstPass = analyze(candidates, capturedAt, historicalOrders, aiCandidate, categoryCatalog, modelFailureReason)
            .withInputSource(sourceKind)
        // 模型先从原图取得商户、商品、金额等交易事实；随后用这些事实匹配用户已修正的分类。
        // 命中后必须重新进入同一个裁决核心，让修正学习成为最终分类的最高优先级，绝不只当提示词参考。
        val preferenceProbe = firstPass.orderDecision.eventDecisions.singleOrNull()?.event
            ?: firstPass.orderDecision.reviewSuggestion?.draft?.toPreferenceProbe(capturedAt)
            ?: return firstPass
        val learned = learnedFieldsFor?.invoke(preferenceProbe)
            ?: LearnedCaptureFields(categoryPreferenceFor(preferenceProbe), personalEventTypeFor(preferenceProbe))
        val preference = learned.category
        val learnedType = learned.eventType
        if (preference == null && learnedType == null && learned.fields.isEmpty) return firstPass
        return ScreenshotAnalysisEngine.analyze(
            candidates = candidates,
            capturedAt = capturedAt,
            historicalOrders = historicalOrders,
            aiCandidate = aiCandidate,
            categoryCatalog = categoryCatalog,
            personalPreference = preference,
            modelRequired = modelRequired,
            modelFailureReason = modelFailureReason,
            personalEventType = learnedType,
            personalFields = learned.fields
        )
    }

    /** 只使用同一裁决核心检查已确认分类偏好，不写账、不跳过去重。 */
    suspend fun canResolveModelFields(
        candidate: ScreenshotAiFieldCandidate,
        catalog: CategoryRuntimeCatalog
    ): Boolean = analyzeAutomaticCapture(
        candidates = emptyList(),
        capturedAt = nowMillis(),
        historicalOrders = emptyList(),
        aiCandidate = candidate,
        categoryCatalog = catalog
    ).decision == ScreenshotAnalysisDecision.READY_TO_WRITE

    private fun CaptureReviewDraft.toPreferenceProbe(capturedAt: Long): ParsedExpenseEvent? {
        val resolvedMerchant = merchant?.trim()?.takeIf(String::isNotBlank) ?: return null
        return ParsedExpenseEvent(
            amount = amount ?: 0.0,
            merchant = resolvedMerchant,
            normalizedMerchant = MerchantNormalizer.normalize(resolvedMerchant),
            rawText = rawText,
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费",
            region = region,
            timestamp = timestamp ?: capturedAt,
            sourceType = sourceType,
            eventType = eventType,
            confidence = 0.0,
            ledgerNote = ledgerNote,
            userRemark = userRemark
        )
    }

    fun isLikelyTransaction(recognizedCandidates: List<OcrTextCandidate>): Boolean {
        val rawText = recognizedCandidates
            .flatMap(OcrTextCandidate::textVariants)
            .joinToString("\n")
            .trim()
        if (modelRequired) return ScreenshotPromptEvidencePolicy.isBillingPage(rawText)
        return ScreenshotPromptEvidencePolicy.hasCorroboratedOrderRoles(rawText) ||
            rawText.isPotentialTransactionScreenshot()
    }

    suspend fun revalidateAutomaticLedger() = mutationGate.withWritePermit {
        val categoryCatalog = categoryCatalogProvider()
        persistence.listAutomaticLedgerCandidates().forEach { evidence ->
            val storedSummary = ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)
            if (modelRequired) {
                reapplyPersonalLearningToHistoricalModelCapture(evidence, storedSummary)
                return@forEach
            }
            if (!storedSummary?.reasonCode.isNullOrBlank()) return@forEach
            val analysis = ScreenshotAnalysisEngine.analyzeRawText(
                evidence.rawText,
                evidence.capturedAt,
                categoryCatalog
            )
            if (analysis.orderDecision.reasonCode != ScreenshotDecisionReason.READY ||
                analysis.orderDecision.eventDecisions.size != 1
            ) return@forEach
            val corrected = analysis.event
                ?: return@forEach
            val amountChanged = evidence.parsedAmount?.let { abs(it - corrected.amount) > 0.01 } ?: true
            val existingMerchant = evidence.parsedMerchant.orEmpty()
            val merchantChanged = MerchantNormalizer.normalize(existingMerchant) != corrected.normalizedMerchant
            if (!amountChanged && !merchantChanged) return@forEach
            if (merchantChanged && existingMerchant.isNotBlank() && !existingMerchant.isLegacyPlaceholderMerchant()) {
                return@forEach
            }
            if (persistence.repairLinkedAutomaticExpense(evidence, corrected)) {
                persistence.updateEvidence(
                    evidence.copy(
                        parsedAmount = corrected.amount,
                        parsedMerchant = corrected.merchant,
                        decision = ScreenshotCaptureDecision.IMPORTED,
                        decisionReason = "已用更完整的截图证据修正金额和商户"
                    )
                )
            }
        }
    }

    /**
     * 修复部署前已经按模型分类写入的自动流水。只重跑个人学习分类，不重新解析图片，
     * 不触碰金额、商户、时间、来源或备注；用户编辑过的流水由持久层硬拒绝。
     */
    private suspend fun reapplyPersonalLearningToHistoricalModelCapture(
        evidence: ScreenshotEvidenceEntity,
        summary: ScreenshotAnalysisSummary?
    ) {
        val merchant = evidence.parsedMerchant
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: summary?.merchant?.trim()?.takeIf(String::isNotBlank)
            ?: return
        if (!ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant)) return
        val category = categoryPreferenceFor(
            ParsedExpenseEvent(
                amount = evidence.parsedAmount ?: summary?.settlementAmount ?: 0.0,
                merchant = merchant,
                normalizedMerchant = MerchantNormalizer.normalize(merchant),
                rawText = evidence.rawText,
                ledgerNote = evidence.rawText,
                l1Category = L1Category.OTHER_ABNORMAL,
                l2Category = "其他消费",
                region = Region.CN,
                timestamp = summary?.timestamp ?: evidence.capturedAt,
                sourceType = SourceType.IMAGE,
                eventType = EventType.EXPENSE,
                confidence = 0.0,
                modelAuthoritative = true
            )
        ) ?: return
        if (persistence.reconcileLinkedAutomaticCategory(evidence, category)) {
            persistence.updateEvidence(
                evidence.copy(decisionReason = "已按个人分类学习修正分类")
            )
        }
    }

    private fun String.isLegacyPlaceholderMerchant(): Boolean {
        val normalized = trim().replace("：", "").replace(":", "")
        return normalized in setOf("旧商户", "说明", "零钱", "去开柜", "未知商户") ||
            normalized.startsWith("全称") ||
            normalized.startsWith("商户全称")
    }

    suspend fun capture(
        candidate: ScreenshotMediaCandidate,
        recognizedCandidates: List<OcrTextCandidate>,
        assetId: String? = null,
        sourceKind: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT
    ): ScreenshotCaptureDecision = captureWithFeedback(
        candidate = candidate,
        recognizedCandidates = recognizedCandidates,
        assetId = assetId,
        sourceKind = sourceKind
    ).decision

    suspend fun captureWithFeedback(
        candidate: ScreenshotMediaCandidate,
        recognizedCandidates: List<OcrTextCandidate>,
        assetId: String? = null,
        sourceKind: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT,
        aiCandidate: ScreenshotAiFieldCandidate? = null,
        modelFailureReason: String? = null,
        retryEvidenceId: Long? = null
    ): ScreenshotCaptureFeedback = captureEvidence(candidate.id, candidate.contentUri,
        candidate.createdAtMillis, candidate.feedbackCaptureKey(), recognizedCandidates, assetId,
        sourceKind, aiCandidate, modelFailureReason, retryEvidenceId)

    suspend fun beginWindowCapture(assetId: String, capturedAt: Long): ScreenshotEvidenceEntity = mutationGate.withWritePermit {
        val evidence = ScreenshotEvidenceEntity(mediaStoreId = null, contentUri = "",
            capturedAt = capturedAt, observedAt = nowMillis(), rawText = "",
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW, decisionReason = "采集中",
            assetId = assetId, sourceKind = EvidenceAssetSource.ONE_SHOT_WINDOW)
        val id = persistence.insertEvidence(evidence)
        check(id > 0) { "无法保存采集证据" }
        evidence.copy(id = id)
    }

    suspend fun finishWindowCapture(evidence: ScreenshotEvidenceEntity, recognized: List<OcrTextCandidate>,
        ai: ScreenshotAiFieldCandidate?, failure: String?, canCommit: () -> Boolean = { true }): ScreenshotCaptureFeedback =
        captureEvidence(null, "", evidence.capturedAt, "window:${evidence.id}", recognized,
            evidence.assetId, EvidenceAssetSource.ONE_SHOT_WINDOW, ai, failure, evidence.id, canCommit)

    /** 待核对页重试使用原证据身份，不再要求私有截图拥有相册编号。 */
    suspend fun retryCaptureWithFeedback(
        evidence: ScreenshotEvidenceEntity,
        recognized: List<OcrTextCandidate>,
        ai: ScreenshotAiFieldCandidate?,
        failure: String?
    ): ScreenshotCaptureFeedback {
        if (evidence.sourceKind == EvidenceAssetSource.ONE_SHOT_WINDOW) {
            return finishWindowCapture(evidence, recognized, ai, failure)
        }
        val mediaId = evidence.mediaStoreId ?: return ScreenshotCaptureFeedback(
            ScreenshotCaptureDecision.REQUIRES_REVIEW, "请在图片导入页面重新分析这张图片")
        return captureWithFeedback(
            ScreenshotMediaCandidate(mediaId, evidence.contentUri, "", evidence.capturedAt),
            recognized, evidence.assetId, evidence.sourceKind, ai, failure, evidence.id
        )
    }

    suspend fun retainWindowReview(evidenceId: Long, reason: String): String? = mutationGate.withWritePermit {
        val evidence = persistence.findEvidenceById(evidenceId) ?: return@withWritePermit null
        if (evidence.sourceKind != EvidenceAssetSource.ONE_SHOT_WINDOW ||
            evidence.decision != ScreenshotCaptureDecision.REQUIRES_REVIEW || evidence.linkedExpenseId != null) return@withWritePermit null
        persistence.updateEvidence(evidence.copy(decisionReason = reason))
        createScreenshotReviewTask(evidence.id, CaptureReviewSuggestion(CaptureReviewDraft(sourceType = SourceType.ONE_SHOT_CAPTURE),
            listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE, reason))))
    }

    suspend fun recoverInterruptedWindowCaptures() {
        persistence.pendingWindowCaptures().forEach { retainWindowReview(it.id, "上次采集中断，原图已保留") }
    }

    private suspend fun captureEvidence(mediaStoreId: Long?, contentUri: String, capturedAt: Long,
        captureKey: String, recognizedCandidates: List<OcrTextCandidate>, assetId: String?,
        sourceKind: EvidenceAssetSource, aiCandidate: ScreenshotAiFieldCandidate?, modelFailureReason: String?,
        retryEvidenceId: Long?, canCommit: () -> Boolean = { true }
    ): ScreenshotCaptureFeedback = mutationGate.withWritePermit {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        check(canCommit()) { "采集已取消" }
        var timingMark = System.nanoTime()
        fun timed(stage: String) {
            val current = System.nanoTime()
            runCatching { onTiming(stage, (current - timingMark) / 1_000_000) }
            timingMark = current
        }
        val categoryCatalog = categoryCatalogProvider()
        timed("category_catalog")
        val historicalRows = persistence.listDedupHistory()
        timed("dedup_history_read")
        val historicalOrders = historicalRows.map { evidence ->
            val summaryEvent = if (evidence.parsedAmount == null || evidence.parsedMerchant == null) {
                ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)?.events?.firstOrNull()
            } else null
            HistoricalOrderFacts(
                evidenceId = evidence.id,
                linkedExpenseId = evidence.linkedExpenseId,
                capturedAt = evidence.capturedAt,
                rawText = evidence.rawText,
                parsedAmount = evidence.parsedAmount ?: summaryEvent?.amount,
                parsedMerchant = evidence.parsedMerchant ?: summaryEvent?.merchant,
                analysisSummary = evidence.analysisSummary,
                repairEligible = evidence.decision == ScreenshotCaptureDecision.IMPORTED &&
                    evidence.sourceKind in setOf(EvidenceAssetSource.AUTO_SCREENSHOT, EvidenceAssetSource.ONE_SHOT_WINDOW)
            )
        }
        timed("dedup_history_decode")
        val parsedAnalysis = if (sourceKind == EvidenceAssetSource.AUTO_SCREENSHOT || modelRequired) {
            analyzeAutomaticCapture(
                recognizedCandidates,
                capturedAt,
                historicalOrders,
                aiCandidate,
                categoryCatalog,
                modelFailureReason,
                sourceKind
            )
        } else {
            analyze(
                recognizedCandidates,
                capturedAt,
                historicalOrders,
                aiCandidate,
                categoryCatalog,
                modelFailureReason
            )
        }
        val analysis = parsedAnalysis.withInputSource(sourceKind)
        timed("order_analysis")
        val hasAiStructuredFields = recognizedCandidates.any { recognized ->
            recognized.origin.recognizerKind == com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind.AI &&
                recognized.origin.preprocessKind == com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind.AI_STRUCTURED
        }
        onDecisionDiagnostic(
            ScreenshotDecisionDiagnostic(
                captureKey = captureKey,
                hasAiStructuredFields = hasAiStructuredFields,
                hasTypedAiCandidate = aiCandidate != null,
                typedAiMerchant = !aiCandidate?.merchant.isNullOrBlank(),
                typedAiNonZeroAmount = (aiCandidate?.amount ?: 0.0) != 0.0,
                resolvedCategory = analysis.orderDecision.eventDecisions.firstOrNull()?.event?.let { event ->
                    "${event.l1Category.name}/${event.l2Category}"
                },
                action = analysis.orderDecision.overallAction.name,
                reason = analysis.orderDecision.reasonCode.name,
                eventCount = analysis.orderDecision.eventDecisions.size
            )
        )
        val rawText = analysis.rawText
        if (modelFailureReason.isNullOrBlank() && analysis.decision == ScreenshotAnalysisDecision.IRRELEVANT && (modelRequired || !rawText.isPotentialTransactionScreenshot())) {
            retryEvidenceId?.let { id -> persistence.findEvidenceById(id)?.let { existing ->
                persistence.updateEvidence(existing.copy(decision = ScreenshotCaptureDecision.IGNORED,
                    decisionReason = "未识别到交易"))
            } }
            return@withWritePermit ScreenshotCaptureFeedback(ScreenshotCaptureDecision.IGNORED, "")
        }
        val eventDecisions = analysis.orderDecision.eventDecisions
        val events = eventDecisions.map(ScreenshotEventDecision::event)
        val singleEvent = events.singleOrNull()
        val initial = ScreenshotEvidenceEntity(
            mediaStoreId = mediaStoreId,
            contentUri = contentUri,
            capturedAt = capturedAt,
            observedAt = nowMillis(),
            rawText = rawText,
            parsedAmount = singleEvent?.amount,
            parsedMerchant = singleEvent?.merchant,
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = "正在核对截图证据",
            analysisSummary = ScreenshotAnalysisSummaryCodec.encode(
                analysis = analysis,
                capturedAt = capturedAt,
                candidates = recognizedCandidates
            ),
            assetId = assetId,
            sourceKind = sourceKind
        )
        val retryEvidence = retryEvidenceId?.let { expectedId ->
            (if (sourceKind == EvidenceAssetSource.ONE_SHOT_WINDOW) persistence.findEvidenceById(expectedId)
            else mediaStoreId?.let { persistence.findEvidenceByMediaStoreId(it) })?.takeIf {
                it.id == expectedId && it.assetId == assetId &&
                    it.linkedExpenseId == null && it.decision == ScreenshotCaptureDecision.REQUIRES_REVIEW
            } ?: return@withWritePermit ScreenshotCaptureFeedback(
                ScreenshotCaptureDecision.REQUIRES_REVIEW, "原证据已处理或发生变化，未重复写入")
        }
        val evidenceId = retryEvidence?.id ?: persistence.insertEvidence(initial)
        if (evidenceId <= 0L) {
            val existing = mediaStoreId?.let { persistence.findEvidenceByMediaStoreId(it) }
            val confirmedSameAsset = assetId != null &&
                existing?.assetId == assetId &&
                existing.decision in setOf(
                    ScreenshotCaptureDecision.IMPORTED,
                    ScreenshotCaptureDecision.DUPLICATE
                )
            return@withWritePermit if (confirmedSameAsset) {
                ScreenshotCaptureFeedback(ScreenshotCaptureDecision.DUPLICATE, "同一截图已完成入账，未重复入账")
            } else {
                ScreenshotCaptureFeedback(ScreenshotCaptureDecision.REQUIRES_REVIEW, "截图证据写入冲突，已保留待核对")
            }
        }

        // 模型字段和个人分类已经在唯一裁决核心重新校验；历史某次调用失败不能否决完整最终结果。
        if ((!modelRequired && !modelFailureReason.isNullOrBlank()) ||
            analysis.decision != ScreenshotAnalysisDecision.READY_TO_WRITE || eventDecisions.isEmpty()) {
            val reviewReason = modelFailureReason?.takeIf { it.isNotBlank() } ?: analysis.reason
            val originalSuggestion = analysis.orderDecision.reviewSuggestion
            val suggestion = if (!modelFailureReason.isNullOrBlank()) CaptureReviewSuggestion(
                draft = originalSuggestion?.draft ?: singleEvent?.let { event -> CaptureReviewDraft(
                    amount = event.amount, merchant = event.merchant, timestamp = event.timestamp,
                    l1Category = event.l1Category, l2Category = event.l2Category, sourceType = event.sourceType,
                    region = event.region, eventType = event.eventType, ledgerNote = event.ledgerNote, rawText = rawText,
                    userRemark = event.userRemark
                ) } ?: CaptureReviewDraft(rawText = rawText),
                issues = listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE, reviewReason)) +
                    originalSuggestion?.issues.orEmpty()
            ) else originalSuggestion
            persistence.updateEvidence(
                initial.copy(
                    id = evidenceId,
                    decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                    decisionReason = reviewReason
                )
            )
            val reviewTaskKey = createScreenshotReviewTask(evidenceId, suggestion)
            return@withWritePermit ScreenshotCaptureFeedback(
                ScreenshotCaptureDecision.REQUIRES_REVIEW,
                reviewReason,
                reviewTaskKey,
                categoryDecisionOrigin = analysis.categoryDecisionOrigin()
            )
        }

        val ledgerWriteStarted = System.nanoTime()
        val ledgerResults = eventDecisions.map { eventDecision ->
            when (eventDecision.ledgerAction) {
                ScreenshotLedgerAction.NEW_ORDER -> persistence.saveParsedEvent(
                    event = eventDecision.event,
                    provenDistinctOrder = eventDecision.provenDistinctOrder,
                    hasExplicitOrderTime = analysis.orderDecision.facts?.timeSource == ScreenshotTransactionTimeSource.ORDER_TIME
                )
                ScreenshotLedgerAction.DUPLICATE_ORDER -> {
                    if (eventDecision.matchedExpenseId == null) {
                        return@map persistence.saveParsedEvent(
                            event = eventDecision.event,
                            provenDistinctOrder = eventDecision.provenDistinctOrder,
                            hasExplicitOrderTime =
                                analysis.orderDecision.facts?.timeSource == ScreenshotTransactionTimeSource.ORDER_TIME
                        )
                    }
                    val repaired = if (eventDecision.repairMatchedExpense) {
                        historicalRows.firstOrNull { it.id == eventDecision.matchedEvidenceId }
                            ?.let { matched -> persistence.repairLinkedAutomaticExpense(matched, eventDecision.event) } == true
                    } else false
                    NotificationLedgerWriteResult(
                        expenseId = eventDecision.matchedExpenseId ?: 0L,
                        inserted = false,
                        repairedExisting = repaired
                    )
                }
                ScreenshotLedgerAction.REVIEW_REQUIRED,
                ScreenshotLedgerAction.EXTRACTION_DEFECT,
                ScreenshotLedgerAction.NOT_TRANSACTION -> error(
                    "不可写动作不得进入协调器执行：${eventDecision.ledgerAction}"
                )
            }
        }
        runCatching { onTiming("ledger_write", (System.nanoTime() - ledgerWriteStarted) / 1_000_000) }
        ledgerResults.indexOfFirst { it.requiresReview }.takeIf { it >= 0 }?.let { index ->
            val ledgerResult = ledgerResults[index]
            val event = eventDecisions[index].event
            val reason = ledgerResult.reviewReason.ifBlank { "现有流水匹配不唯一，请确认后再写入" }
            persistence.updateEvidence(
                initial.copy(
                    id = evidenceId,
                    parsedAmount = event.amount,
                    parsedMerchant = event.merchant,
                    decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                    decisionReason = reason
                )
            )
            val reviewTaskKey = createScreenshotReviewTask(
                evidenceId,
                CaptureReviewSuggestion(
                    draft = CaptureReviewDraft(
                        amount = event.amount,
                        merchant = event.merchant,
                        timestamp = event.timestamp,
                        l1Category = event.l1Category,
                        l2Category = event.l2Category,
                        sourceType = event.sourceType,
                        region = event.region,
                        eventType = event.eventType,
                        ledgerNote = event.ledgerNote,
                        userRemark = event.userRemark,
                        rawText = analysis.rawText
                    ),
                    issues = listOf(
                        CaptureReviewIssue(CaptureReviewIssueCode.EXTRACTION_DEFECT, reason)
                    )
                )
            )
            return@withWritePermit ScreenshotCaptureFeedback(
                ScreenshotCaptureDecision.REQUIRES_REVIEW,
                reason,
                reviewTaskKey,
                categoryDecisionOrigin = analysis.categoryDecisionOrigin()
            )
        }
        if (events.size > 1) {
            val writtenCount = ledgerResults.count(NotificationLedgerWriteResult::inserted)
            val duplicateCount = ledgerResults.size - writtenCount
            val decision = if (writtenCount > 0) ScreenshotCaptureDecision.IMPORTED else ScreenshotCaptureDecision.DUPLICATE
            val reason = if (writtenCount > 0) {
                "已取得多笔订单明细，本图写入 $writtenCount 条流水、重复 $duplicateCount 条；证据保持未伪关联"
            } else {
                "本图多笔订单明细均已存在，未重复入账；证据保持未伪关联"
            }
            persistence.updateEvidence(
                initial.copy(
                    id = evidenceId,
                    parsedAmount = null,
                    parsedMerchant = null,
                    linkedExpenseId = null,
                    decision = decision,
                    decisionReason = reason
                )
            )
            return@withWritePermit ScreenshotCaptureFeedback(
                decision,
                reason,
                categoryDecisionOrigin = analysis.categoryDecisionOrigin()
            )
        }

        val eventDecision = eventDecisions.single()
        val event = eventDecision.event
        val ledgerResult = ledgerResults.single()
        val finalDecision = if (ledgerResult.inserted) ScreenshotCaptureDecision.IMPORTED else ScreenshotCaptureDecision.DUPLICATE
        val linkedEvidence = initial.copy(
            id = evidenceId,
            linkedExpenseId = ledgerResult.expenseId,
            decision = finalDecision
        )
        // 保存服务是最后一道门：模型先写入交易事实后，再用当前个人学习复核分类。
        // 这样即使截图分析开始到落库之间学习记录刚完成，也不能把模型旧分类留在流水中。
        val reconciledAfterWrite = if (finalDecision == ScreenshotCaptureDecision.IMPORTED && ledgerResult.inserted) {
            categoryPreferenceFor(event)?.let { preference ->
                persistence.reconcileLinkedAutomaticCategory(linkedEvidence, preference)
            } == true
        } else {
            false
        }
        val reason = when {
            reconciledAfterWrite -> "已按个人分类学习修正分类"
            ledgerResult.matchedSubscriptionPlan -> "已关联订阅计划流水，未重复入账"
            ledgerResult.repairedExisting -> "已用更完整的截图证据修正现有流水"
            eventDecision.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER -> "订单事实与已入账截图一致，未重复入账"
            !ledgerResult.inserted -> "重复截图，未重复入账"
            event.eventType == EventType.TRANSFER -> "已记录储值或充值，不计入生活支出"
            else -> "已取得金额和商户"
        }
        persistence.updateEvidence(
            linkedEvidence.copy(
                decisionReason = reason
            )
        )
        return@withWritePermit ScreenshotCaptureFeedback(
            finalDecision,
            reason,
            categoryDecisionOrigin = analysis.categoryDecisionOrigin(),
            receipt = runCatching { persistence.recordedReceipt(ledgerResult.expenseId) }.getOrNull()
        )
    }

    private fun ScreenshotAnalysisResult.categoryDecisionOrigin(): String = when {
        "personal-category-learning" in orderDecision.trace.acceptedEvidence -> "PERSONAL_LEARNING_APPLIED"
        "unclassified-category" in orderDecision.trace.acceptedEvidence -> "UNCLASSIFIED_CATEGORY"
        "model-authoritative" in orderDecision.trace.acceptedEvidence -> "MODEL_CATEGORY_FALLBACK"
        else -> "NON_MODEL_CATEGORY"
    }

    suspend fun beginManualEvidence(assetId: String, capturedAt: Long): ScreenshotEvidenceEntity {
        val initial = ScreenshotEvidenceEntity(
            mediaStoreId = null,
            contentUri = "",
            capturedAt = capturedAt,
            observedAt = nowMillis(),
            rawText = "",
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = "手动图片原图已保存，等待识别",
            assetId = assetId,
            sourceKind = EvidenceAssetSource.MANUAL_IMPORT
        )
        val id = persistence.insertEvidence(initial)
        check(id > 0L) { "手动图片证据记录写入失败" }
        return initial.copy(id = id)
    }

    suspend fun updateManualRecognition(
        evidence: ScreenshotEvidenceEntity,
        recognizedCandidates: List<OcrTextCandidate>,
        failureReason: String = ""
    ): ScreenshotEvidenceEntity {
        val analysis = analyze(
            recognizedCandidates,
            evidence.capturedAt,
            categoryCatalog = categoryCatalogProvider()
        )
        val rawText = analysis.rawText
        val decidedEvents = analysis.orderDecision.eventDecisions.map(ScreenshotEventDecision::event)
        val single = decidedEvents.singleOrNull()
        val reason = when {
            failureReason.isNotBlank() -> "手动图片识别失败：$failureReason，原图已保留待核对"
            decidedEvents.isEmpty() -> "未解析出可导入流水，原图已保留待核对"
            decidedEvents.size == 1 -> "已识别 1 条流水，等待用户确认"
            else -> "已识别 ${decidedEvents.size} 条流水，等待用户确认；不建立伪一对一关联"
        }
        val updated = evidence.copy(
            rawText = rawText,
            parsedAmount = single?.amount,
            parsedMerchant = single?.merchant,
            linkedExpenseId = null,
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = reason,
            analysisSummary = ScreenshotAnalysisSummaryCodec.encode(
                analysis = analysis,
                capturedAt = evidence.capturedAt,
                candidates = recognizedCandidates
            )
        )
        persistence.updateEvidence(updated)
        return updated
    }

    suspend fun finalizeManualEvidence(
        evidence: ScreenshotEvidenceEntity,
        writtenCount: Int,
        duplicateCount: Int = 0
    ): ScreenshotEvidenceEntity {
        val decision = if (writtenCount > 0) ScreenshotCaptureDecision.IMPORTED else ScreenshotCaptureDecision.DUPLICATE
        val reason = if (writtenCount > 0 && duplicateCount > 0) {
            "用户已确认导入，本图实际写入 $writtenCount 条、重复 $duplicateCount 条；证据保持未伪关联"
        } else if (writtenCount > 0) {
            "用户已确认导入，写入 $writtenCount 条流水；证据保持未伪关联"
        } else {
            "用户已确认导入，本图实际写入 0 条、重复 $duplicateCount 条；证据保持未伪关联"
        }
        val updated = evidence.copy(linkedExpenseId = null, decision = decision, decisionReason = reason)
        persistence.updateEvidence(updated)
        return updated
    }

    suspend fun retainManualEvidenceForReview(
        evidence: ScreenshotEvidenceEntity,
        writtenCount: Int = 0,
        duplicateCount: Int = 0,
        reason: String
    ): ScreenshotEvidenceEntity {
        val summary = buildString {
            if (writtenCount > 0 || duplicateCount > 0) {
                append("可信明细已入账 $writtenCount 条、重复 $duplicateCount 条；")
            }
            append(reason.ifBlank { "剩余图片证据需要人工复核" })
        }
        val updated = evidence.copy(
            linkedExpenseId = null,
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = summary
        )
        persistence.updateEvidence(updated)
        return updated
    }

    suspend fun finalizeManualIgnored(
        evidence: ScreenshotEvidenceEntity,
        reason: String
    ): ScreenshotEvidenceEntity {
        val updated = evidence.copy(
            linkedExpenseId = null,
            decision = ScreenshotCaptureDecision.IGNORED,
            decisionReason = reason.ifBlank { "未识别为交易图片，未写入账本" }
        )
        persistence.updateEvidence(updated)
        return updated
    }

    suspend fun cancelManualEvidence(evidence: ScreenshotEvidenceEntity): ScreenshotEvidenceEntity {
        val updated = evidence.copy(
            linkedExpenseId = null,
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = "用户取消手动图片导入，原图已保留待核对"
        )
        persistence.updateEvidence(updated)
        return updated
    }

    private suspend fun createScreenshotReviewTask(
        evidenceId: Long,
        suggestion: CaptureReviewSuggestion?
    ): String? {
        val repository = reviewRepository ?: return null
        val issue = suggestion?.issues?.firstOrNull() ?: return null
        val now = nowMillis()
        val taskKey = "screenshot:$evidenceId"
        repository.createPending(
            CaptureReviewCase(
                taskKey = taskKey,
                sourceKind = CaptureReviewSourceKind.SCREENSHOT,
                sourceEvidenceId = evidenceId,
                state = CaptureReviewState.PENDING,
                reasonCode = issue.code,
                reasonMessage = issue.message,
                draft = suggestion.draft,
                issues = suggestion.issues,
                createdAt = now,
                updatedAt = now
            )
        )
        return taskKey
    }

    private fun String.isPotentialTransactionScreenshot(): Boolean {
        val normalized = normalizeCaptureLabels()
        val paymentDetailSignal = listOf("收款方", "付款给", "商户", "支付详情", "支付金额", "付款金额", "交易金额", "实付")
            .any(normalized::contains)
        val signedAmountSignal = Regex("[-−–—]\\s*\\d+(?:[.．]\\d{1,2})?").containsMatchIn(normalized)
        val amountSignal = Regex("(?:[¥￥Yy]\\s*)?\\d+(?:[.．]\\d{1,2})?")
            .findAll(normalized)
            .any { match ->
                match.value.any(Char::isDigit) &&
                    (match.value.contains('¥') || match.value.contains('￥') ||
                        Regex("(?:支付金额|付款金额|交易金额|实付|金额).{0,8}${Regex.escape(match.value)}")
                            .containsMatchIn(normalized))
            }
        // 金额文本必须带明确小数或货币上下文，不据此推测整数或小数点。
        val directYuanAmountSignal = Regex("\\d+(?:[.．]\\d{1,2})\\s*元").containsMatchIn(normalized)
        return (paymentDetailSignal && (amountSignal || signedAmountSignal || directYuanAmountSignal)) ||
            ScreenshotCompactOrderEvidenceExtractor.isOrderPage(this) ||
            ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(this)
    }

    private fun String.normalizeCaptureLabels(): String =
        replace('費', '费').replace('計', '计')
}

/** Resolve only the generic fallback after order identity/platform adjudication. */
private fun ScreenshotAnalysisResult.withInputSource(kind: EvidenceAssetSource): ScreenshotAnalysisResult {
    if (kind != EvidenceAssetSource.ONE_SHOT_WINDOW) return this
    fun SourceType.resolved() = if (this == SourceType.IMAGE || this == SourceType.UNKNOWN) SourceType.ONE_SHOT_CAPTURE else this
    fun ParsedExpenseEvent.resolved() = copy(sourceType = sourceType.resolved())
    val suggestion = orderDecision.reviewSuggestion
    return copy(
        event = event?.resolved(),
        additionalEvents = additionalEvents.map { it.resolved() },
        orderDecision = orderDecision.copy(
            eventDecisions = orderDecision.eventDecisions.map { it.copy(event = it.event.resolved()) },
            reviewSuggestion = suggestion?.copy(draft = suggestion.draft.copy(sourceType = suggestion.draft.sourceType.resolved()))
        )
    )
}
