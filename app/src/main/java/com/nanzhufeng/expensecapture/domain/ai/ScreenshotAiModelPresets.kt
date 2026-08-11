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

    fun forProvider(providerId: ScreenshotAiProviderId): List<ScreenshotAiModelPreset> = when (providerId) {
        ScreenshotAiProviderId.OPEN_ROUTER -> listOf(
            preset("openrouter-auto", "自动选择", "推荐 · 按任务自动路由", "openrouter/auto", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("gpt-5-6-sol", "OpenAI · GPT-5.6 Sol", "旗舰档 · 复杂专业分析", "openai/gpt-5.6-sol", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("gpt-5-6-terra", "OpenAI · GPT-5.6 Terra", "均衡档 · 能力与成本平衡", "openai/gpt-5.6-terra", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("gpt-5-6-luna", "OpenAI · GPT-5.6 Luna", "快速档 · 低成本高吞吐", "openai/gpt-5.6-luna", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("claude-fable-5", "Anthropic · Claude Fable 5", "最高能力档 · 长时间复杂任务", "anthropic/claude-fable-5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("claude-opus-5", "Anthropic · Claude Opus 5", "旗舰档 · 复杂推理与专业工作", "anthropic/claude-opus-5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("claude-sonnet-5", "Anthropic · Claude Sonnet 5", "均衡档 · 速度与智能平衡", "anthropic/claude-sonnet-5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("claude-haiku-4-5", "Anthropic · Claude Haiku 4.5", "快速档 · 低延迟", "anthropic/claude-haiku-4.5", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("deepseek-v4-pro-router", "DeepSeek · V4 Pro", "高能力档 · 复杂分析", "deepseek/deepseek-v4-pro", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("deepseek-v4-flash-router", "DeepSeek · V4 Flash", "快速档 · 成本与速度优先", "deepseek/deepseek-v4-flash", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-8-max", "Qwen · 3.8 Max", "最新最高能力档", "qwen/qwen3.8-max", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-7-max-router", "Qwen · 3.7 Max", "旗舰档 · 复杂推理", "qwen/qwen3.7-max", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-7-plus-router", "Qwen · 3.7 Plus", "均衡档 · 综合能力与成本平衡", "qwen/qwen3.7-plus", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-7-flash-router", "Qwen · 3.7 Flash", "快速档 · 低成本", "qwen/qwen3.7-flash", OPEN_ROUTER_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY)
        )
        ScreenshotAiProviderId.DEEPSEEK -> listOf(
            preset("deepseek-v4-pro", "DeepSeek V4 Pro", "高能力档 · 复杂分析优先", "deepseek-v4-pro", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("deepseek-v4-flash", "DeepSeek V4 Flash", "快速档 · 速度与成本优先", "deepseek-v4-flash", DEEPSEEK_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY)
        )
        ScreenshotAiProviderId.QWEN -> listOf(
            preset("qwen-3-7-max", "Qwen 3.7 Max", "旗舰档 · 复杂推理优先", "qwen3.7-max", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-7-plus", "Qwen 3.7 Plus", "均衡档 · 综合能力与成本平衡", "qwen3.7-plus", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY),
            preset("qwen-3-7-flash", "Qwen 3.7 Flash", "快速档 · 低成本", "qwen3.7-flash", QWEN_BASE_URL, ScreenshotAiInputMode.OCR_TEXT_ONLY)
        )
        ScreenshotAiProviderId.NANFENG_AI -> emptyList()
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
            ?: forProvider(config.providerId).firstOrNull()?.label.orEmpty()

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
