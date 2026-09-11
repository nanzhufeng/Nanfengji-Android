package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiModelPresetsTest {
    @Test
    fun publicProvidersOfferOnlyTheCuratedUsefulModelChoices() {
        assertEquals(
            listOf("gpt-5-6-terra", "deepseek-v4-flash", "glm-5-3-flash", "glm-5-3"),
            ScreenshotAiModelPresets.selectableModels.map { it.id }
        )
        assertEquals(
            "openai/gpt-5.6-terra",
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER)
                .first { it.id == "gpt-5-6-terra" }
                .model
        )
        assertEquals(
            listOf("deepseek-v4-flash"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).map { it.model }
        )
        assertEquals(
            listOf("glm-5.3-flash", "glm-5.3"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).map { it.model }
        )
        assertEquals("智谱", ScreenshotAiProviderId.QWEN.displayName)
        assertTrue(ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).isNotEmpty())
    }

    @Test
    fun presetSelectionProvidesTheModelEndpointAndInputModeTogether() {
        val openRouter = ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).first()

        assertEquals("openai/gpt-5.6-terra", openRouter.model)
        assertEquals(ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL, openRouter.baseUrl)
        assertEquals(ScreenshotAiInputMode.OCR_TEXT_ONLY, openRouter.inputMode)
        assertTrue(
            ScreenshotAiModelPresets.configurableProviderIds
                .flatMap(ScreenshotAiModelPresets::forProvider)
                .all { it.inputMode == ScreenshotAiInputMode.OCR_TEXT_ONLY }
        )
    }

    @Test
    fun onlyActualExternalServicesAppearInTheConfigurableProviderList() {
        assertEquals(
            listOf(
                ScreenshotAiProviderId.OPEN_ROUTER,
                ScreenshotAiProviderId.DEEPSEEK,
                ScreenshotAiProviderId.QWEN
            ),
            ScreenshotAiModelPresets.configurableProviderIds
        )
        assertFalse(ScreenshotAiModelPresets.configurableProviderIds.contains(ScreenshotAiProviderId.NANFENG_AI))
    }
}
