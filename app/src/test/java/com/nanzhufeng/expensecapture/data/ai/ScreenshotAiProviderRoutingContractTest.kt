package com.nanzhufeng.expensecapture.data.ai

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingContractTest {
    @Test
    fun screenshotCoordinatorUsesTheFixedSharedFallbackRouterWithoutASeparateSelectionRead() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiEnrichmentCoordinator.kt"
        ).readText()

        assertTrue(source.contains("ScreenshotAiProviderRouting.providersFor(ScreenshotAiTask.SCREENSHOT_IMPORT)"))
        assertFalse(source.contains("captureModelSelection()"))
        assertFalse(source.contains("captureProviderOrder"))
        assertFalse(source.contains("forRoutedPreset"))
        assertFalse(source.contains("model = preset.model"))
    }

    @Test
    fun screenshotProcessOnlyReadsTheLatestPerProviderSnapshot() {
        val settings = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/SecureScreenshotAiSettings.kt"
        ).readText()
        val provider = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiSettingsProvider.kt"
        ).readText()

        assertTrue(settings.contains("fun setModelSelection"))
        assertFalse(settings.contains("fun captureModelSelection"))
        assertFalse(provider.contains("METHOD_MODEL_SELECTION"))
        assertFalse(provider.contains("requestModelSelection"))
    }
}
