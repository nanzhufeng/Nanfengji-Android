package com.nanzhufeng.expensecapture.data.ai

import android.app.Application
import android.content.Context
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SecureScreenshotAiSettingsTest {
    @Test
    fun cachedOpenRouterCatalogIsCuratedOnReloadWithoutChangingSavedConfiguration() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("screenshot_ai_settings", Context.MODE_PRIVATE).edit().clear()
            .putInt("model_catalog_version", 5)
            .putString("open_router_model_catalog", listOf("unused/image-model", "anthropic/claude-sonnet-5.5",
                "openai/gpt-6-luna", "anthropic/claude-haiku-5.5", "unused/text-model").joinToString("\u001F"))
            .putString("open_router_model", "anthropic/claude-sonnet-5.5")
            .putString("open_router_base", "https://openrouter.ai/api/v1")
            .putBoolean("open_router_enabled", true).commit()
        val settings = SecureScreenshotAiSettings(app)
        assertEquals(listOf("openai/gpt-6-luna", "anthropic/claude-haiku-5.5", "anthropic/claude-sonnet-5.5"),
            settings.modelCatalogs.value.getValue(ScreenshotAiProviderId.OPEN_ROUTER))
        val saved = settings.config(ScreenshotAiProviderId.OPEN_ROUTER)
        assertEquals("anthropic/claude-sonnet-5.5", saved.model)
        assertEquals("https://openrouter.ai/api/v1", saved.baseUrl)
        assertEquals(true, saved.enabled)
    }

    @Test fun savedTerraUpgradesToLunaWithoutChangingEnabledStateOrEndpoint() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("screenshot_ai_settings", Context.MODE_PRIVATE).edit().clear()
            .putInt("model_catalog_version", 5)
            .putString("open_router_model", "openai/gpt-5.6-terra")
            .putString("open_router_base", "https://openrouter.ai/api/v1")
            .putBoolean("open_router_enabled", true).commit()
        val config = SecureScreenshotAiSettings(app).config(ScreenshotAiProviderId.OPEN_ROUTER)
        assertEquals("openai/gpt-6-luna", config.model)
        assertEquals(true, config.enabled)
        assertEquals("https://openrouter.ai/api/v1", config.baseUrl)
    }
    @Test
    fun `legacy upgrade does not replace an already saved DeepSeek model`() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("screenshot_ai_settings", Context.MODE_PRIVATE).edit()
            .clear()
            .putString("deepseek_base", "https://api.deepseek.com")
            .putString("deepseek_model", "deepseek-vNext")
            .putString("deepseek_input", ScreenshotAiInputMode.OCR_TEXT_ONLY.name)
            .putInt("model_catalog_version", 0)
            .commit()

        assertEquals("deepseek-vNext", SecureScreenshotAiSettings(app).config(ScreenshotAiProviderId.DEEPSEEK).model)
    }

    @Test
    fun `legacy upgrade does not replace an already saved Zhipu model`() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("screenshot_ai_settings", Context.MODE_PRIVATE).edit()
            .clear()
            .putString("qwen_base", "https://open.bigmodel.cn/api/paas/v4")
            .putString("qwen_model", "glm-vNext")
            .putString("qwen_input", ScreenshotAiInputMode.OCR_TEXT_ONLY.name)
            .putInt("model_catalog_version", 0)
            .commit()

        assertEquals("glm-vNext", SecureScreenshotAiSettings(app).config(ScreenshotAiProviderId.QWEN).model)
    }

    @Test
    fun `saved provider model remains the current model after settings reload`() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("screenshot_ai_settings", Context.MODE_PRIVATE).edit().clear().commit()
        val updated = ScreenshotAiProviderConfig(
            providerId = ScreenshotAiProviderId.DEEPSEEK,
            enabled = true,
            baseUrl = "https://api.deepseek.com",
            model = "deepseek-vNext",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
        )

        SecureScreenshotAiSettings(app).update(updated)

        assertEquals("deepseek-vNext", SecureScreenshotAiSettings(app).config(ScreenshotAiProviderId.DEEPSEEK).model)
    }
}
