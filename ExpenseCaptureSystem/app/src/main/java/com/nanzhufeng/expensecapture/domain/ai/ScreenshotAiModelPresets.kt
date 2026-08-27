package com.nanzhufeng.expensecapture.domain.ai

/**
 * 截图入账的模型选择以少量可直接使用的预设为主。
 * 预设只提供模型、官方兼容地址与保守输入模式；密钥始终由用户在本机填写。
 */
data class ScreenshotAiModelPreset(
    val id: String,
    val label: String,
    val summary: String,
    val model: String,
    val baseUrl: String,
    val inputMode: ScreenshotAiInputMode
)

object ScreenshotAiModelPresets {
    /** 只有实际存在且允许用户配置的外部服务才进入设置入口。 */
    val configurableProviderIds: List<ScreenshotAiProviderId> = listOf(
        ScreenshotAiProviderId.OPEN_ROUTER,
        ScreenshotAiProviderId.DEEPSEEK,
        ScreenshotAiProviderId.QWEN
    )

    /**
     * 设置页只保留真正会服务南枫记日常任务的模型。自动是应用自己的路由规则，
     * 不是把请求交给第三方的「auto」模型，因此不在这里作为一个外部模型出现。
     */
    val selectableModels: List<ScreenshotAiModelPreset> = listOf(
        preset("gpt-5-6-terra", "OpenAI · GPT-5.6 Terra", "复杂截图核对、疑难交易字段整理", "openai/gpt-5.6-terra", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
        preset("deepseek-v4-pro", "DeepSeek · V4 Pro", "修正学习、OCR 文本后的复杂分类与结构化分析", "deepseek-v4-pro", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
        preset("qwen-3-7-max", "千问 · Qwen 3.7 Max", "中文长文本、修正学习与分类建议", "qwen3.7-max", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
        preset("qwen-3-7-plus", "千问 · Qwen 3.7 Plus", "中文交易 OCR 整理、日常截图录入", "qwen3.7-plus", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY)
    )

    fun forProvider(providerId: ScreenshotAiProviderId): List<ScreenshotAiModelPreset> =
        selectableModels.filter { preset -> providerIdFor(preset) == providerId }

    fun byId(id: String): ScreenshotAiModelPreset? = selectableModels.firstOrNull { it.id == id }

    fun providerIdFor(preset: ScreenshotAiModelPreset): ScreenshotAiProviderId = when (preset.baseUrl) {
        OPEN_ROUTER_BASE_URL -> ScreenshotAiProviderId.OPEN_ROUTER
        DEEPSEEK_BASE_URL -> ScreenshotAiProviderId.DEEPSEEK
        QWEN_BASE_URL -> ScreenshotAiProviderId.QWEN
        else -> error("未注册的模型服务地址")
    }

    fun selectedPresetId(config: ScreenshotAiProviderConfig): String =
        forProvider(config.providerId)
            .firstOrNull { preset -> preset.model == config.model && preset.baseUrl == config.baseUrl }
            ?.id
            ?: forProvider(config.providerId).firstOrNull()?.id.orEmpty()

    fun displayModel(config: ScreenshotAiProviderConfig): String =
        forProvider(config.providerId)
            .firstOrNull { preset -> preset.model == config.model && preset.baseUrl == config.baseUrl }
            ?.label
            ?: config.model

    private fun preset(
        id: String,
        label: String,
        summary: String,
        model: String,
        baseUrl: String,
        inputMode: ScreenshotAiInputMode
    ) = ScreenshotAiModelPreset(id, label, summary, model, baseUrl, inputMode)

    const val QWEN_BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1"
    const val DEEPSEEK_BASE_URL = "https://api.deepseek.com"
    const val OPEN_ROUTER_BASE_URL = "https://openrouter.ai/api/v1"
}
