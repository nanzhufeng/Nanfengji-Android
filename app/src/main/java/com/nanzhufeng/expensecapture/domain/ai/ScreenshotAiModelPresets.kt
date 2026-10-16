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
        ScreenshotAiProviderId.DEEPSEEK,
        ScreenshotAiProviderId.QWEN,
        ScreenshotAiProviderId.OPEN_ROUTER
    )

    /**
     * 设置页只保留真正会服务南枫记日常任务的模型。自动是应用自己的路由规则，
     * 不是把请求交给第三方的「auto」模型，因此不在这里作为一个外部模型出现。
     */
    val selectableModels: List<ScreenshotAiModelPreset> = listOf(
        preset("deepseek-v4.1-flash", "DeepSeek · V4.1 Flash（API: deepseek-flash）", "读取截图并结构化分类，按采集回退顺序调用", "deepseek-flash", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
        preset("glm-5v-turbo", "智谱 · GLM-5V Turbo", "图文截图理解与结构化分类", "glm-5v-turbo", ZHIPU_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
        preset("gpt-6-luna", "OpenAI · GPT-6 Luna", "快速截图核对、交易字段整理", "openai/gpt-6-luna", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
        preset("claude-haiku-5.5", "Claude Haiku 5.5", "快速低成本的图片识别备用", "anthropic/claude-haiku-5.5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
        preset("claude-sonnet-5.5", "Claude Sonnet 5.5", "复杂图片与字段校验的最终备用", "anthropic/claude-sonnet-5.5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE)
    )

    fun forProvider(providerId: ScreenshotAiProviderId): List<ScreenshotAiModelPreset> =
        selectableModels.filter { preset -> providerIdFor(preset) == providerId }

    fun byId(id: String): ScreenshotAiModelPreset? = selectableModels.firstOrNull { it.id == id }

    fun providerIdFor(preset: ScreenshotAiModelPreset): ScreenshotAiProviderId = when (preset.baseUrl) {
        OPEN_ROUTER_BASE_URL -> ScreenshotAiProviderId.OPEN_ROUTER
        DEEPSEEK_BASE_URL -> ScreenshotAiProviderId.DEEPSEEK
        ZHIPU_BASE_URL -> ScreenshotAiProviderId.QWEN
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

    const val ZHIPU_BASE_URL = "https://open.bigmodel.cn/api/paas/v4"
    const val DEEPSEEK_BASE_URL = "https://api.deepseek.com"
    const val OPEN_ROUTER_BASE_URL = "https://openrouter.ai/api/v1"
}
