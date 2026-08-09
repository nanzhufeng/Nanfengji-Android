package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiModelPresetsTest {
    @Test
    fun publicProvidersOfferDirectUsefulModelChoices() {
        assertEquals(
            listOf("qwen3-vl-plus", "qwen-vl-max"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).map { it.id }
        )
        assertEquals(
            listOf("deepseek-v4-flash", "deepseek-v4-pro"),
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).map { it.id }
        )
        assertTrue(
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER)
                .any { it.model == "openrouter/auto" }
        )
        assertFalse(ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.OPEN_ROUTER).isEmpty())
    }

    @Test
    fun presetSelectionProvidesTheModelEndpointAndInputModeTogether() {
        val qwen = ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).first()

        assertEquals("qwen3-vl-plus", qwen.model)
        assertEquals(ScreenshotAiModelPresets.QWEN_BASE_URL, qwen.baseUrl)
        assertEquals(ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE, qwen.inputMode)
    }

    @Test
    fun onlyActualExternalServicesAppearInTheConfigurableProviderList() {
        assertEquals(
            listOf(
                ScreenshotAiProviderId.QWEN,
                ScreenshotAiProviderId.DEEPSEEK,
                ScreenshotAiProviderId.OPEN_ROUTER
            ),
            ScreenshotAiModelPresets.configurableProviderIds
        )
        assertFalse(ScreenshotAiModelPresets.configurableProviderIds.contains(ScreenshotAiProviderId.NANFENG_AI))
    }
}
