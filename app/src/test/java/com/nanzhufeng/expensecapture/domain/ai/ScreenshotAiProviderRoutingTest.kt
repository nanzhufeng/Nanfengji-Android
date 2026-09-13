package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingTest {
    @Test
    fun automaticScreenshotRoutePrioritizesDomesticChineseTransactionModel() {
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
