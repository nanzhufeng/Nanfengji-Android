package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.AiUsageDao
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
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
        val snapshot = ScreenshotAiProviderRouting
            .modelsFor(ScreenshotAiTask.LEDGER_LEARNING, settings.modelSelection())
            .firstNotNullOfOrNull { preset ->
                val providerId = ScreenshotAiModelPresets.providerIdFor(preset)
                settings.configs.value[providerId]
                    ?.takeIf { config -> config.enabled && settings.hasApiKey(providerId) }
                    ?.forRoutedPreset(preset)
            }
            ?: run {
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
        val startedAt = nowMillis()
        updateStatus(LedgerLearningStatusKind.PROCESSING, updatedAt = startedAt)
        val result = providerFor(snapshot.providerId).summarizeLedgerCorrections(
            config = snapshot,
            apiKey = settings.apiKey(snapshot.providerId),
            request = LedgerLearningAiRequest(
                categorySchema = categoryCatalog().promptSchema(),
                correctionSamples = corrections.toSafePromptSamples()
            )
        )
        val completedAt = nowMillis()
        val proposals = result.getOrElse { failure ->
            val message = failure.toSafeUsageMessage()
            recordUsage(snapshot, "FAILURE", message, startedAt, completedAt)
            updateStatus(LedgerLearningStatusKind.RETRYING, detail = message, updatedAt = completedAt)
            return LedgerLearningRunResult.Retry(failure.message.orEmpty())
        }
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
            recordUsage(snapshot, "NO_APPLICABLE_RULE", message, startedAt, completedAt)
            updateStatus(LedgerLearningStatusKind.RETAINED_FOR_MORE_EVIDENCE, updatedAt = completedAt)
            return LedgerLearningRunResult.RetainedForMoreEvidence
        }
        recordUsage(snapshot, "SUCCESS", "", startedAt, completedAt)
        updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = validRules.size, updatedAt = completedAt)
        return LedgerLearningRunResult.Applied(validRules.size)
    }

    private suspend fun processDurableEvents(eventDao: CorrectionLearningDao): LedgerLearningRunResult {
        val now = nowMillis()
        eventDao.recoverExpiredJobLeases(now)
        val snapshot = ScreenshotAiProviderRouting
            .modelsFor(ScreenshotAiTask.LEDGER_LEARNING, settings.modelSelection())
            .firstNotNullOfOrNull { preset ->
                val providerId = ScreenshotAiModelPresets.providerIdFor(preset)
                settings.configs.value[providerId]
                    ?.takeIf { config -> config.enabled && settings.hasApiKey(providerId) }
                    ?.forRoutedPreset(preset)
            }
            ?: run {
                val blockedEvents = eventDao.listAiRunnableEvents(MAX_BATCH_SIZE)
                blockedEvents.map(CorrectionLearningEventEntity::id)
                    .takeIf(List<Long>::isNotEmpty)
                    ?.let { ids -> eventDao.updateEventsForRun(ids, "BLOCKED_NO_MODEL", "等待已启用且已保存密钥的模型", null, nowMillis()) }
                blockedEvents.mapNotNull(CorrectionLearningEventEntity::jobId).takeIf(List<Long>::isNotEmpty)?.let { ids ->
                    eventDao.finishJobs(ids, "WAITING_FOR_MODEL", "等待已启用且已保存密钥的模型", null, null, "NO_MODEL", nowMillis())
                }
                updateStatus(LedgerLearningStatusKind.WAITING_FOR_MODEL)
                return LedgerLearningRunResult.WaitingForConfiguredModel
            }
        eventDao.requeueModelBlockedEvents(nowMillis())
        val candidates = eventDao.listAiRunnableEvents(MAX_BATCH_SIZE)
        val events = candidates.filter { event ->
            event.jobId == null || eventDao.claimJob(event.jobId, now, now + JOB_LEASE_MILLIS) == 1
        }
        if (events.isEmpty()) {
            updateStatus(LedgerLearningStatusKind.WAITING_FOR_ELIGIBLE_CORRECTION)
            return LedgerLearningRunResult.NothingToLearn
        }
        val corrections = events.map { event ->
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
        val startedAt = nowMillis()
        updateStatus(LedgerLearningStatusKind.PROCESSING, updatedAt = startedAt)
        val proposals = providerFor(snapshot.providerId).summarizeLedgerCorrections(
            config = snapshot,
            apiKey = settings.apiKey(snapshot.providerId),
            request = LedgerLearningAiRequest(categoryCatalog().promptSchema(), corrections.toSafePromptSamples())
        ).getOrElse { failure ->
            val message = failure.toSafeUsageMessage()
            val completedAt = nowMillis()
            val usageId = recordUsage(snapshot, "FAILURE", message, startedAt, completedAt)
            eventDao.updateEventsForRun(events.map(CorrectionLearningEventEntity::id), "QUEUED", message, usageId, completedAt)
            eventDao.finishJobs(
                events.mapNotNull(CorrectionLearningEventEntity::jobId), "RETRY", message,
                completedAt + RETRY_BACKOFF_MILLIS, usageId, "REQUEST_FAILURE", completedAt
            )
            updateStatus(LedgerLearningStatusKind.RETRYING, detail = message)
            return LedgerLearningRunResult.Retry(failure.message.orEmpty())
        }
        val finishedAt = nowMillis()
        val catalog = categoryCatalog()
        val aiRules = proposals.mapNotNull { proposal -> proposal.toRuleOrNull(corrections, catalog, finishedAt) }
        val aiAcceptedIds = aiRules.flatMap { rule ->
            rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull)
        }.toSet()
        // 两条同商户、同商品语义且指向同一分类的修正已经是足够的低风险证据。
        // 模型只作为更宽泛规则的归纳器，不能因为它对一批样本选择沉默而无限期阻塞这类窄规则。
        val localTwoSampleRules = corrections
            .filterNot { it.id in aiAcceptedIds }
            .toTwoSampleLocalRules(catalog, finishedAt)
        val validRules = aiRules + localTwoSampleRules
        for (rule in validRules) dao.insertRule(rule)
        val acceptedIds = validRules.flatMap { rule -> rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull) }.distinct()
        val usageStatus = if (validRules.isEmpty()) "NO_APPLICABLE_RULE" else "SUCCESS"
        val usageMessage = if (validRules.isEmpty()) "模型未生成可用分类规则，样本已保留" else ""
        val usageId = recordUsage(snapshot, usageStatus, usageMessage, startedAt, finishedAt)
        if (aiAcceptedIds.isNotEmpty()) {
            eventDao.updateEventsForRun(aiAcceptedIds.toList(), "ANALYZED", "模型已生成个人分类规则", usageId, finishedAt)
        }
        val localAcceptedIds = localTwoSampleRules.flatMap { rule ->
            rule.sourceCorrectionIds.split(',').mapNotNull(String::toLongOrNull)
        }.distinct()
        if (localAcceptedIds.isNotEmpty()) {
            eventDao.updateEventsForRun(localAcceptedIds, "ANALYZED", "两条相同修正已生成本地规则", usageId, finishedAt)
        }
        val remaining = events.map(CorrectionLearningEventEntity::id).filterNot(acceptedIds::contains)
        if (remaining.isNotEmpty()) eventDao.updateEventsForRun(remaining, "RETAINED_FOR_MORE_EVIDENCE", usageMessage.ifBlank { "等待更多一致修正" }, usageId, finishedAt)
        eventDao.finishJobs(
            events.mapNotNull(CorrectionLearningEventEntity::jobId), "COMPLETED",
            if (validRules.isEmpty()) usageMessage else "已完成 AI 归纳", null, usageId, "", finishedAt
        )
        if (validRules.isEmpty()) {
            updateStatus(LedgerLearningStatusKind.RETAINED_FOR_MORE_EVIDENCE, updatedAt = finishedAt)
            return LedgerLearningRunResult.RetainedForMoreEvidence
        }
        updateStatus(LedgerLearningStatusKind.APPLIED, ruleCount = validRules.size, updatedAt = finishedAt)
        return LedgerLearningRunResult.Applied(validRules.size)
    }

    private suspend fun recordUsage(
        config: ScreenshotAiProviderConfig,
        status: String,
        errorMessage: String,
        startedAt: Long,
        completedAt: Long
    ): Long = usageDao.insert(
            AiUsageEntity(
                captureKey = "ledger-learning:$startedAt",
                applicationId = "nanfengji-android",
                taskType = LEDGER_LEARNING_TASK_TYPE,
                analysisIdentity = LEDGER_LEARNING_AUDIT_VERSION,
                providerId = config.providerId,
                model = config.model,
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
        catalog: CategoryRuntimeCatalog,
        now: Long
    ): List<PersonalCategoryRuleEntity> = groupBy { correction ->
        LocalRuleEvidenceKey(
            normalizedMerchant = correction.normalizedMerchant,
            l1 = correction.correctedL1,
            l2 = correction.correctedL2
        )
    }.mapNotNull { (key, sources) ->
        if (key.normalizedMerchant.isBlank() || sources.size < REQUIRED_CONSISTENT_CORRECTIONS) return@mapNotNull null
        val choice = catalog.resolveLabel("${key.l1.label}/${key.l2}") ?: return@mapNotNull null
        if (choice.l1 != key.l1 || choice.l2 != key.l2) return@mapNotNull null
        val commonKeywords = sources
            .map { source -> source.productSemantic.toLearningKeywords().toSet() }
            .reduce { common, next -> common.intersect(next) }
            .filter { keyword -> keyword.length >= 2 }
            .take(MAX_KEYWORDS)
        if (commonKeywords.size < MIN_LOCAL_RULE_KEYWORDS) return@mapNotNull null
        PersonalCategoryRuleEntity(
            normalizedMerchant = key.normalizedMerchant,
            requiredKeywords = commonKeywords.joinToString("\u001F"),
            l1Category = key.l1,
            l2Category = key.l2,
            rationale = "两条相同修正已形成窄规则",
            sourceCorrectionIds = sources.joinToString(",") { it.id.toString() },
            status = "ACTIVE",
            evidenceCount = sources.size,
            createdAt = now,
            updatedAt = now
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
