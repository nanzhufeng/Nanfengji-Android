package com.nanzhufeng.expensecapture.domain.ai

enum class ScreenshotAiTask { SCREENSHOT_IMPORT, LEDGER_LEARNING }

/** 仅为读取旧设置保留；自动录入和修正学习不再允许它改变服务回退顺序。 */
sealed interface ScreenshotAiModelSelection {
    data object Automatic : ScreenshotAiModelSelection
    data class Specific(val presetId: String) : ScreenshotAiModelSelection
}

/** 顺序只决定先尝试哪个服务，不能用预设型号覆盖用户保存的模型、地址或输入模式。 */
object ScreenshotAiProviderRouting {
    fun providersFor(task: ScreenshotAiTask): List<ScreenshotAiProviderId> = listOf(
        ScreenshotAiProviderId.DEEPSEEK,
        ScreenshotAiProviderId.QWEN,
        ScreenshotAiProviderId.OPEN_ROUTER
    )

    /** 旧版本保存的单模型偏好必须不能把用户锁回旧平台。 */
    fun providersFor(
        task: ScreenshotAiTask,
        @Suppress("UNUSED_PARAMETER") legacySelection: ScreenshotAiModelSelection
    ): List<ScreenshotAiProviderId> = providersFor(task)

    fun automaticSummary(): String = "截图与修正学习：DeepSeek → 智谱 → OpenRouter；使用各平台当前保存的模型"

    fun displayName(@Suppress("UNUSED_PARAMETER") selection: ScreenshotAiModelSelection): String = "自动"

    fun summary(@Suppress("UNUSED_PARAMETER") selection: ScreenshotAiModelSelection): String = automaticSummary()
}
