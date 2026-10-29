package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiResult
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelCatalogResult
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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 三个默认服务均使用固定官方 OpenAI 兼容 chat/completions 接口与预设模型。 */
internal class OpenAiCompatibleScreenshotAiProvider(
    override val providerId: ScreenshotAiProviderId,
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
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
                put("text", promptFor(request.categorySchema, request.personalClassificationContext))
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
            if (!config.model.startsWith("glm-5.3") && config.model !in setOf(
                com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting.HAIKU_MODEL,
                com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting.SONNET_MODEL)) put("temperature", 0.1)
            put("response_format", screenshotResponseFormat(providerId, config.model))
            structuredExtractionOptions(providerId, config.model).forEach { (key, value) -> put(key, value) }
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put(
                        "content",
                        "你是账单截图结构化助手。只返回 JSON，不得编造不存在的字段；输出整张订单或小票的一笔唯一草稿；金额取整单最终总额，不把单品、优惠、支付渠道拆成多笔。"
                    )
                })
                add(buildJsonObject {
                    put("role", "user")
                    if (request.imageDataUrl == null) put("content", promptFor(request.categorySchema, request.personalClassificationContext))
                    else put("content", userContent)
                })
            })
        }
        when (val result = call(config, apiKey, body)) {
            is ScreenshotAiProviderResult.Success -> result.copy(candidate = result.candidate.copy(
                merchant = result.candidate.merchant?.takeIf {
                    com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(it) &&
                        (request.imageDataUrl != null || com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer.groundedInEvidence(it, request.ocrText).isNotBlank())
                }
            ))
            else -> result
        }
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
        val response = request(endpoint, apiKey, null, config.model, "balance")
        when (response) {
            is HttpResponse.Failure -> ScreenshotAiProviderResult.Failure(response.message, response.retryable, response.httpStatus)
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

    override suspend fun listModels(
        config: ScreenshotAiProviderConfig,
        apiKey: String?
    ): ScreenshotAiModelCatalogResult = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) {
            return@withContext ScreenshotAiModelCatalogResult(failureReason = "未配置 ${providerId.displayName} API Key")
        }
        if (config.baseUrl.isBlank()) {
            return@withContext ScreenshotAiModelCatalogResult(failureReason = "未配置 ${providerId.displayName} 服务地址")
        }
        val endpoint = config.baseUrl.trimEnd('/') + "/models"
        when (val response = request(endpoint, apiKey, null, config.model, "model_catalog")) {
            is HttpResponse.Failure -> ScreenshotAiModelCatalogResult(failureReason = response.message)
            is HttpResponse.Success -> {
                val models = runCatching {
                    json.parseToJsonElement(response.body).jsonObject["data"]
                        ?.jsonArray
                        ?.mapNotNull { item ->
                            val model = item as? JsonObject ?: return@mapNotNull null
                            model.get("id")?.jsonPrimitive?.contentOrNull
                                ?.trim()
                                ?.takeIf { id ->
                                    id.isNotEmpty() && id.length <= 200 &&
                                        (providerId != ScreenshotAiProviderId.OPEN_ROUTER || model.acceptsImageInput())
                                }
                        }
                        ?.distinct()
                        .orEmpty()
                }.getOrDefault(emptyList())
                if (models.isEmpty()) {
                    ScreenshotAiModelCatalogResult(failureReason = "${providerId.displayName} 未返回可用模型清单")
                } else {
                    ScreenshotAiModelCatalogResult(modelIds = models)
                }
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
            if (!config.model.startsWith("glm-5.3")) put("temperature", 0.0)
            put("response_format", buildJsonObject { put("type", "json_object") })
            structuredExtractionOptions(providerId, config.model).forEach { (key, value) -> put(key, value) }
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
        val response = request(endpoint, apiKey, body.toString(), config.model, "ledger_learning")
        if (response is HttpResponse.Failure) return@withContext Result.failure(IllegalStateException(response.message))
        response as HttpResponse.Success
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrElse {
            return@withContext Result.failure(IllegalStateException("${providerId.displayName} 未返回学习 JSON"))
        }
        val content = runCatching {
            root["choices"]!!.jsonArray.first().jsonObject
                .getValue("message").jsonObject.getValue("content").jsonPrimitive.contentOrNull.orEmpty()
        }.getOrElse { return@withContext Result.failure(IllegalStateException("${providerId.displayName} 未返回学习 JSON")) }
        val ruleArray = parseObjectContent(content)?.get("rules") as? kotlinx.serialization.json.JsonArray
            ?: return@withContext Result.failure(IllegalStateException("${providerId.displayName} 学习结果格式错误，未更新学习记录"))
        val rules = ruleArray.map { element ->
            val rule = element as? JsonObject
                ?: return@withContext Result.failure(IllegalStateException("${providerId.displayName} 学习规则格式错误"))
            val ids = (rule["sourceCorrectionIds"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.toLongOrNull() }.orEmpty()
            val merchant = rule.stringAt("merchant").orEmpty()
            val keywords = (rule["requiredKeywords"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }.orEmpty()
            val category = rule.stringAt("categoryHint").orEmpty()
            val rationale = rule.stringAt("rationale").orEmpty()
            if (ids.isEmpty() || merchant.isBlank() || keywords.isEmpty() || category.isBlank()) {
                return@withContext Result.failure(IllegalStateException("${providerId.displayName} 学习规则字段不完整"))
            }
            LedgerLearningAiProposal(ids, merchant, keywords, category, rationale, rule.stringAt("eventType"), rule.stringAt("platform"), rule.stringAt("currencyCode"), rule["remark"]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull })
        }
        val usageRoot = (root["usage"] as? JsonObject)
        response.traceId?.let { trace -> AiHttpRequestDiagnostics.usage(trace,
            usageRoot?.numberAt("prompt_cache_hit_tokens")?.toLong(),
            usageRoot?.numberAt("prompt_cache_miss_tokens")?.toLong(),
            (usageRoot?.get("completion_tokens_details") as? JsonObject)?.numberAt("reasoning_tokens")?.toLong()) }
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

    private suspend fun call(
        config: ScreenshotAiProviderConfig,
        apiKey: String,
        body: JsonObject
    ): ScreenshotAiProviderResult {
        val endpoint = config.baseUrl.trimEnd('/') + "/chat/completions"
        val response = request(endpoint, apiKey, body.toString(), config.model, "screenshot_capture")
        if (response is HttpResponse.Failure) return ScreenshotAiProviderResult.Failure(response.message, response.retryable, response.httpStatus)
        response as HttpResponse.Success
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrElse {
            return ScreenshotAiProviderResult.Failure("${providerId.displayName} 返回了无法读取的 JSON", false)
        }
        val choice = (root["choices"] as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? JsonObject
        // A syntactically valid partial object is not a successfully completed bill.
        // Preserve compatibility with endpoints that omit finish_reason, but reject
        // every explicitly non-normal completion, including upstream error/tool calls.
        val finishReason = choice?.stringAt("finish_reason")
        if (finishReason != null && finishReason != "stop") {
            return ScreenshotAiProviderResult.Failure("${providerId.displayName} 输出未完整生成，请重试或切换模型", false)
        }
        val content = (choice?.get("message") as? JsonObject)?.stringAt("content").orEmpty()
        val candidateRoot = parseObjectContent(content)
            ?: return ScreenshotAiProviderResult.Failure("${providerId.displayName} 未返回可用字段 JSON", false)
        val candidate = ScreenshotAiFieldCandidate(
            merchant = candidateRoot.stringAt("merchant"),
            merchantAliases = candidateRoot.stringListAt("merchantAliases"),
            amount = candidateRoot.numberAt("amount"),
            transactionTimeText = candidateRoot.stringAt("transactionTime"),
            transactionYearVisible = (candidateRoot["transactionYearVisible"] as? JsonPrimitive)?.booleanOrNull,
            platform = candidateRoot.stringAt("platform"),
            categoryHint = candidateRoot.stringAt("categoryHint"),
            productName = candidateRoot.stringAt("productName") ?: candidateRoot.stringAt("remark"),
            ledgerRemark = candidateRoot.stringAt("ledgerRemark"),
            paymentMethod = candidateRoot.stringAt("paymentMethod"),
            rationale = candidateRoot.stringAt("rationale"),
            eventType = candidateRoot.stringAt("eventType")?.trim()?.uppercase(),
            orderId = candidateRoot.stringAt("orderId")
        )
        // 字段不完整仍是有效的结构化响应；交给协调器判定待核对，保留字段及调用用量。
        if (
            candidate.merchant.isNullOrBlank() && candidate.amount == null &&
            candidate.categoryHint.isNullOrBlank() && candidate.productName.isNullOrBlank() && candidate.eventType != "NOT_TRANSACTION"
        ) {
            return ScreenshotAiProviderResult.Failure("${providerId.displayName} 未返回可用交易字段", false)
        }
        val usageRoot = (root["usage"] as? JsonObject)
        response.traceId?.let { trace -> AiHttpRequestDiagnostics.usage(trace,
            usageRoot?.numberAt("prompt_cache_hit_tokens")?.toLong(),
            usageRoot?.numberAt("prompt_cache_miss_tokens")?.toLong(),
            (usageRoot?.get("completion_tokens_details") as? JsonObject)?.numberAt("reasoning_tokens")?.toLong()) }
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

    private suspend fun request(endpoint: String, apiKey: String, body: String?, model: String, task: String): HttpResponse {
        val trace = AiHttpRequestDiagnostics.begin(providerId.name, model, task)
        return try {
            cancellableAiHttpRequest { register -> requestBlocking(endpoint, apiKey, body, register, trace, if (task == "model_catalog") 8 * 1024 * 1024 else MAX_RESPONSE_BYTES) }
                .let { result ->
                    AiHttpRequestDiagnostics.update(trace, if (result is HttpResponse.Success) "COMPLETED" else "FAILED")
                    if (result is HttpResponse.Success) result.copy(traceId = trace) else result
                }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            AiHttpRequestDiagnostics.update(trace, "CANCELLED")
            throw cancelled
        }
    }

    private fun requestBlocking(endpoint: String, apiKey: String, body: String?,
        register: (HttpURLConnection) -> Unit, trace: Long, responseLimit: Int): HttpResponse {
        if (!isSecureAiEndpoint(endpoint)) {
            return HttpResponse.Failure("模型服务地址必须使用 HTTPS", false)
        }
        val requestBytes = body?.toByteArray(Charsets.UTF_8)
        var connection: HttpURLConnection? = null
        return try {
            AiHttpRequestDiagnostics.update(trace, "CREATING_CONNECTION")
            connection = openConnection(URL(endpoint))
            register(connection)
            connection.apply {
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
                    // Stream the known UTF-8 payload instead of buffering it again until responseCode.
                    setFixedLengthStreamingMode(checkNotNull(requestBytes).size)
                }
            }
            AiHttpRequestDiagnostics.update(trace, "CONNECTING")
            connection.connect()
            if (body != null) {
                AiHttpRequestDiagnostics.update(trace, "UPLOADING")
                connection.outputStream.use { it.write(checkNotNull(requestBytes)) }
            }
            AiHttpRequestDiagnostics.update(trace, "WAITING_RESPONSE")
            val code = connection.responseCode
            AiHttpRequestDiagnostics.update(trace, "READING_RESPONSE", code)
            val payloadBytes = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.use { input -> input.readAtMost(responseLimit + 1) { bytes, nonWhitespace ->
                    AiHttpRequestDiagnostics.update(trace, "READING_RESPONSE", responseBytes = bytes, responseNonWhitespaceBytes = nonWhitespace)
                } }
                ?: byteArrayOf()
            if (payloadBytes.size > responseLimit) {
                payloadBytes.fill(0)
                return HttpResponse.Failure("${providerId.displayName} 返回内容超过安全上限", false)
            }
            val payload = payloadBytes.toString(Charsets.UTF_8)
            payloadBytes.fill(0)
            if (code in 200..299) {
                HttpResponse.Success(payload)
            } else {
                AiHttpRequestDiagnostics.update(trace, "READING_RESPONSE", failureCode = safeAiFailureCode(payload))
                val failure = classifyAiHttpFailure(providerId, code, payload)
                HttpResponse.Failure(failure.message, failure.retryable, code)
            }
        } catch (error: Exception) {
            val failure = classifyAiNetworkFailure(providerId, error)
            HttpResponse.Failure(failure.message, failure.retryable)
        } finally {
            connection?.disconnect()
        }
    }

    private fun promptFor(categorySchema: String, personalContext: String): String = """
        从所附支付/账单原图中提取一笔实际交易，输出唯一草稿。
        根据整页页面结构、状态、主金额、商品/收款方和交易时间综合判断。
        merchant 只作为内部交易元数据，不是用户录入项。商品品牌不能冒充实际收款方；原图只显示商品品牌时填 null。明确停车、充电、缴费等服务但未显示收款主体时，可填写原图中的具体服务名称，不得使用车牌、平台或按钮作为名称。merchant 是实际交易主体或收款方，不得使用广告、优惠、积分、按钮、支付方式、订单号、"收起"等 UI 文案。merchantAliases 填原图里与 merchant 指向同一商户的品牌名、门店名或并列名称；没有就返回空数组，绝不填平台或商品名。
        platform 填订单所属平台（淘宝、京东、美团、拼多多、滴滴、高德、支付宝、微信、银行卡之一），不是付款方式；淘宝闪购属于淘宝。无法确认填 null。
        amount 优先取整单最终实付、付款或扣款总额；折扣、立减、原价、找零、单品价、外币面额不是整单金额。应付页存在明确最终应付金额时可以记录；是否已支付、已完成或有“立即支付”按钮不能将账单排除为 NOT_TRANSACTION。重复展示的合计、付款和支付渠道金额是同一笔，不要相加。
        categoryHint 必须从南枫记当前设备实际启用的分类目录中选择，并使用“一级分类/二级分类”：$categorySchema。
        merchant 和 productName 必须有原图中的明确来源；正常订单优先填写原图可见的 productName：商品订单填商品名，服务、转账、缴费、出行等填原图明确展示的服务名称。原图未展示时填 null，禁止编造或填无关文案。
        merchant 或商品/服务语义足以判断时不得输出“其他消费”；确实无法判断时 categoryHint 填 null。productName 只写简洁商品/服务语义，不复制广告或订单号。
        ${com.nanzhufeng.expensecapture.domain.engine.ModelLedgerRemarkRules.prompt}
        分类只能依据原图明确展示的商户、商品、服务或订单履约事实，以及下方用户修正学习；交易时间、页面时段、优惠文案和金额永远不是分类依据。
        下方“用户修正学习规则”是分类最高优先级：先识别原图的商户和商品/服务，再匹配强制规则；匹配时 categoryHint 必须采用用户选择。
        未命中强制规则时，必须从修正样本归纳商品/服务语义与分类之间的规律，选取与原图最相近的用户分类直接填入 categoryHint；不能因为没有完全相同的商户或商品就要求用户重新选择。只有原图无法识别任何交易商品/服务语义时才可填 null；不匹配时不得生搬硬套。
        不要输出候选列表。确实无法确认的字段才填 null。
        transactionYearVisible 标明原图是否明确出现年份：有年份为 true，仅有月日为 false，无交易日期为 null。没有年份时 transactionTime 只返回 MM-DD HH:mm:ss 或 MM-DD，禁止推测或补写年份，应用统一补本年。即使你误补了年份，transactionYearVisible 也必须按原图实际可见信息填写 false。
        transactionTime 必须提取原图明确展示的交易／支付日期与时间。完整时间用 YYYY-MM-DD HH:mm:ss；只有年月日时用 YYYY-MM-DD，不能因为缺时分秒而丢掉日期。不要补造时分秒，不用状态栏时间、采集时间、预计送达时间替代交易日期。原图完全没有交易日期才填 null；缺少的时分秒由应用按本次录入时刻补齐。
        orderId 只填写原图明确显示的完整交易或支付订单号，不把门店编号、车牌、电话、优惠码当订单号；没有就填 null，不能因此拒绝录入。
        用户修正学习规则：
        $personalContext
        eventType 必须为 EXPENSE、INCOME、REFUND、TRANSFER、REPAYMENT 之一，无法确认填 null。非交易截图返回 NOT_TRANSACTION，其他字段填 null。
        只返回 JSON：
        {"eventType":string|null,"merchant":string|null,"merchantAliases":array,"amount":number|null,"transactionTime":string|null,"transactionYearVisible":boolean|null,"platform":string|null,"categoryHint":string|null,"productName":string|null,"ledgerRemark":string|null,"orderId":string|null,"paymentMethod":string|null,"rationale":string|null}
    """.trimIndent()

    private fun learningPromptFor(request: LedgerLearningAiRequest): String = """
        根据以下分类和收支类型的人工修正差异，生成极窄的个人规则。
        允许分类目录：${request.categorySchema}
        每条规则必须只引用一个商户的 sourceCorrectionIds，requiredKeywords 必须逐字来自该条或这些修正的“商品语义”，且至少一个关键词；不要使用平台名、金额、日期、订单号或宽泛词。无法形成窄规则时返回空数组。
        平台、币种、备注修正分别返回 platform（样本里的 SourceType 枚举名）、currencyCode（CNY/USD/HKD）、remark（脱敏人工备注原值，可为空串）；未修正填 null。不得生成样本未确认的平台、币种、备注；规则必须保留原平台、原币种和原备注的适用约束。
        收支类型发生修正时必须返回 eventType，且与所引用样本的人工类型完全一致；没有类型修正时填 null，不得推测。仅支持 EXPENSE、INCOME、REFUND、TRANSFER、REPAYMENT。
        只返回 JSON：
        {"rules":[{"sourceCorrectionIds":[number],"merchant":string,"requiredKeywords":[string],"categoryHint":"一级分类/二级分类","eventType":string|null,"platform":string|null,"currencyCode":string|null,"remark":string|null,"rationale":string}]}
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
        return (current as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
    }

    private fun JsonObject.numberAt(path: String): Double? = stringAt(path)?.toDoubleOrNull()?.takeIf(Double::isFinite)

    private fun JsonObject.stringListAt(key: String): List<String> =
        (this[key] as? JsonArray)
            ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank) }
            ?.distinct()
            .orEmpty()

    /** OpenRouter 模型清单带模态元数据；截图路径不能选择文本模型。 */
    private fun JsonObject.acceptsImageInput(): Boolean = (
        ((this["architecture"] as? JsonObject)?.get("input_modalities") as? JsonArray
            ?: this["input_modalities"] as? JsonArray)
            ?.any { modality -> modality.jsonPrimitive.contentOrNull.equals("image", ignoreCase = true) } == true
        )

    private sealed interface HttpResponse {
        data class Success(val body: String, val traceId: Long? = null) : HttpResponse
        data class Failure(val message: String, val retryable: Boolean, val httpStatus: Int? = null) : HttpResponse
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
internal fun structuredExtractionOptions(providerId: ScreenshotAiProviderId, model: String = ""): JsonObject = buildJsonObject {
    if (providerId == ScreenshotAiProviderId.OPEN_ROUTER && model == com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting.SONNET_MODEL) {
        put("reasoning", buildJsonObject { put("effort", "low"); put("exclude", true) })
        return@buildJsonObject
    }
    if (providerId == ScreenshotAiProviderId.QWEN && model.startsWith("glm-5.3")) {
        put("reasoning_effort", "low")
        return@buildJsonObject
    }
    when (providerId) {
        ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.DEEPSEEK -> put(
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
    if (providerId == ScreenshotAiProviderId.QWEN) {
        val code = runCatching {
            val root = Json.parseToJsonElement(responseBody).jsonObject
            ((root["error"] as? JsonObject)?.get("code") ?: root["code"])?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        val detail = when (code) {
            "1211" -> "当前接口找不到所选模型，请检查该接口的模型可用性"
            "1113" -> "账户余额不足，请充值后重试"
            "1210", "1213", "1214", "1215" -> "请求参数不兼容，请更新应用后重试"
            "1212" -> "所选模型不支持当前调用方式，请切换模型"
            "1220", "1311" -> "当前账号没有所选模型的访问权限"
            "1221", "1222" -> "所用 API 已下线或不存在，请更新应用"
            "1261" -> "输入内容超过模型长度限制"
            "1301" -> "请求被内容安全规则拦截"
            "1309", "1314" -> "模型套餐已到期，请检查服务套餐"
            "1315" -> "该密钥仅限编程套餐，不能用于当前识别接口"
            else -> null
        }
        if (detail != null) return AiRequestFailure("$provider $detail（错误码 $code）", false)
    }
    return when {
        statusCode == 401 -> AiRequestFailure("$provider API Key 无效或已失效，请重新保存密钥", false)
        statusCode == 402 -> AiRequestFailure("$provider 余额或额度不足，请充值后重试", false)
        statusCode == 403 && safeAiFailureCode(responseBody) == "REGION_RESTRICTION" ->
            AiRequestFailure("$provider 当前请求受到地区访问限制，请核对服务支持地区", false)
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
            AiRequestFailure("$provider 请求被拒绝（HTTP $statusCode），请检查模型可用性与请求参数", false)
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

/** Fixed vocabulary only; never return an upstream message or echoed input. */
internal fun safeAiFailureCode(responseBody: String): String {
    val signal = safeAiErrorSignal(responseBody)
    return when {
        signal.containsAny("prompt injection", "prompt_injection") -> "PROMPT_INJECTION_GUARDRAIL"
        signal.containsAny("budget", "key_limit", "credit limit") -> "BUDGET_LIMIT"
        signal.containsAny("country", "region", "geographic") -> "REGION_RESTRICTION"
        signal.containsAny("guardrail", "moderation", "content filter") -> "CONTENT_OR_GUARDRAIL"
        signal.containsAny("privacy", "data policy", "data collection", "zdr") -> "DATA_POLICY"
        signal.containsAny("permission", "not allowed", "whitelist", "allowlist", "access denied") -> "ACCESS_POLICY"
        else -> "UNCLASSIFIED_UPSTREAM_ERROR"
    }
}

private fun safeAiErrorSignal(responseBody: String): String {
    if (responseBody.isBlank()) return ""
    val root = runCatching { Json.parseToJsonElement(responseBody).jsonObject }.getOrNull() ?: return ""
    val error = root["error"] as? JsonObject
    return listOfNotNull(
        (error?.get("code") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull,
        (error?.get("message") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull,
        (root["code"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull,
        (root["message"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    ).joinToString(" ").lowercase()
}

private fun String.containsAny(vararg needles: String): Boolean = needles.any(::contains)

internal const val AI_CONNECT_TIMEOUT_MILLIS = 8_000
internal const val AI_READ_TIMEOUT_MILLIS = 90_000

private fun InputStream.readAtMost(limit: Int, onProgress: (Int, Int) -> Unit = { _, _ -> }): ByteArray {
    val buffer = ByteArray(8 * 1024)
    return ByteArrayOutputStream().use { output ->
        var nonWhitespace = 0
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            for (index in 0 until read) {
                val value = buffer[index].toInt()
                if (value != 9 && value != 10 && value != 13 && value != 32) nonWhitespace++
            }
            onProgress(output.size(), nonWhitespace)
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
