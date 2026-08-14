package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiTask
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer

/**
 * 个性化学习的唯一协调器。它只将已保存的修正差异批量交给用户已配置的模型，并把结果
 * 收敛为带商品关键词的本地规则；模型离线、失败或返回越界内容时，一律不影响记账。
 */
class LedgerLearningCoordinator(
    private val settings: SecureScreenshotAiSettings,
    private val registry: ScreenshotAiProviderRegistry,
    private val dao: LedgerLearningDao,
    private val categoryCatalog: suspend () -> CategoryRuntimeCatalog,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun processPending(): LedgerLearningRunResult {
        if (!settings.isLedgerLearningEnabled()) return LedgerLearningRunResult.Disabled
        val snapshot = ScreenshotAiProviderRouting
            .modelsFor(ScreenshotAiTask.LEDGER_LEARNING, settings.modelSelection())
            .firstNotNullOfOrNull { preset ->
                val providerId = ScreenshotAiModelPresets.providerIdFor(preset)
                settings.configs.value[providerId]
                    ?.takeIf { config -> config.enabled && settings.hasApiKey(providerId) }
                    ?.forRoutedPreset(preset)
            }
            ?: return LedgerLearningRunResult.WaitingForConfiguredModel
        val consentSince = settings.ledgerLearningConsentSince()
        val now = nowMillis()
        dao.excludePendingBefore(consentSince, now)
        val pending = dao.listPendingSince(consentSince, MAX_BATCH_SIZE)
        val corrections = pending.filter { row -> row.originalL1 != row.correctedL1 || row.originalL2 != row.correctedL2 }
        val nonCategoryIds = pending.minus(corrections.toSet()).map(LedgerLearningCorrectionEntity::id)
        if (nonCategoryIds.isNotEmpty()) dao.markProcessed(nonCategoryIds, "OBSERVED", nowMillis())
        if (corrections.isEmpty()) return LedgerLearningRunResult.NothingToLearn
        val result = registry.provider(snapshot.providerId).summarizeLedgerCorrections(
            config = snapshot,
            apiKey = settings.apiKey(snapshot.providerId),
            request = LedgerLearningAiRequest(
                categorySchema = categoryCatalog().promptSchema(),
                correctionSamples = corrections.toSafePromptSamples()
            )
        )
        val proposals = result.getOrElse { return LedgerLearningRunResult.Retry(it.message.orEmpty()) }
        val validRules = proposals.mapNotNull { proposal ->
            proposal.toRuleOrNull(corrections, categoryCatalog(), now)
        }
        for (rule in validRules) {
            dao.insertRule(rule)
        }
        dao.markProcessed(corrections.map(LedgerLearningCorrectionEntity::id), "ANALYZED", now)
        return LedgerLearningRunResult.Applied(validRules.size)
    }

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
            createdAt = now,
            updatedAt = now
        )
    }

    private companion object {
        const val MAX_BATCH_SIZE = 12
        const val MAX_KEYWORDS = 3
        const val MAX_RATIONALE_LENGTH = 180
    }
}

sealed interface LedgerLearningRunResult {
    data object Disabled : LedgerLearningRunResult
    data object WaitingForConfiguredModel : LedgerLearningRunResult
    data object NothingToLearn : LedgerLearningRunResult
    data class Applied(val ruleCount: Int) : LedgerLearningRunResult
    data class Retry(val message: String) : LedgerLearningRunResult
}
