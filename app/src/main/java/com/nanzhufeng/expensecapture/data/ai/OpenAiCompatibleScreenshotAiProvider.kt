package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProvider
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiUsage
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 三个公开接口均使用 OpenAI 兼容的 chat/completions 协议；模型名和域名始终由用户配置。 */
internal class OpenAiCompatibleScreenshotAiProvider(
    override val providerId: ScreenshotAiProviderId
) : ScreenshotAiProvider {
    override suspend fun analyze(
        config: ScreenshotAiProviderConfig,
        apiKey: String?,
        request: ScreenshotAiRequest
    ): ScreenshotAiProviderResult = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) return@withContext ScreenshotAiProviderResult.NotConfigured("未配置 ${providerId.displayName} API Key")
        if (config.baseUrl.isBlank() || config.model.isBlank()) {
            return@withContext ScreenshotAiProviderResult.NotConfigured("请填写 ${providerId.displayName} 的服务地址和模型")
        }
        if (request.imageDataUrl != null && !providerId.supportsImage) {
            return@withContext ScreenshotAiProviderResult.UnsupportedInput("${providerId.displayName} 当前只接收 OCR 文本")
        }
        val userContent = buildJsonArray {
            add(buildJsonObject {
                put("type", "text")
                put("text", promptFor(request.ocrText, request.categorySchema))
            })
            request.imageDataUrl?.let { image ->
                add(buildJsonObject {
                    put("type", "image_url")
                    put("image_url", buildJsonObject { put("url", image) })
                })
            }
        }
        val body = buildJsonObject {
            put("model", config.model)
            put("stream", false)
            put("temperature", 0.1)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put(
                        "content",
                        "你是账单截图结构化助手。只返回 JSON，不得编造不存在的字段；输出一笔实际交易的唯一草稿，不得列出多个商户或多个金额。"
                    )
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userContent)
                })
            })
        }
        call(config, apiKey, body)
    }

    override suspend fun queryBalance(
        config: ScreenshotAiProviderConfig,
        apiKey: String?
    ): ScreenshotAiProviderResult = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) return@withContext ScreenshotAiProviderResult.NotConfigured("未配置 ${providerId.displayName} API Key")
        val endpoint = config.balanceEndpoint?.trim().orEmpty()
        if (endpoint.isBlank()) {
            return@withContext ScreenshotAiProviderResult.NotConfigured("${providerId.displayName} 未提供余额查询地址")
        }
        val response = request(endpoint, apiKey, null)
        when (response) {
            is HttpResponse.Failure -> ScreenshotAiProviderResult.Failure(response.message, response.retryable)
            is HttpResponse.Success -> {
                val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrNull()
                    ?: return@withContext ScreenshotAiProviderResult.Failure("余额接口未返回 JSON", false)
                val balance = root.numberAt("balance") ?: root.numberAt("data.balance")
                    ?: return@withContext ScreenshotAiProviderResult.Failure("余额接口未返回 balance 字段", false)
                ScreenshotAiProviderResult.Success(
                    candidate = ScreenshotAiFieldCandidate(),
                    rawResponse = response.body,
                    usage = ScreenshotAiUsage(balance = balance, currency = root.stringAt("currency") ?: "CNY")
                )
            }
        }
    }

    private fun call(
        config: ScreenshotAiProviderConfig,
        apiKey: String,
        body: JsonObject
    ): ScreenshotAiProviderResult {
        val endpoint = config.baseUrl.trimEnd('/') + "/chat/completions"
        val response = request(endpoint, apiKey, body.toString())
        if (response is HttpResponse.Failure) return ScreenshotAiProviderResult.Failure(response.message, response.retryable)
        response as HttpResponse.Success
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrElse {
            return ScreenshotAiProviderResult.Failure("${providerId.displayName} 返回了无法读取的 JSON", false)
        }
        val content = root["choices"]?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("message")
            ?.jsonObject
            ?.get("content")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()
        val candidateRoot = parseObjectContent(content)
            ?: return ScreenshotAiProviderResult.Failure("${providerId.displayName} 未返回可用字段 JSON", false)
        val candidate = ScreenshotAiFieldCandidate(
            merchant = candidateRoot.stringAt("merchant"),
            amount = candidateRoot.numberAt("amount"),
            transactionTimeText = candidateRoot.stringAt("transactionTime"),
            platform = candidateRoot.stringAt("platform"),
            categoryHint = candidateRoot.stringAt("categoryHint"),
            remark = candidateRoot.stringAt("remark"),
            paymentMethod = candidateRoot.stringAt("paymentMethod"),
            rationale = candidateRoot.stringAt("rationale")
        )
        if (
            candidate.merchant.isNullOrBlank() && candidate.amount == null &&
            candidate.categoryHint.isNullOrBlank() && candidate.remark.isNullOrBlank()
        ) {
            return ScreenshotAiProviderResult.Failure("${providerId.displayName} 未返回可用交易字段", false)
        }
        val usageRoot = root["usage"]?.jsonObject
        val currency = when (providerId) {
            ScreenshotAiProviderId.OPEN_ROUTER -> "USD"
            else -> "CNY"
        }
        return ScreenshotAiProviderResult.Success(
            candidate = candidate,
            rawResponse = response.body,
            usage = ScreenshotAiUsage(
                inputTokens = usageRoot?.numberAt("prompt_tokens")?.toLong(),
                outputTokens = usageRoot?.numberAt("completion_tokens")?.toLong(),
                costAmount = usageRoot?.numberAt("cost"),
                currency = currency
            )
        )
    }

    private fun request(endpoint: String, apiKey: String, body: String?): HttpResponse = runCatching {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = if (body == null) "GET" else "POST"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            doInput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Accept", "application/json")
            if (providerId == ScreenshotAiProviderId.OPEN_ROUTER) {
                setRequestProperty("X-OpenRouter-Title", "南枫记")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            }
        }
        val code = connection.responseCode
        val payload = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            .orEmpty()
        connection.disconnect()
        if (code in 200..299) HttpResponse.Success(payload)
        else HttpResponse.Failure("${providerId.displayName} 请求失败（HTTP $code）", code >= 500 || code == 429)
    }.getOrElse { error ->
        HttpResponse.Failure("${providerId.displayName} 网络请求失败：${error.message.orEmpty()}", true)
    }

    private fun promptFor(ocrText: String, categorySchema: String): String = """
        从下列支付/账单截图 OCR 文本与可选图片中提取一笔实际交易，输出唯一草稿。
        把页面结构、状态、主金额、商品/收款方和交易时间综合判断；不要把任何单行 OCR 当作绝对结论。
        merchant 是实际交易主体或收款方，不得使用广告、优惠、积分、按钮、支付方式、订单号、"收起"等 UI 文案。
        amount 必须是实际扣款/实付金额；订单金额、折扣、立减、原价、外币面额都不是实付金额。
        categoryHint 必须从南枫记当前设备实际启用的分类目录中选择，并使用“一级分类/二级分类”：$categorySchema。
        merchant 或商品/服务语义足以判断时不得输出“其他消费”；确实无法判断时 categoryHint 填 null。remark 只写简洁商品/服务语义，不复制广告或订单号。
        当 OCR 字段冲突时，根据整页上下文选择一组字段，不要输出候选列表。确实无法确认的字段才填 null。
        只返回 JSON：
        {"merchant":string|null,"amount":number|null,"transactionTime":string|null,"platform":string|null,"categoryHint":string|null,"remark":string|null,"paymentMethod":string|null,"rationale":string|null}
        OCR 文本：
        $ocrText
    """.trimIndent()

    private fun parseObjectContent(content: String): JsonObject? {
        val normalized = content
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return runCatching { json.parseToJsonElement(normalized).jsonObject }.getOrNull()
    }

    private fun JsonObject.stringAt(path: String): String? {
        var current: JsonElement = this
        path.split('.').forEach { key ->
            current = (current as? JsonObject)?.get(key) ?: return null
        }
        return current.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotBlank)
    }

    private fun JsonObject.numberAt(path: String): Double? = stringAt(path)?.toDoubleOrNull()

    private sealed interface HttpResponse {
        data class Success(val body: String) : HttpResponse
        data class Failure(val message: String, val retryable: Boolean) : HttpResponse
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        const val CONNECT_TIMEOUT_MILLIS = 6_000
        const val READ_TIMEOUT_MILLIS = 12_000
    }
}

class ScreenshotAiProviderRegistry {
    private val providers = ScreenshotAiModelPresets.configurableProviderIds.associateWith { providerId ->
        OpenAiCompatibleScreenshotAiProvider(providerId)
    }

    fun provider(providerId: ScreenshotAiProviderId): ScreenshotAiProvider =
        providers[providerId] ?: error("该服务不提供用户可配置的模型接口：$providerId")
}
