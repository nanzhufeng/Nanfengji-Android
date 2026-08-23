package com.nanzhufeng.expensecapture.data.ai

/**
 * 修正学习的本地运行状态。它不属于模型调用账本：只有真正向服务商发出的请求才进入调用记录。
 * 状态仅保存可执行诊断，不保存账单、样本、模型原文或密钥。
 */
enum class LedgerLearningStatusKind(val userMessage: String) {
    NOT_STARTED("尚未产生可学习的自动截图分类修正"),
    DISABLED("修正学习已关闭"),
    WAITING_FOR_MODEL("等待已启用且已保存密钥的模型"),
    WAITING_FOR_ELIGIBLE_CORRECTION("等待自动录入账单的分类修正"),
    PROCESSING("正在生成分类规则"),
    APPLIED("已生成规则，后续自动录入会尝试匹配"),
    RETAINED_FOR_MORE_EVIDENCE("本次未生成可靠规则，样本已保留，后续修正会再次归纳"),
    RETRYING("模型请求失败，保留样本并按网络条件重试")
}

data class LedgerLearningStatus(
    val kind: LedgerLearningStatusKind,
    val updatedAt: Long,
    val ruleCount: Int = 0,
    val detail: String = ""
) {
    fun userSummary(): String = when (kind) {
        LedgerLearningStatusKind.APPLIED -> "已生成 $ruleCount 条规则，后续自动录入会尝试匹配"
        LedgerLearningStatusKind.RETRYING -> detail.ifBlank { kind.userMessage }
        else -> kind.userMessage
    }
}

interface LedgerLearningSettings {
    val configs: kotlinx.coroutines.flow.StateFlow<Map<com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId, com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig>>

    fun isLedgerLearningEnabled(): Boolean
    fun isPersonalCategoryMemoryEnabled(): Boolean
    fun ledgerLearningConsentSince(): Long
    fun modelSelection(): com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection
    fun hasApiKey(providerId: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId): Boolean
    fun apiKey(providerId: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId): String?
    fun updateLedgerLearningStatus(status: LedgerLearningStatus)
}
