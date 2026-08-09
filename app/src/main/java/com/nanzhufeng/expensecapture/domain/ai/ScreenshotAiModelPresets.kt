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
    const val CUSTOM_ID = "custom"

    /** 只有实际存在且允许用户配置的外部服务才进入设置入口。 */
    val configurableProviderIds: List<ScreenshotAiProviderId> = listOf(
        ScreenshotAiProviderId.QWEN,
        ScreenshotAiProviderId.DEEPSEEK,
        ScreenshotAiProviderId.OPEN_ROUTER
    )

    fun forProvider(providerId: ScreenshotAiProviderId): List<ScreenshotAiModelPreset> = when (providerId) {
        ScreenshotAiProviderId.QWEN -> listOf(
            preset("qwen3-vl-plus", "Qwen3-VL Plus", "推荐 · 图文账单", "qwen3-vl-plus", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
            preset("qwen-vl-max", "Qwen-VL Max", "准确优先 · 图文账单", "qwen-vl-max", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE)
        )
        ScreenshotAiProviderId.DEEPSEEK -> listOf(
            preset("deepseek-v4-flash", "DeepSeek V4 Flash", "推荐 · 快速文本判断", "deepseek-v4-flash", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("deepseek-v4-pro", "DeepSeek V4 Pro", "复杂规则 · 文本判断", "deepseek-v4-pro", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY)
        )
        ScreenshotAiProviderId.OPEN_ROUTER -> listOf(
            preset("openrouter-auto", "自动选择", "推荐 · 按任务自动路由", "openrouter/auto", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("gemini-3-flash", "Gemini 3 Flash", "快速视觉判断", "google/gemini-3-flash-preview", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE),
            preset("gpt-5-mini", "GPT-5 mini", "结构化优先", "openai/gpt-5-mini", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE)
        )
        ScreenshotAiProviderId.NANFENG_AI -> emptyList()
    }

    fun selectedPresetId(config: ScreenshotAiProviderConfig): String =
        forProvider(config.providerId)
            .firstOrNull { preset -> preset.model == config.model && preset.baseUrl == config.baseUrl }
            ?.id
            ?: CUSTOM_ID

    fun displayModel(config: ScreenshotAiProviderConfig): String =
        forProvider(config.providerId)
            .firstOrNull { preset -> preset.model == config.model && preset.baseUrl == config.baseUrl }
            ?.label
            ?: config.model.ifBlank { "未选择模型" }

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
