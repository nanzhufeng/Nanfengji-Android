package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.AiUsageDao
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiUsage
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiTask
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.data.repository.toLearningKeywords

/**
 * 个性化学习的唯一协调器。它只将已保存的修正差异批量交给用户已配置的模型，并把结果
 * 收敛为带商品关键词的本地规则；模型离线、失败或返回越界内容时，一律不影响记账。
 */
class LedgerLearningCoordinator(
    private val settings: LedgerLearningSettings,
    private val registry: ScreenshotAiProviderRegistry,
    private val dao: LedgerLearningDao,
    private val categoryCatalog: suspend () -> CategoryRuntimeCatalog,
    private val usageDao: AiUsageDao,
    private val correctionLearningDao: CorrectionLearningDao? = null,
    private val providerFor: (com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId) -> com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProvider = registry::provider,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun processPending(): LedgerLearningRunResult {
        if (!settings.isLedgerLearningEnabled()) {
            updateStatus(LedgerLearningStatusKind.DISABLED)
            return LedgerLearningRunResult.Disabled
        }
        val eventDao = correctionLearningDao
        return if (eventDao == null) processLegacyPending() else processDurableEvents(eventDao)
    }

    private suspend fun processLegacyPending(): LedgerLearningRunResult {
        val snapshots = configuredRoutedModels(ScreenshotAiTask.LEDGER_LEARNING)
        if (snapshots.isEmpty()) {
            updateStatus(LedgerLearningStatusKind.WAITING_FOR_MODEL)
            return LedgerLearningRunResult.WaitingForConfiguredModel
        }
        val consentSince = settings.ledgerLearningConsentSince()
        val now = nowMillis()
        dao.excludePendingBefore(consentSince, now)
        val pending = dao.listPendingSince(consentSince, MAX_BATCH_SIZE)
        val corrections = pending.filter { row -> row.originalL1 != row.correctedL1 || row.originalL2 != row.correctedL2 }
        val nonCategoryIds = pending.minus(corrections.toSet()).map(LedgerLearningCorrectionEntity::id)
        if (nonCategoryIds.isNotEmpty()) dao.markProcessed(nonCategoryIds, "OBSERVED", nowMillis())
        if (corrections.isEmpty()) {
            updateStatus(LedgerLearningStatusKind.WAITING_FOR_ELIGIBLE_CORRECTION)
            return LedgerLearningRunResult.NothingToLearn
        }
        updateStatus(LedgerLearningStatusKind.PROCESSING, updatedAt = nowMillis())
        val attempted = summarizeWithFallback(
            snapshots = snapshots,
            request = LedgerLearningAiRequest(
                categorySchema = categoryCatalog().promptSchema(),
                correctionSamples = corrections.toSafePromptSamples()
            )
        )
        val successful = attempted as? LedgerSummaryAttempt.Success ?: run {
            val failure = attempted as LedgerSummaryAttempt.Failed
            updateStatus(LedgerLearningStatusKind.RETRYING, detail = failure.message, updatedAt = failure.completedAt)
            return LedgerLearningRunResult.Retry(failure.message)
        }
        val summary = successful.summary
        val snapshot = successful.snapshot
        val startedAt = successful.startedAt
        val completedAt = successful.completedAt
        val proposals = summary.proposals
        val validRules = proposals.mapNotNull { proposal ->
            proposal.toRuleOrNull(corrections, categoryCatalog(), now)
        }
        for (rule in validRules) {
            dao.insertRule(rule)
        }
        val acceptedCorrectionIds = validRules.flatMap { rule ->
            rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull)
        }.distinct()
        if (acceptedCorrectionIds.isNotEmpty()) dao.markProcessed(acceptedCorrectionIds, "ANALYZED", now)
        if (validRules.isEmpty()) {
            val message = "模型未生成可用分类规则，样本已保留"
            recordUsage(snapshot, "NO_APPLICABLE_RULE", message, startedAt, completedAt, summary.usage)
            updateStatus(LedgerLearningStatusKind.RETAINED_FOR_MORE_EVIDENCE, updatedAt = completedAt)
            return LedgerLearningRunResult.RetainedForMoreEvidence
        }
        recordUsage(snapshot, "SUCCESS", "", startedAt, completedAt, summary.usage)
        updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = validRules.size, updatedAt = completedAt)
        return LedgerLearningRunResult.Applied(validRules.size)
    }

    private suspend fun processDurableEvents(eventDao: CorrectionLearningDao): LedgerLearningRunResult {
        val now = nowMillis()
        eventDao.recoverExpiredJobLeases(now)
        eventDao.requeueModelBlockedEvents(now)
        // 本地规则先在完整证据集上聚合，不能被模型请求的 12 条批次限制切开。
        // 模型只处理这一步仍无法安全归纳的修正，避免付费调用反过来阻塞确定性规则。
        val localEvidence = eventDao.listAllAiRuleEvidence()
        val localTwoSampleRules = localEvidence
            .toLedgerLearningCorrections()
            .toTwoSampleLocalRules(now)
        val localAcceptedIds = localTwoSampleRules.flatMap { rule ->
            rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull)
        }.distinct()
        if (localTwoSampleRules.isNotEmpty()) {
            for (rule in localTwoSampleRules) dao.insertRule(rule)
            eventDao.updateEventsForRun(
                localAcceptedIds,
                "ANALYZED",
                "两条同商户同目标分类已生成本地规则",
                null,
                now
            )
            eventDao.finishJobs(
                localEvidence.filter { it.id in localAcceptedIds }.mapNotNull(CorrectionLearningEventEntity::jobId),
                "COMPLETED",
                "两条同商户同目标分类已生成本地规则",
                null,
                null,
                "",
                now
            )
        }
        val candidates = eventDao.listAiRunnableEvents(MAX_BATCH_SIZE)
        if (candidates.isEmpty()) {
            return if (localTwoSampleRules.isNotEmpty()) {
                updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = localTwoSampleRules.size, updatedAt = now)
                LedgerLearningRunResult.Applied(localTwoSampleRules.size)
            } else {
                updateStatus(LedgerLearningStatusKind.WAITING_FOR_ELIGIBLE_CORRECTION)
                LedgerLearningRunResult.NothingToLearn
            }
        }
        val snapshots = configuredRoutedModels(ScreenshotAiTask.LEDGER_LEARNING)
        if (snapshots.isEmpty()) {
                candidates.map(CorrectionLearningEventEntity::id)
                    .takeIf(List<Long>::isNotEmpty)
                    ?.let { ids -> eventDao.updateEventsForRun(ids, "BLOCKED_NO_MODEL", "等待已启用且已保存密钥的模型", null, nowMillis()) }
                candidates.mapNotNull(CorrectionLearningEventEntity::jobId).takeIf(List<Long>::isNotEmpty)?.let { ids ->
                    eventDao.finishJobs(ids, "WAITING_FOR_MODEL", "等待已启用且已保存密钥的模型", null, null, "NO_MODEL", nowMillis())
                }
                updateStatus(LedgerLearningStatusKind.WAITING_FOR_MODEL)
                return LedgerLearningRunResult.WaitingForConfiguredModel
        }
        val events = candidates.filter { event ->
            event.jobId == null || eventDao.claimJob(event.jobId, now, now + JOB_LEASE_MILLIS) == 1
        }
        if (events.isEmpty()) {
            return if (localTwoSampleRules.isNotEmpty()) {
                updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = localTwoSampleRules.size, updatedAt = now)
                LedgerLearningRunResult.Applied(localTwoSampleRules.size)
            } else {
                updateStatus(LedgerLearningStatusKind.WAITING_FOR_ELIGIBLE_CORRECTION)
                LedgerLearningRunResult.NothingToLearn
            }
        }
        val corrections = events.toLedgerLearningCorrections()
        val catalog = categoryCatalog()
        updateStatus(LedgerLearningStatusKind.PROCESSING, updatedAt = nowMillis())
        val attempted = summarizeWithFallback(
            snapshots = snapshots,
            request = LedgerLearningAiRequest(catalog.promptSchema(), corrections.toSafePromptSamples())
        )
        val successful = attempted as? LedgerSummaryAttempt.Success ?: run {
            val failure = attempted as LedgerSummaryAttempt.Failed
            eventDao.updateEventsForRun(events.map(CorrectionLearningEventEntity::id), "QUEUED", failure.message, failure.usageId, failure.completedAt)
            eventDao.finishJobs(
                events.mapNotNull(CorrectionLearningEventEntity::jobId), "RETRY", failure.message,
                failure.completedAt + RETRY_BACKOFF_MILLIS, failure.usageId, "REQUEST_FAILURE", failure.completedAt
            )
            updateStatus(LedgerLearningStatusKind.RETRYING, detail = failure.message)
            return LedgerLearningRunResult.Retry(failure.message)
        }
        val summary = successful.summary
        val snapshot = successful.snapshot
        val startedAt = successful.startedAt
        val finishedAt = successful.completedAt
        val proposals = summary.proposals
        val aiRules = proposals.mapNotNull { proposal -> proposal.toRuleOrNull(corrections, catalog, finishedAt) }
        val aiAcceptedIds = aiRules.flatMap { rule ->
            rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull)
        }.toSet()
        for (rule in aiRules) dao.insertRule(rule)
        val acceptedIds = aiRules.flatMap { rule -> rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull) }.distinct()
        val usageStatus = if (aiRules.isEmpty()) "NO_APPLICABLE_RULE" else "SUCCESS"
        val usageMessage = if (aiRules.isEmpty()) "模型未生成可用分类规则，样本已保留" else ""
        val usageId = recordUsage(snapshot, usageStatus, usageMessage, startedAt, finishedAt, summary.usage)
        if (aiAcceptedIds.isNotEmpty()) {
            eventDao.updateEventsForRun(aiAcceptedIds.toList(), "ANALYZED", "模型已生成个人分类规则", usageId, finishedAt)
        }
        val remaining = events.map(CorrectionLearningEventEntity::id).filterNot(acceptedIds::contains)
        if (remaining.isNotEmpty()) eventDao.updateEventsForRun(remaining, "RETAINED_FOR_MORE_EVIDENCE", usageMessage.ifBlank { "等待更多一致修正" }, usageId, finishedAt)
        eventDao.finishJobs(
            events.mapNotNull(CorrectionLearningEventEntity::jobId), "COMPLETED",
            if (aiRules.isEmpty()) usageMessage else "已完成 AI 归纳", null, usageId, "", finishedAt
        )
        val totalRuleCount = localTwoSampleRules.size + aiRules.size
        if (totalRuleCount == 0) {
            updateStatus(LedgerLearningStatusKind.RETAINED_FOR_MORE_EVIDENCE, updatedAt = finishedAt)
            return LedgerLearningRunResult.RetainedForMoreEvidence
        }
        updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = totalRuleCount, updatedAt = finishedAt)
        return LedgerLearningRunResult.Applied(totalRuleCount)
    }

    /** 自动模式按路由表顺序筛选已启用、已保存对应服务密钥的模型。 */
    private fun configuredRoutedModels(task: ScreenshotAiTask): List<ScreenshotAiProviderConfig> =
        ScreenshotAiProviderRouting
            .modelsFor(task, settings.modelSelection())
            .mapNotNull { preset ->
                val providerId = ScreenshotAiModelPresets.providerIdFor(preset)
                settings.configs.value[providerId]
                    ?.takeIf { config -> config.enabled && settings.hasApiKey(providerId) }
                    ?.forRoutedPreset(preset)
            }

    /**
     * 一次学习请求只在前一个服务不可用、超时或返回错误时才进入下一项；成功响应（包括“没有
     * 可用规则”）即停止，避免同一批脱敏样本无意义地发送给多个服务。
     */
    private suspend fun summarizeWithFallback(
        snapshots: List<ScreenshotAiProviderConfig>,
        request: LedgerLearningAiRequest
    ): LedgerSummaryAttempt {
        var lastFailure: LedgerSummaryAttempt.Failed? = null
        for (snapshot in snapshots) {
            val startedAt = nowMillis()
            val result = providerFor(snapshot.providerId).summarizeLedgerCorrections(
                config = snapshot,
                apiKey = settings.apiKey(snapshot.providerId),
                request = request
            )
            val completedAt = nowMillis()
            val summary = result.getOrNull()
            if (summary != null) {
                return LedgerSummaryAttempt.Success(snapshot, summary, startedAt, completedAt)
            }
            val message = requireNotNull(result.exceptionOrNull()).toSafeUsageMessage()
            val usageId = recordUsage(snapshot, "FAILURE", message, startedAt, completedAt)
            lastFailure = LedgerSummaryAttempt.Failed(message, usageId, completedAt)
        }
        return requireNotNull(lastFailure)
    }

    private sealed interface LedgerSummaryAttempt {
        data class Success(
            val snapshot: ScreenshotAiProviderConfig,
            val summary: LedgerLearningAiResult,
            val startedAt: Long,
            val completedAt: Long
        ) : LedgerSummaryAttempt

        data class Failed(
            val message: String,
            val usageId: Long,
            val completedAt: Long
        ) : LedgerSummaryAttempt
    }

    private suspend fun recordUsage(
        config: ScreenshotAiProviderConfig,
        status: String,
        errorMessage: String,
        startedAt: Long,
        completedAt: Long,
        usage: ScreenshotAiUsage = ScreenshotAiUsage()
    ): Long = usageDao.insert(
            AiUsageEntity(
                captureKey = "ledger-learning:$startedAt",
                applicationId = "nanfengji-android",
                taskType = LEDGER_LEARNING_TASK_TYPE,
                analysisIdentity = LEDGER_LEARNING_AUDIT_VERSION,
                providerId = config.providerId,
                model = config.model,
                inputTokens = usage.inputTokens,
                outputTokens = usage.outputTokens,
                costAmount = usage.costAmount,
                providerCurrency = usage.currency,
                balance = usage.balance,
                status = status,
                errorMessage = errorMessage,
                createdAt = startedAt,
                completedAt = completedAt
            )
        )

    private fun updateStatus(
        kind: LedgerLearningStatusKind,
        detail: String = "",
        ruleCount: Int = 0,
        updatedAt: Long = nowMillis()
    ) = settings.updateLedgerLearningStatus(
        LedgerLearningStatus(kind = kind, updatedAt = updatedAt, ruleCount = ruleCount, detail = detail)
    )

    private fun List<LedgerLearningCorrectionEntity>.toSafePromptSamples(): String = joinToString("\n") { row ->
        "id=${row.id}; 商户=${row.merchantSemantic}; 商品语义=${row.productSemantic}; " +
            "自动分类=${row.originalL1.name}/${row.originalL2}; 人工分类=${row.correctedL1.name}/${row.correctedL2}"
    }

    private fun ScreenshotAiProviderConfig.forRoutedPreset(
        preset: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPreset
    ): ScreenshotAiProviderConfig = copy(
        model = preset.model,
        baseUrl = preset.baseUrl,
        inputMode = preset.inputMode
    )

    private fun LedgerLearningAiProposal.toRuleOrNull(
        corrections: List<LedgerLearningCorrectionEntity>,
        catalog: CategoryRuntimeCatalog,
        now: Long
    ): PersonalCategoryRuleEntity? {
        val sources = sourceCorrectionIds.distinct().mapNotNull { id -> corrections.firstOrNull { it.id == id } }
        if (sources.isEmpty() || sources.size != sourceCorrectionIds.distinct().size) return null
        val normalizedMerchant = sources.map(LedgerLearningCorrectionEntity::normalizedMerchant).distinct().singleOrNull()
            ?: return null
        if (MerchantNormalizer.normalize(merchant) != normalizedMerchant) return null
        val choice = catalog.resolveLabel(categoryHint) ?: return null
        val keywords = requiredKeywords.map(String::trim).filter { it.length >= 2 }.distinct()
        if (keywords.isEmpty() || keywords.size > MAX_KEYWORDS) return null
        val sourceText = sources.joinToString(" ") { it.productSemantic }.lowercase()
        if (keywords.any { keyword -> !sourceText.contains(keyword.lowercase()) }) return null
        if (choice.l1 != sources.last().correctedL1 || choice.l2 != sources.last().correctedL2) return null
        return PersonalCategoryRuleEntity(
            normalizedMerchant = normalizedMerchant,
            requiredKeywords = keywords.joinToString("\u001F"),
            l1Category = choice.l1,
            l2Category = choice.l2,
            rationale = rationale.trim().take(MAX_RATIONALE_LENGTH),
            sourceCorrectionIds = sources.joinToString(",") { it.id.toString() },
            status = if (sources.size >= 2) "ACTIVE" else "SHADOW",
            evidenceCount = sources.size,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun List<LedgerLearningCorrectionEntity>.toTwoSampleLocalRules(
        now: Long
    ): List<PersonalCategoryRuleEntity> = groupBy { correction ->
        LocalRuleEvidenceKey(
            normalizedMerchant = correction.localRuleMerchantKey(),
            l1 = correction.correctedL1,
            l2 = correction.correctedL2
        )
    }.mapNotNull { (key, sources) ->
        if (key.normalizedMerchant.isBlank() || sources.size < REQUIRED_CONSISTENT_CORRECTIONS) return@mapNotNull null
        // 这就是用户已确认并持久化的目标分类；历史目录别名不能再否决本地自我学习。
        val commonKeywords = sources
            .map { source -> source.productSemantic.toLearningKeywords().toSet() }
            .reduce { common, next -> common.intersect(next) }
            .filter { keyword -> keyword.length >= 2 }
            .take(MAX_KEYWORDS)
        // 两条同商户、同目标分类已是用户认可的窄规则证据。商品语义有重合时保留其精度；
        // 商品不同或旧 OCR 缺字时回退到已按商户限定的稳定商户词，不再无限等待第三条。
        val requiredKeywords = commonKeywords.takeIf { it.size >= MIN_LOCAL_RULE_KEYWORDS }
            ?: key.normalizedMerchant.toLearningKeywords().filter { it.length >= 2 }.take(MAX_KEYWORDS)
        if (requiredKeywords.isEmpty()) return@mapNotNull null
        PersonalCategoryRuleEntity(
            normalizedMerchant = key.normalizedMerchant,
            requiredKeywords = requiredKeywords.joinToString("\u001F"),
            l1Category = key.l1,
            l2Category = key.l2,
            rationale = if (commonKeywords.size >= MIN_LOCAL_RULE_KEYWORDS) {
                "两条同商户同目标分类已形成窄规则"
            } else {
                "两条同商户同目标分类已形成商户限定规则"
            },
            sourceCorrectionIds = sources.joinToString(",") { it.id.toString() },
            status = "ACTIVE",
            evidenceCount = sources.size,
            createdAt = now,
            updatedAt = now
        )
    }

    /**
     * 旧事件的 merchant 字段可能只留下“闪购”等入口名；商品语义的首段则保存了实际商户。
     * 仅在 OCR 给出了括号型门店/商品尾部时取其前缀，其他记录仍回退到原商户字段。
     */
    private fun LedgerLearningCorrectionEntity.localRuleMerchantKey(): String {
        val semanticMerchant = productSemantic
            .substringBefore('（')
            .substringBefore('(')
            .trim()
            .takeIf { it.length >= 2 }
        return MerchantNormalizer.normalize(semanticMerchant ?: normalizedMerchant)
    }

    private fun List<CorrectionLearningEventEntity>.toLedgerLearningCorrections(): List<LedgerLearningCorrectionEntity> = map { event ->
        LedgerLearningCorrectionEntity(
            id = event.id,
            expenseId = event.expenseId,
            evidenceId = event.evidenceId ?: 0L,
            originalL1 = event.originalL1,
            originalL2 = event.originalL2,
            correctedL1 = event.correctedL1,
            correctedL2 = event.correctedL2,
            normalizedMerchant = event.normalizedMerchant,
            merchantSemantic = event.normalizedMerchant,
            productSemantic = event.safeProductSemantic,
            changedFields = "CATEGORY",
            createdAt = event.createdAt
        )
    }

    private data class LocalRuleEvidenceKey(
        val normalizedMerchant: String,
        val l1: com.nanzhufeng.expensecapture.domain.model.L1Category,
        val l2: String
    )

    private companion object {
        const val LEDGER_LEARNING_TASK_TYPE = "ledger_correction_learning"
        const val LEDGER_LEARNING_AUDIT_VERSION = "ledger-learning-v2"
        const val MAX_BATCH_SIZE = 12
        const val MAX_KEYWORDS = 3
        const val MAX_RATIONALE_LENGTH = 180
        const val REQUIRED_CONSISTENT_CORRECTIONS = 2
        const val MIN_LOCAL_RULE_KEYWORDS = 2
        const val JOB_LEASE_MILLIS = 10 * 60 * 1000L
        const val RETRY_BACKOFF_MILLIS = 60 * 1000L
    }
}

sealed interface LedgerLearningRunResult {
    data object Disabled : LedgerLearningRunResult
    data object WaitingForConfiguredModel : LedgerLearningRunResult
    data object NothingToLearn : LedgerLearningRunResult
    data object RetainedForMoreEvidence : LedgerLearningRunResult
    data class Applied(val ruleCount: Int) : LedgerLearningRunResult
    data class Retry(val message: String) : LedgerLearningRunResult
}

private fun Throwable.toSafeUsageMessage(): String {
    val message = message?.trim().orEmpty()
    return message.takeIf {
        it.length <= 160 && it.contains(Regex("未配置|API Key|模型|HTTPS|超时|限流|权限|余额|网络|连接|TLS|JSON"))
    } ?: "修正学习请求失败"
}
