package com.nanzhufeng.expensecapture.domain.ai

/** AI 任务类型。截图录入与修正学习共用同一个模型选择，但自动路由可按任务取不同优先级。 */
enum class ScreenshotAiTask {
    SCREENSHOT_IMPORT,
    LEDGER_LEARNING
}

/**
 * 全 App 唯一的模型选择。具体模型表示用户明确覆盖自动规则；自动模式只会在已启用且已保存
 * API Key 的服务中串行尝试，绝不并行调用或把模型名交给第三方自动路由。
 */
sealed interface ScreenshotAiModelSelection {
    data object Automatic : ScreenshotAiModelSelection
    data class Specific(val presetId: String) : ScreenshotAiModelSelection
}

/**
 * 南枫记的模型路由表。顺序是产品规则而不是界面排序：
 * - 截图录入先用国内中文交易 OCR 更合适的千问 Plus，再以 DeepSeek Pro、Terra 兜底；
 * - 修正学习没有图片，优先千问 Max 的中文长文本，再 DeepSeek Pro、Terra。
 */
object ScreenshotAiProviderRouting {
    private val screenshotAutomaticOrder = listOf(
        "qwen-3-7-plus",
        "gpt-5-6-terra"
    )
    private val learningAutomaticOrder = listOf(
        "qwen-3-7-max",
        "deepseek-v4-pro",
        "gpt-5-6-terra"
    )

    fun modelsFor(
        task: ScreenshotAiTask,
        selection: ScreenshotAiModelSelection
    ): List<ScreenshotAiModelPreset> = when (selection) {
        ScreenshotAiModelSelection.Automatic -> automaticOrderFor(task)
            .mapNotNull(ScreenshotAiModelPresets::byId)
        is ScreenshotAiModelSelection.Specific -> ScreenshotAiModelPresets.byId(selection.presetId)?.let(::listOf).orEmpty()
    }

    fun automaticSummary(): String = "截图：千问 Plus → Terra；修正学习：千问 Max → DeepSeek Pro → Terra"

    fun displayName(selection: ScreenshotAiModelSelection): String = when (selection) {
        ScreenshotAiModelSelection.Automatic -> "自动"
        is ScreenshotAiModelSelection.Specific -> ScreenshotAiModelPresets.byId(selection.presetId)?.label ?: "自动"
    }

    fun summary(selection: ScreenshotAiModelSelection): String = when (selection) {
        ScreenshotAiModelSelection.Automatic -> automaticSummary()
        is ScreenshotAiModelSelection.Specific -> ScreenshotAiModelPresets.byId(selection.presetId)?.summary ?: automaticSummary()
    }

    private fun automaticOrderFor(task: ScreenshotAiTask): List<String> = when (task) {
        ScreenshotAiTask.SCREENSHOT_IMPORT -> screenshotAutomaticOrder
        ScreenshotAiTask.LEDGER_LEARNING -> learningAutomaticOrder
    }
}
