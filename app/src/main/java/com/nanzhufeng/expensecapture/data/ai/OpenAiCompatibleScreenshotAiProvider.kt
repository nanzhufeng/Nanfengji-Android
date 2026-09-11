package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiResult
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProvider
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiUsage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException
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

/** 三个默认服务均使用固定官方 OpenAI 兼容 chat/completions 接口与预设模型。 */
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
            structuredExtractionOptions(providerId).forEach { (key, value) -> put(key, value) }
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

    override suspend fun summarizeLedgerCorrections(
        config: ScreenshotAiProviderConfig,
        apiKey: String?,
        request: LedgerLearningAiRequest
    ): Result<LedgerLearningAiResult> = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) return@withContext Result.failure(IllegalStateException("未配置 ${providerId.displayName} API Key"))
        if (config.baseUrl.isBlank() || config.model.isBlank()) {
            return@withContext Result.failure(IllegalStateException("请先配置 ${providerId.displayName} 的模型"))
        }
        val body = buildJsonObject {
            put("model", config.model)
            put("stream", false)
            put("temperature", 0.0)
            put("response_format", buildJsonObject { put("type", "json_object") })
            structuredExtractionOptions(providerId).forEach { (key, value) -> put(key, value) }
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", "你是本地记账软件的个人分类规则归纳助手。只能提出受现有修正样本支持的窄规则，不能改账、不能推测金额时间、不能输出敏感信息。只返回 JSON。")
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", learningPromptFor(request))
                })
            })
        }
        val endpoint = config.baseUrl.trimEnd('/') + "/chat/completions"
        val response = request(endpoint, apiKey, body.toString())
        if (response is HttpResponse.Failure) return@withContext Result.failure(IllegalStateException(response.message))
        response as HttpResponse.Success
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrElse {
            return@withContext Result.failure(IllegalStateException("${providerId.displayName} 未返回学习 JSON"))
        }
        val content = runCatching {
            root["choices"]!!.jsonArray.first().jsonObject
                .getValue("message").jsonObject.getValue("content").jsonPrimitive.contentOrNull.orEmpty()
        }.getOrElse { return@withContext Result.failure(IllegalStateException("${providerId.displayName} 未返回学习 JSON")) }
        val rules = parseObjectContent(content)?.get("rules")?.jsonArray.orEmpty().mapNotNull { element ->
            val rule = element.jsonObject
            val ids = rule["sourceCorrectionIds"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.toLongOrNull() }.orEmpty()
            val merchant = rule["merchant"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val keywords = rule["requiredKeywords"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val category = rule["categoryHint"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val rationale = rule["rationale"]?.jsonPrimitive?.contentOrNull.orEmpty()
            LedgerLearningAiProposal(ids, merchant, keywords, category, rationale)
                .takeIf { ids.isNotEmpty() && merchant.isNotBlank() && keywords.isNotEmpty() && category.isNotBlank() }
        }
        val usageRoot = root["usage"]?.jsonObject
        val currency = when (providerId) {
            ScreenshotAiProviderId.OPEN_ROUTER -> "USD"
            else -> "CNY"
        }
        Result.success(
            LedgerLearningAiResult(
                proposals = rules,
                usage = ScreenshotAiUsage(
                    inputTokens = usageRoot?.numberAt("prompt_tokens")?.toLong(),
                    outputTokens = usageRoot?.numberAt("completion_tokens")?.toLong(),
                    costAmount = usageRoot?.numberAt("cost"),
                    currency = currency
                )
            )
        )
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

    private fun request(endpoint: String, apiKey: String, body: String?): HttpResponse {
        if (!isSecureAiEndpoint(endpoint)) {
            return HttpResponse.Failure("模型服务地址必须使用 HTTPS", false)
        }
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = if (body == null) "GET" else "POST"
                connectTimeout = AI_CONNECT_TIMEOUT_MILLIS
                readTimeout = AI_READ_TIMEOUT_MILLIS
                instanceFollowRedirects = false
                doInput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Accept", "application/json")
                if (providerId == ScreenshotAiProviderId.OPEN_ROUTER) {
                    // Header values stay ASCII-safe; the title is only attribution metadata.
                    setRequestProperty("X-OpenRouter-Title", "Nanfengji Android")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
                }
            }
            val code = connection.responseCode
            val payloadBytes = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.use { input -> input.readAtMost(MAX_RESPONSE_BYTES + 1) }
                ?: byteArrayOf()
            if (payloadBytes.size > MAX_RESPONSE_BYTES) {
                payloadBytes.fill(0)
                return HttpResponse.Failure("${providerId.displayName} 返回内容超过安全上限", false)
            }
            val payload = payloadBytes.toString(Charsets.UTF_8)
            payloadBytes.fill(0)
            if (code in 200..299) {
                HttpResponse.Success(payload)
            } else {
                val failure = classifyAiHttpFailure(providerId, code, payload)
                HttpResponse.Failure(failure.message, failure.retryable)
            }
        } catch (error: Exception) {
            val failure = classifyAiNetworkFailure(providerId, error)
            HttpResponse.Failure(failure.message, failure.retryable)
        } finally {
            connection?.disconnect()
        }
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

    private fun learningPromptFor(request: LedgerLearningAiRequest): String = """
        根据以下“自动分类 → 用户人工分类”的脱敏差异，生成极窄的个人分类规则。
        允许分类目录：${request.categorySchema}
        每条规则必须只引用一个商户的 sourceCorrectionIds，requiredKeywords 必须逐字来自该条或这些修正的“商品语义”，且至少一个关键词；不要使用平台名、金额、日期、订单号或宽泛词。无法形成窄规则时返回空数组。
        只返回 JSON：
        {"rules":[{"sourceCorrectionIds":[number],"merchant":string,"requiredKeywords":[string],"categoryHint":"一级分类/二级分类","rationale":string}]}
        修正样本：
        ${request.correctionSamples}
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
        const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}

/**
 * 截图结构化只需要短 JSON，不需要默认开启的长思考链。三家接口的关闭参数不同，必须在
 * 唯一适配器中显式发送，避免同一个业务请求在不同服务上出现不可控的延迟和费用。
 */
internal fun structuredExtractionOptions(providerId: ScreenshotAiProviderId): JsonObject = buildJsonObject {
    when (providerId) {
        ScreenshotAiProviderId.QWEN -> put("enable_thinking", false)
        ScreenshotAiProviderId.DEEPSEEK -> put(
            "thinking",
            buildJsonObject { put("type", "disabled") }
        )
        ScreenshotAiProviderId.OPEN_ROUTER -> put(
            "reasoning",
            buildJsonObject { put("effort", "none") }
        )
        ScreenshotAiProviderId.NANFENG_AI -> Unit
    }
}

internal data class AiRequestFailure(val message: String, val retryable: Boolean)

/** 只提取服务端错误类别，不保存可能回显 OCR、截图文字或密钥的原始响应。 */
internal fun classifyAiHttpFailure(
    providerId: ScreenshotAiProviderId,
    statusCode: Int,
    responseBody: String
): AiRequestFailure {
    val signal = safeAiErrorSignal(responseBody)
    val provider = providerId.displayName
    return when {
        statusCode == 401 -> AiRequestFailure("$provider API Key 无效或已失效，请重新保存密钥", false)
        statusCode == 402 -> AiRequestFailure("$provider 余额或额度不足，请充值后重试", false)
        statusCode == 403 && providerId == ScreenshotAiProviderId.OPEN_ROUTER &&
            signal.containsAny("guardrail", "blocked", "moderation", "content filter") ->
            AiRequestFailure("OpenRouter 请求被安全规则拦截，请检查该 Key 的 Guardrail 或内容过滤设置", false)
        statusCode == 403 && providerId == ScreenshotAiProviderId.OPEN_ROUTER ->
            AiRequestFailure("OpenRouter 已拒绝该 Key 的模型访问，请检查模型白名单、组织权限与 Guardrail", false)
        statusCode == 403 -> AiRequestFailure("$provider 已拒绝访问，请检查 API Key 的模型权限", false)
        statusCode == 404 || signal.containsAny("model_not_found", "model not found", "unknown model") ->
            AiRequestFailure("$provider 当前找不到所选模型，请更新模型预设后重试", false)
        statusCode == 408 -> AiRequestFailure("$provider 服务端处理超时，可稍后重试或切换模型", true)
        statusCode == 429 -> AiRequestFailure("$provider 当前请求过多或触发限流，可稍后重试", true)
        statusCode == 400 || statusCode == 422 ->
            AiRequestFailure("$provider 不接受当前结构化请求，请更新兼容参数或切换模型", false)
        statusCode >= 500 -> AiRequestFailure("$provider 服务暂时不可用，可稍后重试或切换模型", true)
        else -> AiRequestFailure("$provider 请求失败（HTTP $statusCode），请稍后重试", false)
    }
}

internal fun classifyAiNetworkFailure(
    providerId: ScreenshotAiProviderId,
    error: Exception
): AiRequestFailure {
    val provider = providerId.displayName
    return when (error) {
        is SocketTimeoutException -> AiRequestFailure(
            "$provider 在 ${AI_READ_TIMEOUT_MILLIS / 1_000} 秒内未返回结果，可重试或切换模型",
            true
        )
        is UnknownHostException -> AiRequestFailure("无法解析 $provider 服务地址，请检查网络或 DNS", true)
        is ConnectException -> AiRequestFailure("无法连接 $provider，请检查网络后重试", true)
        is SSLException -> AiRequestFailure("$provider 安全连接失败，请检查网络代理或系统时间", true)
        else -> AiRequestFailure("$provider 网络请求失败，请检查网络后重试", true)
    }
}

private fun safeAiErrorSignal(responseBody: String): String {
    if (responseBody.isBlank()) return ""
    val root = runCatching { Json.parseToJsonElement(responseBody).jsonObject }.getOrNull() ?: return ""
    val error = root["error"] as? JsonObject
    return listOfNotNull(
        error?.get("code")?.jsonPrimitive?.contentOrNull,
        error?.get("message")?.jsonPrimitive?.contentOrNull,
        root["code"]?.jsonPrimitive?.contentOrNull,
        root["message"]?.jsonPrimitive?.contentOrNull
    ).joinToString(" ").lowercase()
}

private fun String.containsAny(vararg needles: String): Boolean = needles.any(::contains)

internal const val AI_CONNECT_TIMEOUT_MILLIS = 8_000
internal const val AI_READ_TIMEOUT_MILLIS = 30_000

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val buffer = ByteArray(8 * 1024)
    return ByteArrayOutputStream().use { output ->
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            if (output.size() > limit) break
        }
        buffer.fill(0)
        output.toByteArray()
    }
}

internal fun isSecureAiEndpoint(endpoint: String): Boolean = runCatching {
    val url = URL(endpoint)
    url.protocol.equals("https", ignoreCase = true) && !url.host.isNullOrBlank()
}.getOrDefault(false)

class ScreenshotAiProviderRegistry {
    private val providers = ScreenshotAiModelPresets.configurableProviderIds.associateWith { providerId ->
        OpenAiCompatibleScreenshotAiProvider(providerId)
    }

    fun provider(providerId: ScreenshotAiProviderId): ScreenshotAiProvider =
        providers[providerId] ?: error("该服务不提供用户可配置的模型接口：$providerId")
}
