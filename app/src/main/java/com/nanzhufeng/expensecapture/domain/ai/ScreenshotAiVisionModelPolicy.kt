package com.nanzhufeng.expensecapture.domain.ai

/** 截图模型设置只呈现用户确认保留的型号，服务端返回的其它历史型号不进入选框。 */
object ScreenshotAiVisionModelPolicy {
    fun filter(providerId: ScreenshotAiProviderId, modelIds: List<String>): List<String> = when (providerId) {
        ScreenshotAiProviderId.DEEPSEEK -> modelIds.filter { it == "deepseek-flash" }
        ScreenshotAiProviderId.QWEN -> modelIds.filter(::isApprovedZhipuModel)
        ScreenshotAiProviderId.OPEN_ROUTER -> ScreenshotAiModelPresets.forProvider(providerId)
            .map { it.model }
            .filter(modelIds.toSet()::contains)
        ScreenshotAiProviderId.NANFENG_AI -> emptyList()
    }

    private fun isApprovedZhipuModel(modelId: String): Boolean = modelId.lowercase() in setOf(
        "glm-5.3",
        "glm-5.3-flash"
    )

    fun displayName(providerId: ScreenshotAiProviderId, modelId: String): String = when (providerId) {
        ScreenshotAiProviderId.DEEPSEEK -> when (modelId) {
            "deepseek-flash" -> "DeepSeek · V4.1 Flash（API: deepseek-flash）"
            else -> "DeepSeek · $modelId（$modelId）"
        }
        ScreenshotAiProviderId.QWEN -> when (modelId) {
            "glm-5.3" -> "智谱 · GLM-5.3（glm-5.3）"
            "glm-5.3-flash" -> "智谱 · GLM-5.3 Flash（glm-5.3-flash）"
            else -> "智谱 · $modelId（$modelId）"
        }
        ScreenshotAiProviderId.OPEN_ROUTER -> ScreenshotAiModelPresets.forProvider(providerId)
            .firstOrNull { it.model == modelId }?.label ?: "OpenRouter · $modelId"
        ScreenshotAiProviderId.NANFENG_AI -> modelId
    }
}
