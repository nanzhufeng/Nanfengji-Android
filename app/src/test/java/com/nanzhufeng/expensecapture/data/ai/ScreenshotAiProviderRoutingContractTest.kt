package com.nanzhufeng.expensecapture.data.ai

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiProviderRoutingContractTest {
    @Test
    fun screenshotCoordinatorUsesTheSharedModelSelectionAndRouter() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiEnrichmentCoordinator.kt"
        ).readText()

        assertTrue(source.contains("val modelSelection = settings.captureModelSelection()"))
        assertTrue(source.contains("ScreenshotAiProviderRouting.modelsFor(ScreenshotAiTask.SCREENSHOT_IMPORT, modelSelection)"))
        assertFalse(source.contains("captureProviderOrder"))
    }

    @Test
    fun isolatedScreenshotProcessReadsTheGlobalModelSelectionFromThePrivateConfigurationBridge() {
        val settings = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/SecureScreenshotAiSettings.kt"
        ).readText()
        val provider = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiSettingsProvider.kt"
        ).readText()

        assertTrue(settings.contains("fun setModelSelection"))
        assertTrue(settings.contains("fun captureModelSelection"))
        assertTrue(provider.contains("METHOD_MODEL_SELECTION"))
        assertTrue(provider.contains("requestModelSelection"))
    }
}
