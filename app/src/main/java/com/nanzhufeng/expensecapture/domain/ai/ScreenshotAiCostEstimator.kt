package com.nanzhufeng.expensecapture.domain.ai

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 与南枫 AI 相同的本地 token 价目表兜底：服务商没有返回实际金额时才使用。
 * 金额以 micro-USD 保存，避免 Double 的累计误差；没有已登记价目的模型绝不猜测。
 */
data class ScreenshotAiCostEstimate(
    val priceVersion: String,
    val amountMicros: Long
)

object ScreenshotAiCostEstimator {
    const val OPENROUTER_PRICE_VERSION = "openrouter-public-prices-2026-08-v1"
    const val QWEN_PRICE_VERSION = "qwen-cn-beijing-standard-2026-08-v1"
    const val DEEPSEEK_PRICE_VERSION = "deepseek-public-prices-2026-09-v2"
    /** 2026-08-29 本地显示换算；金额审计仍保留服务商原币种。 */
    const val USD_TO_CNY_RATE_VERSION = "usd-cny-2026-08-29-v1"
    internal val usdToCnyRate = BigDecimal("6.72494")

    private data class Price(
        val version: String,
        val inputPerMillionUsd: BigDecimal,
        val outputPerMillionUsd: BigDecimal
    )

    private fun price(version: String, input: String, output: String) = Price(
        version = version,
        inputPerMillionUsd = BigDecimal(input),
        outputPerMillionUsd = BigDecimal(output)
    )

    /** 只列出南枫记当前可选模型中，南枫 AI 已有本地价目表依据的型号。 */
    private val prices = mapOf(
        "openai/gpt-6-luna" to price("openrouter-public-prices-2026-10-09-v1", "0.10", "0.50"),
        "anthropic/claude-haiku-5.5" to price("openrouter-public-prices-2026-10-15-v1", "0.10", "0.50"),
        "anthropic/claude-sonnet-5.5" to price("openrouter-public-prices-2026-10-15-v1", "2.00", "10.00"),
        "openai/gpt-5.6-terra" to price(OPENROUTER_PRICE_VERSION, "2", "12"),
        // 当前 DeepSeek V4.1 Flash 的 API 请求标识。未返回实际扣费时按官方 cache-miss
        // 单价保守估算；响应没有缓存明细，不能冒充 cache-hit 价格。
        "deepseek-flash" to price(DEEPSEEK_PRICE_VERSION, "0.14", "0.28"),
        "deepseek-v4-flash" to price(DEEPSEEK_PRICE_VERSION, "0.14", "0.28"),
        // 保留旧调用记录的金额估算依据；该型号已不再出现在可选模型或自动路由中。
        "deepseek-v4-pro" to price(DEEPSEEK_PRICE_VERSION, "0.435", "0.87"),
        "qwen3.7-plus" to price(QWEN_PRICE_VERSION, "0.276", "1.101")
    )

    fun estimate(model: String, inputTokens: Long?, outputTokens: Long?): ScreenshotAiCostEstimate? {
        val input = inputTokens ?: return null
        val output = outputTokens ?: return null
        val price = if (model.equals("anthropic/claude-haiku-5.5", true) && input >= 100_000L)
            price("openrouter-public-prices-2026-10-15-long-context-v1", "0.50", "2.50")
        else prices[model.lowercase()] ?: return null
        if (input < 0L || output < 0L) return null
        // USD / million tokens × tokens = micro-USD.
        val micros = BigDecimal.valueOf(input).multiply(price.inputPerMillionUsd)
            .add(BigDecimal.valueOf(output).multiply(price.outputPerMillionUsd))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        return ScreenshotAiCostEstimate(price.version, micros)
    }
}

fun Long.usdEstimateText(): String = BigDecimal.valueOf(this, 6)
    .setScale(6, RoundingMode.HALF_UP)
    .toPlainString()

fun Long.usdMicrosToCnyText(): String = BigDecimal.valueOf(this, 6)
    .multiply(ScreenshotAiCostEstimator.usdToCnyRate)
    .setScale(6, RoundingMode.HALF_UP)
    .toPlainString()

fun Double.toCnyAmount(currency: String?): BigDecimal? {
    val amount = BigDecimal.valueOf(this)
    return when (currency?.trim()?.uppercase()) {
        "CNY", "RMB" -> amount
        "USD", null, "" -> amount.multiply(ScreenshotAiCostEstimator.usdToCnyRate)
        else -> null
    }?.setScale(6, RoundingMode.HALF_UP)
}

fun BigDecimal.cnyText(): String = setScale(6, RoundingMode.HALF_UP).toPlainString()
