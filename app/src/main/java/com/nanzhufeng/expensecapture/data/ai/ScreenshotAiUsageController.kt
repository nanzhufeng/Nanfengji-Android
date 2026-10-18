package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.AiUsageDao
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import kotlinx.coroutines.flow.Flow

/**
 * 模型调用账本的唯一入口：每次截图任务与余额查询均按 App、任务、供应商、模型、token、金额落库。
 * 这里不保存密钥或请求正文；密钥仍只在 Android Keystore。
 */
class ScreenshotAiUsageController(
    private val settings: SecureScreenshotAiSettings,
    private val registry: ScreenshotAiProviderRegistry,
    private val usageDao: AiUsageDao,
    private val correctionLearningDao: CorrectionLearningDao? = null,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    val usageCount: Flow<Int> = usageDao.observeCount()

    /** 调用账本是完整历史，不在读取层截断为“最近五条”或“最近一百条”。 */
    val usageHistory: Flow<List<AiUsageEntity>> = usageDao.observeAll()
    /** 本地修正事件与真实调用账本分开读取，UI 可在同一入口诚实展示两类事实。 */
    val correctionLearningHistory: Flow<List<CorrectionLearningEventEntity>>? =
        correctionLearningDao?.observeRecentEvents(100)

    suspend fun refreshBalance(providerId: ScreenshotAiProviderId): ScreenshotAiProviderResult {
        val startedAt = nowMillis()
        val config = settings.config(providerId)
        val result = registry.provider(providerId).queryBalance(config, settings.apiKey(providerId))
        val usage = (result as? ScreenshotAiProviderResult.Success)?.usage
        val status = when (result) {
            is ScreenshotAiProviderResult.Success -> "SUCCESS"
            is ScreenshotAiProviderResult.NotConfigured -> "NOT_CONFIGURED"
            is ScreenshotAiProviderResult.UnsupportedInput -> "UNSUPPORTED_INPUT"
            is ScreenshotAiProviderResult.Failure -> "FAILURE"
        }
        val error = when (result) {
            is ScreenshotAiProviderResult.Success -> ""
            is ScreenshotAiProviderResult.NotConfigured -> result.message
            is ScreenshotAiProviderResult.UnsupportedInput -> result.message
            is ScreenshotAiProviderResult.Failure -> result.message
        }
        usageDao.insert(
            AiUsageEntity(
                captureKey = "balance:${providerId.name}:${startedAt}",
                applicationId = "nanfengji-android",
                taskType = "balance_query",
                providerId = providerId,
                model = config.model,
                inputTokens = usage?.inputTokens,
                outputTokens = usage?.outputTokens,
                costAmount = usage?.costAmount,
                providerCurrency = usage?.currency,
                balance = usage?.balance,
                status = status,
                errorMessage = error,
                createdAt = startedAt,
                completedAt = nowMillis()
            )
        )
        return result
    }
}
