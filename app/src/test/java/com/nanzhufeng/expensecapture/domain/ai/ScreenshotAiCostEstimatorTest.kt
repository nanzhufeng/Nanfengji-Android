package com.nanzhufeng.expensecapture.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenshotAiCostEstimatorTest {
    @org.junit.Test fun lunaUsesItsOwnPublishedPriceInsteadOfTerraPrice() {
        org.junit.Assert.assertEquals(600L, ScreenshotAiCostEstimator.estimate("openai/gpt-6-luna", 1000, 1000)?.amountMicros)
    }
    @Test fun claudeEstimatesUsePublishedPricesAndHaikuLongContextThreshold() {
        assertEquals(600_000L, ScreenshotAiCostEstimator.estimate("anthropic/claude-haiku-5.5", 100_000, 220_000)?.amountMicros)
        assertEquals(12_000_000L, ScreenshotAiCostEstimator.estimate("anthropic/claude-sonnet-5.5", 1_000_000, 1_000_000)?.amountMicros)
        assertEquals(59_999L, ScreenshotAiCostEstimator.estimate("anthropic/claude-haiku-5.5", 99_990, 100_000)?.amountMicros)
    }

    @Test
    fun `known Nanfeng AI price table model estimates token cost in micro USD`() {
        val estimate = requireNotNull(
            ScreenshotAiCostEstimator.estimate(
                model = "openai/gpt-5.6-terra",
                inputTokens = 1_000L,
                outputTokens = 500L
            )
        )

        assertEquals(ScreenshotAiCostEstimator.OPENROUTER_PRICE_VERSION, estimate.priceVersion)
        assertEquals(8_000L, estimate.amountMicros)
        assertEquals("0.008000", estimate.amountMicros.usdEstimateText())
        assertEquals("0.053800", estimate.amountMicros.usdMicrosToCnyText())
    }

    @Test
    fun `current DeepSeek API model estimates when provider omits cost`() {
        val estimate = requireNotNull(
            ScreenshotAiCostEstimator.estimate(
                model = "deepseek-flash",
                inputTokens = 1_000L,
                outputTokens = 500L
            )
        )

        assertEquals(ScreenshotAiCostEstimator.DEEPSEEK_PRICE_VERSION, estimate.priceVersion)
        assertEquals(280L, estimate.amountMicros)
    }

    @Test
    fun `unknown price or missing token never fabricates an estimate`() {
        assertNull(ScreenshotAiCostEstimator.estimate("qwen3.7-max", 100L, 100L))
        assertNull(ScreenshotAiCostEstimator.estimate("deepseek-v4-pro", null, 100L))
    }

    @Test
    fun `actual provider amounts are all presented as Chinese yuan`() {
        assertEquals("6.724940", requireNotNull(1.0.toCnyAmount("USD")).cnyText())
        assertEquals("1.000000", requireNotNull(1.0.toCnyAmount("CNY")).cnyText())
        assertNull(1.0.toCnyAmount("EUR"))
    }
}
