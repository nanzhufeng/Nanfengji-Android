package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingTest {
    @Test
    fun automaticScreenshotRoutePrioritizesDomesticChineseTransactionModel() {
        assertEquals(
            listOf("deepseek-v4-flash", "glm-5-3-flash", "gpt-5-6-terra"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Automatic
            ).map { it.id }
        )
    }

    @Test
    fun automaticLearningRoutePrioritizesLongChineseAnalysis() {
        assertEquals(
            listOf("deepseek-v4-flash", "glm-5-3-flash", "gpt-5-6-terra"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.LEDGER_LEARNING,
                ScreenshotAiModelSelection.Automatic
            ).map { it.id }
        )
    }

    @Test
    fun manualModelOverridesBothAutomaticRoutesWithoutHiddenFallback() {
        assertEquals(
            listOf("deepseek-v4-flash"),
            ScreenshotAiProviderRouting.modelsFor(
                ScreenshotAiTask.SCREENSHOT_IMPORT,
                ScreenshotAiModelSelection.Specific("deepseek-v4-flash")
            ).map { it.id }
        )
        assertTrue(ScreenshotAiProviderRouting.automaticSummary().contains("GLM-5.3 Flash"))
    }
}
