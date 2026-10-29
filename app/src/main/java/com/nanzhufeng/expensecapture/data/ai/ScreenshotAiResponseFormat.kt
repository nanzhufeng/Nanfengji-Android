package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import kotlinx.serialization.json.*

/** Claude's structured-output contract differs from the existing domestic JSON mode. */
internal fun screenshotResponseFormat(provider: ScreenshotAiProviderId, model: String): JsonObject {
    if (provider != ScreenshotAiProviderId.OPEN_ROUTER || model !in setOf(
        ScreenshotAiProviderRouting.HAIKU_MODEL, ScreenshotAiProviderRouting.SONNET_MODEL)) {
        return buildJsonObject { put("type", "json_object") }
    }
    val stringFields = listOf("eventType", "merchant", "transactionTime", "platform", "categoryHint",
        "productName", "ledgerRemark", "orderId", "paymentMethod", "rationale")
    val fields = stringFields + listOf("amount", "merchantAliases", "transactionYearVisible")
    return buildJsonObject {
        put("type", "json_schema")
        put("json_schema", buildJsonObject {
            put("name", "screenshot_transaction")
            put("strict", true)
            put("schema", buildJsonObject {
                put("type", "object")
                put("additionalProperties", false)
                put("required", buildJsonArray { fields.forEach { add(it) } })
                put("properties", buildJsonObject {
                    stringFields.forEach { field -> put(field, buildJsonObject {
                        put("type", buildJsonArray { add("string"); add("null") })
                    }) }
                    put("transactionYearVisible", buildJsonObject { put("type", buildJsonArray { add("boolean"); add("null") }) })
                    put("amount", buildJsonObject { put("type", buildJsonArray { add("number"); add("null") }) })
                    put("merchantAliases", buildJsonObject {
                        put("type", "array")
                        put("items", buildJsonObject { put("type", "string") })
                    })
                })
            })
        })
    }
}
