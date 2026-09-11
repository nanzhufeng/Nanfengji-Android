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
 * - 截图录入和修正学习均优先 DeepSeek V4.1 Flash，再串行回退到原有已配置服务。
 */
object ScreenshotAiProviderRouting {
    private val screenshotAutomaticOrder = listOf(
        "deepseek-v4-flash",
        "glm-5-3-flash",
        "gpt-5-6-terra"
    )
    private val learningAutomaticOrder = listOf(
        "deepseek-v4-flash",
        "glm-5-3-flash",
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

    fun automaticSummary(): String = "截图与修正学习：DeepSeek V4.1 Flash → 智谱 GLM-5.3 Flash → Terra"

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
