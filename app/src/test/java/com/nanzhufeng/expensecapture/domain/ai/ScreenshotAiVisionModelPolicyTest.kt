package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotAiVisionModelPolicyTest {
    @Test
    fun openRouterCatalogKeepsOnlyApprovedDailyModelsInPresetOrder() {
        assertEquals(
            listOf("openai/gpt-6-luna", "anthropic/claude-haiku-5.5", "anthropic/claude-sonnet-5.5"),
            ScreenshotAiVisionModelPolicy.filter(
                ScreenshotAiProviderId.OPEN_ROUTER,
                listOf("unused/text-model", "anthropic/claude-sonnet-5.5", "openai/gpt-6-luna",
                    "unused/image-model", "anthropic/claude-haiku-5.5", "openai/gpt-6-luna")
            )
        )
    }

    @Test
    fun modelCatalogKeepsOnlyTheTwoUserApprovedZhipuModels() {
        assertEquals(
            listOf("deepseek-flash"),
            ScreenshotAiVisionModelPolicy.filter(
                ScreenshotAiProviderId.DEEPSEEK,
                listOf("deepseek-flash", "deepseek-v4-pro")
            )
        )
        assertEquals(
            listOf("glm-5.3", "glm-5.3-flash"),
            ScreenshotAiVisionModelPolicy.filter(
                ScreenshotAiProviderId.QWEN,
                listOf("glm-4.5", "glm-5.3", "glm-5.3-flash", "glm-5v-turbo", "glm-4.6v-flash")
            )
        )
    }

    @Test
    fun presentationShowsVendorNameAndExactModelId() {
        assertEquals(
            "DeepSeek · V4.1 Flash（API: deepseek-flash）",
            ScreenshotAiVisionModelPolicy.displayName(ScreenshotAiProviderId.DEEPSEEK, "deepseek-flash")
        )
        assertEquals(
            "智谱 · GLM-5.3 Flash（glm-5.3-flash）",
            ScreenshotAiVisionModelPolicy.displayName(ScreenshotAiProviderId.QWEN, "glm-5.3-flash")
        )
    }
}
