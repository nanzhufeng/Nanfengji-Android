package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import java.io.File
import java.net.SocketTimeoutException
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiCompatibleScreenshotAiProviderTest {
    @Test
    fun structuredExtractionDisablesProviderDefaultThinking() {
        assertFalse(
            structuredExtractionOptions(ScreenshotAiProviderId.QWEN)
                .getValue("enable_thinking").jsonPrimitive.boolean
        )
        assertEquals(
            "disabled",
            structuredExtractionOptions(ScreenshotAiProviderId.DEEPSEEK)
                .getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content
        )
        assertEquals(
            "none",
            structuredExtractionOptions(ScreenshotAiProviderId.OPEN_ROUTER)
                .getValue("reasoning").jsonObject.getValue("effort").jsonPrimitive.content
        )
    }

    @Test
    fun screenshotAndLearningRequestsBothApplyTheSharedLatencyPolicy() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/OpenAiCompatibleScreenshotAiProvider.kt"
        ).readText()

        assertEquals(
            2,
            Regex(Regex.escape("structuredExtractionOptions(providerId)")).findAll(source).count()
        )
    }

    @Test
    fun transportBudgetAllowsNonThinkingStructuredModelsToFinish() {
        assertTrue(AI_CONNECT_TIMEOUT_MILLIS >= 8_000)
        assertTrue(AI_READ_TIMEOUT_MILLIS >= 30_000)
    }

    @Test
    fun openRouterForbiddenExplainsPermissionInsteadOfHidingBehindHttpCode() {
        val failure = classifyAiHttpFailure(
            ScreenshotAiProviderId.OPEN_ROUTER,
            403,
            """{"error":{"code":403,"message":"permission denied"}}"""
        )

        assertFalse(failure.retryable)
        assertTrue(failure.message.contains("模型访问"))
        assertFalse(failure.message.contains("HTTP 403"))
    }

    @Test
    fun openRouterGuardrailBlockHasActionableDiagnosisWithoutEchoingPayload() {
        val failure = classifyAiHttpFailure(
            ScreenshotAiProviderId.OPEN_ROUTER,
            403,
            """{"error":{"code":403,"message":"Request blocked by guardrail: private-value"}}"""
        )

        assertFalse(failure.retryable)
        assertTrue(failure.message.contains("Guardrail"))
        assertFalse(failure.message.contains("private-value"))
    }

    @Test
    fun rateLimitAndNetworkTimeoutRemainRetryableAndActionable() {
        val rateLimit = classifyAiHttpFailure(ScreenshotAiProviderId.QWEN, 429, "{}")
        val timeout = classifyAiNetworkFailure(
            ScreenshotAiProviderId.DEEPSEEK,
            SocketTimeoutException("timeout")
        )

        assertTrue(rateLimit.retryable)
        assertTrue(rateLimit.message.contains("限流"))
        assertTrue(timeout.retryable)
        assertTrue(timeout.message.contains("30 秒"))
        assertFalse(timeout.message.endsWith("timeout"))
    }
}
