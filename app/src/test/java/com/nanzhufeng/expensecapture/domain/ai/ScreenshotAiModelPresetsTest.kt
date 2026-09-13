package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiModelPresetsTest {
    @Test
    fun publicProvidersOfferOnlyTheCuratedUsefulModelChoices() {
        assertEquals(
            listOf("gpt-5-6-terra", "deepseek-v4.1-flash", "glm-5v-turbo"),
            ScreenshotAiModelPresets.selectableModels.map { it.id }
        )
        assertEquals(
            "openai/gpt-5.6-terra",
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER)
                .first { it.id == "gpt-5-6-terra" }
                .model
        )
        assertEquals(
            listOf("deepseek-flash"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).map { it.model }
        )
        assertEquals(
            listOf("glm-5v-turbo"),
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
        assertEquals(ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE, openRouter.inputMode)
        assertTrue(
            ScreenshotAiModelPresets.configurableProviderIds
                .flatMap(ScreenshotAiModelPresets::forProvider)
                .all { it.inputMode == ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE }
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
