package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingTest {
    @Test
    fun automaticScreenshotRoutePrioritizesDomesticChineseTransactionModel() {
        assertEquals(
            listOf("qwen-3-7-plus", "gpt-5-6-terra"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Automatic
            ).map { it.id }
        )
    }

    @Test
    fun automaticLearningRoutePrioritizesLongChineseAnalysis() {
        assertEquals(
            listOf("qwen-3-7-max", "deepseek-v4-pro", "gpt-5-6-terra"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.LEDGER_LEARNING,
                ScreenshotAiModelSelection.Automatic
            ).map { it.id }
        )
    }

    @Test
    fun manualModelOverridesBothAutomaticRoutesWithoutHiddenFallback() {
        assertEquals(
            listOf("deepseek-v4-pro"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Specific("deepseek-v4-pro")
            ).map { it.id }
        )
        assertTrue(ScreenshotAiProviderRouting.automaticSummary().contains("千问 Plus"))
    }
}
