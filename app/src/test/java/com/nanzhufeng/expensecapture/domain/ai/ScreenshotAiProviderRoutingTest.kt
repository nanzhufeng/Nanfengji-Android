package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingTest {
    @Test fun disabledChannelsAndUnknownSavedRouterConfigurationAreNeverOverwritten() {
        val disabled = ScreenshotAiProviderConfig(ScreenshotAiProviderId.OPEN_ROUTER, false, ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL, "openai/gpt-6-luna")
        assertTrue(ScreenshotAiProviderRouting.captureCandidates(listOf(disabled)).isEmpty())
        val custom = disabled.copy(enabled = true, model = "user-saved-model", baseUrl = "https://custom.invalid/v1")
        assertEquals(listOf(custom), ScreenshotAiProviderRouting.captureCandidates(listOf(custom)))
    }

    @Test fun fiveModelCapturePlanUsesIndependentServiceThenCheapBackupsAndSonnetLast() {
        val configs = listOf(
            ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, ScreenshotAiModelPresets.DEEPSEEK_BASE_URL, "deepseek-flash"),
            ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, ScreenshotAiModelPresets.ZHIPU_BASE_URL, "glm-5.3-flash"),
            ScreenshotAiProviderConfig(ScreenshotAiProviderId.OPEN_ROUTER, true, ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL, "openai/gpt-6-luna")
        )
        val candidates = ScreenshotAiProviderRouting.captureCandidates(configs)
        assertEquals(listOf("deepseek-flash", "glm-5.3-flash", "openai/gpt-6-luna", "anthropic/claude-haiku-5.5", "anthropic/claude-sonnet-5.5"), candidates.map { it.model })
        assertEquals(3, candidates.count { it.providerId == ScreenshotAiProviderId.OPEN_ROUTER })
    }

    @Test
    fun screenshotProviderInventoryStartsWithRequestedDeepSeekService() {
        assertEquals(
            listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER),
            ScreenshotAiProviderRouting.providersFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Automatic
            )
        )
    }

    @Test
    fun automaticLearningRoutePrioritizesLongChineseAnalysis() {
        assertEquals(
            listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER),
            ScreenshotAiProviderRouting.providersFor(
                ScreenshotAiTask.LEDGER_LEARNING,
                ScreenshotAiModelSelection.Automatic
            )
        )
    }

    @Test
    fun legacyManualModelSelectionCannotBypassTheSharedFallbackRoute() {
        assertEquals(
            listOf(
                ScreenshotAiProviderId.DEEPSEEK,
                ScreenshotAiProviderId.QWEN,
                ScreenshotAiProviderId.OPEN_ROUTER
            ),
            ScreenshotAiProviderRouting.providersFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Specific("deepseek-v4-flash")
            )
        )
        assertTrue(ScreenshotAiProviderRouting.automaticSummary().contains("当前保存的模型"))
    }
}
