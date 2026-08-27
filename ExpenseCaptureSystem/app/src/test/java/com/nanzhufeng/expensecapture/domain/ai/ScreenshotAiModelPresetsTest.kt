package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiModelPresetsTest {
    @Test
    fun publicProvidersOfferOnlyTheCuratedUsefulModelChoices() {
        assertEquals(
            listOf("gpt-5-6-terra", "deepseek-v4-pro", "qwen-3-7-max", "qwen-3-7-plus"),
            ScreenshotAiModelPresets.selectableModels.map { it.id }
        )
        assertEquals(
            "openai/gpt-5.6-terra",
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER)
                .first { it.id == "gpt-5-6-terra" }
                .model
        )
        assertEquals(
            listOf("deepseek-v4-pro"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).map { it.model }
        )
        assertEquals(
            listOf("qwen3.7-max", "qwen3.7-plus"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).map { it.model }
        )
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
