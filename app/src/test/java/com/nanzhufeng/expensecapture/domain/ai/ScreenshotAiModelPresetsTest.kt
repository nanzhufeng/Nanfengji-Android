package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiModelPresetsTest {
    @Test
    fun publicProvidersOfferDirectUsefulModelChoices() {
        assertEquals(
            "openrouter/auto",
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).first().model
        )
        assertEquals(
            "openai/gpt-5.6-terra",
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER)
                .first { it.id == "gpt-5-6-terra" }
                .model
        )
        assertEquals(
            listOf("deepseek-v4-pro", "deepseek-v4-flash"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).map { it.model }
        )
        assertEquals(
            listOf("qwen3.7-max", "qwen3.7-plus", "qwen3.7-flash"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).map { it.model }
        )
        assertTrue(ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).isNotEmpty())
    }

    @Test
    fun presetSelectionProvidesTheModelEndpointAndInputModeTogether() {
        val openRouter = ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).first()

        assertEquals("openrouter/auto", openRouter.model)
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
