package com.nanzhufeng.expensecapture.domain.ai

enum class ScreenshotAiTask { SCREENSHOT_IMPORT, LEDGER_LEARNING }

/** 仅为读取旧设置保留；自动录入和修正学习不再允许它改变服务回退顺序。 */
sealed interface ScreenshotAiModelSelection {
    data object Automatic : ScreenshotAiModelSelection
    data class Specific(val presetId: String) : ScreenshotAiModelSelection
}

/** 截图采用明确的五模型候选；自定义地址/型号及持久配置不改写，学习沿用已保存模型。 */
object ScreenshotAiProviderRouting {
    fun providersFor(task: ScreenshotAiTask): List<ScreenshotAiProviderId> = when (task) {
        ScreenshotAiTask.SCREENSHOT_IMPORT -> listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER)
        ScreenshotAiTask.LEDGER_LEARNING -> listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER)
    }

    /** Full screenshot model plan. Provider-level inventory alone is not the model chain. */
    const val HAIKU_MODEL = "anthropic/claude-haiku-5.5"
    const val LUNA_MODEL = "openai/gpt-6-luna"
    const val SONNET_MODEL = "anthropic/claude-sonnet-5.5"
    private val managedRouterModels = setOf(HAIKU_MODEL, LUNA_MODEL, SONNET_MODEL)

    fun captureCandidates(configs: List<ScreenshotAiProviderConfig>): List<ScreenshotAiProviderConfig> {
        val available = configs.filter { it.enabled }.associateBy { it.providerId }
        val router = available[ScreenshotAiProviderId.OPEN_ROUTER]
        val managedRouter = router?.takeIf {
            it.baseUrl.trimEnd('/') == ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL && it.model in managedRouterModels
        }
        // Unknown saved model/endpoint remains exactly as configured; never send a
        // new model name to an unrelated custom service or change persisted settings.
        fun routed(model: String) = managedRouter?.copy(model = model, inputMode = ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE)
        return listOfNotNull(
            available[ScreenshotAiProviderId.DEEPSEEK],
            available[ScreenshotAiProviderId.QWEN],
            routed(LUNA_MODEL) ?: router,
            routed(HAIKU_MODEL),
            routed(SONNET_MODEL)
        ).distinctBy { Triple(it.providerId, it.baseUrl, it.model) }
    }

    /** Equal complete-response ceiling: priority must not penalize early models. */
    fun responseBudgetMillis(@Suppress("UNUSED_PARAMETER") config: ScreenshotAiProviderConfig): Long = 30_000L

    fun captureSummary(): String = "DeepSeek → 智谱 → Luna → Haiku 5.5 → Sonnet 5.5（仅调用已启用且已配置密钥的服务）"

    /** 旧版本保存的单模型偏好必须不能把用户锁回旧平台。 */
    fun providersFor(
        task: ScreenshotAiTask,
        @Suppress("UNUSED_PARAMETER") legacySelection: ScreenshotAiModelSelection
    ): List<ScreenshotAiProviderId> = providersFor(task)

    fun automaticSummary(): String = "截图：${captureSummary()}；修正学习：DeepSeek → 智谱 → OpenRouter，使用当前保存的模型"

    fun displayName(@Suppress("UNUSED_PARAMETER") selection: ScreenshotAiModelSelection): String = "自动"

    fun summary(@Suppress("UNUSED_PARAMETER") selection: ScreenshotAiModelSelection): String = automaticSummary()
}
