package com.nanzhufeng.expensecapture.data.ai

import android.util.Base64
import android.util.Log
import com.nanzhufeng.expensecapture.data.db.AiAnalysisDao
import com.nanzhufeng.expensecapture.data.db.AiAnalysisEntity
import com.nanzhufeng.expensecapture.data.db.AiUsageDao
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProvider
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiTask
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantTextRoleClassifier
import com.nanzhufeng.expensecapture.data.screenshot.modelTransactionTimestamp
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.security.MessageDigest

private const val AI_APPLICATION_ID = "nanfengji-android"
private const val SCREENSHOT_TASK_TYPE = "screenshot_capture"
private const val PROMPT_VERSION = com.nanzhufeng.expensecapture.domain.engine.ModelLedgerRemarkRules.VERSION + "-date-precision-v2-visible-year"
private const val AI_LOG_TAG = "NanfengScreenshotAi"

/** 模型结构化结果的唯一跨层载体；不要把类型字段重新解析成 OCR 文本。 */
data class ScreenshotAiEnrichmentResult(
    val candidates: List<OcrTextCandidate>,
    val modelCandidate: ScreenshotAiFieldCandidate? = null,
    val failureReason: String? = null
)

/** 原图直接交给模型判断是否交易及整页结构化字段，失败不由本地规则补写。 */
class ScreenshotAiEnrichmentCoordinator internal constructor(
    private val providerSnapshots: suspend () -> List<ScreenshotAiProviderSnapshot>,
    private val providerFor: (ScreenshotAiProviderId) -> ScreenshotAiProvider,
    private val audit: ScreenshotAiAuditStore,
    private val categoryCatalogProvider: suspend () -> CategoryRuntimeCatalog = { CategoryRuntimeCatalog.defaults() },
    private val personalContextProvider: suspend () -> String = { "" },
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val canResolveLearnedFields: suspend (ScreenshotAiFieldCandidate, CategoryRuntimeCatalog) -> Boolean = { _, _ -> false },
    private val availabilityClock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val capturePlan: (List<ScreenshotAiProviderConfig>) -> List<ScreenshotAiProviderConfig> = ScreenshotAiProviderRouting::captureCandidates
) {
    // Confirmed gateway errors or our own response deadline get one minute of
    // avoidance for this exact configuration. Caller cancellation, other unknown
    // network results and incomplete fields do not qualify.
    private val unavailableUntil = linkedMapOf<String, Long>()
    @Synchronized private fun coolingDown(key: String): Boolean {
        val until = unavailableUntil[key] ?: return false
        if (availabilityClock() < until) return true
        unavailableUntil.remove(key)
        return false
    }
    @Synchronized private fun rememberAvailability(key: String, result: ScreenshotAiProviderResult) {
        if (result is ScreenshotAiProviderResult.Success) unavailableUntil.remove(key)
        else if (result is ScreenshotAiProviderResult.Failure && result.retryable && (result.httpStatus in setOf(502, 503, 504) || result.outcomeUnknown)) {
            unavailableUntil[key] = availabilityClock() + 60_000L
            while (unavailableUntil.size > 32) unavailableUntil.remove(unavailableUntil.keys.first())
        }
    }

    constructor(
        settings: SecureScreenshotAiSettings,
        registry: ScreenshotAiProviderRegistry,
        audit: ScreenshotAiAuditStore,
        categoryCatalogProvider: suspend () -> CategoryRuntimeCatalog = { CategoryRuntimeCatalog.defaults() },
        personalContextProvider: suspend () -> String = { "" },
        nowMillis: () -> Long = System::currentTimeMillis,
        canResolveLearnedFields: suspend (ScreenshotAiFieldCandidate, CategoryRuntimeCatalog) -> Boolean = { _, _ -> false }
    ) : this(
        providerSnapshots = {
            ScreenshotAiProviderRouting.providersFor(ScreenshotAiTask.SCREENSHOT_IMPORT)
                .mapNotNull { settings.captureSnapshot(it) }
        },
        providerFor = registry::provider,
        audit = audit,
        categoryCatalogProvider = categoryCatalogProvider,
        personalContextProvider = personalContextProvider,
        nowMillis = nowMillis,
        canResolveLearnedFields = canResolveLearnedFields
    )

    private suspend fun canFinish(candidate: ScreenshotAiFieldCandidate, catalog: CategoryRuntimeCatalog): Boolean =
        ScreenshotAiCandidateUsefulness.isComplete(candidate, catalog) ||
            (ScreenshotAiCandidateUsefulness.missingFields(candidate, catalog).all { it in setOf("分类", "收支类型") } &&
                canResolveLearnedFields(candidate, catalog))

    suspend fun enrichScreenshot(
        captureKey: String,
        assetId: String?,
        candidates: List<OcrTextCandidate>,
        openImage: (() -> InputStream)?
): ScreenshotAiEnrichmentResult {
        val categoryCatalog = categoryCatalogProvider()
        val personalContext = personalContextProvider()
        // 先查结构化缓存；实际需要模型时才读取并编码原图，同轮备用模型复用一次编码。
        val imageDataUrl by lazy { openImage?.let(::asImageDataUrl) }
        val failures = mutableListOf<String>()
        var partialCandidate: ScreenshotAiFieldCandidate? = null
        val snapshots = providerSnapshots().associateBy { it.config.providerId }
        val available = ScreenshotAiProviderRouting.providersFor(ScreenshotAiTask.SCREENSHOT_IMPORT)
            .mapNotNull(snapshots::get).filter { it.config.enabled && !it.apiKey.isNullOrBlank() }
        val enabled = capturePlan(available.map { it.config }).mapNotNull { target ->
            snapshots[target.providerId]?.takeIf { it.config.enabled && target.enabled && !it.apiKey.isNullOrBlank() }
                ?.copy(config = target)
        }
        if (enabled.isEmpty()) {
            Log.w(AI_LOG_TAG, "模型兜底未调用：NO_ENABLED_ROUTED_MODEL，capture=$captureKey")
            return ScreenshotAiEnrichmentResult(candidates, failureReason = "没有可调用的图片模型，请启用并配置智谱、OpenRouter或DeepSeek服务")
        }

        val chainDeadline = availabilityClock() + 90_000L
        val blockedProviders = mutableSetOf<ScreenshotAiProviderId>()
        enabled.forEach { snapshot ->
            val config = snapshot.config
            if (config.providerId in blockedProviders) {
                failures += "${config.providerId.displayName} 本轮鉴权或余额异常，未重复调用同一密钥"
                return@forEach
            }
            val analysisIdentity = (ScreenshotAiAnalysisIdentity.create(config, categoryCatalog) + personalContext).sha256()
            audit.reusableCandidate(captureKey, analysisIdentity)
                ?.takeIf { canFinish(it, categoryCatalog) }?.let { cached ->
                Log.i(
                    AI_LOG_TAG,
                    "模型结构化复用：provider=${config.providerId.name} identity=${analysisIdentity.take(12)} capture=$captureKey"
                )
                return ScreenshotAiEnrichmentResult(candidates + cached.toEvidenceCandidate(), cached)
            }
            val availabilityKey = (config.toString() + "\u0000" + snapshot.apiKey.orEmpty()).sha256()
            if (coolingDown(availabilityKey)) {
                failures += "${config.providerId.displayName} 最近服务暂不可用，已避让并继续已配置备用服务"
                Log.i(AI_LOG_TAG, "跳过近期明确不可用服务：provider=${config.providerId.name}")
                return@forEach
            }
            val attemptCount = audit.attemptCount(captureKey, analysisIdentity)
            if (!ScreenshotAiRetryPolicy.canAttempt(attemptCount)) {
                Log.w(
                    AI_LOG_TAG,
                    "模型结构化达到有限重试上限：provider=${config.providerId.name} attempts=$attemptCount " +
                        "identity=${analysisIdentity.take(12)} capture=$captureKey"
                )
                failures += "${config.providerId.displayName} 达到短时重试上限，请稍后重试"
                return@forEach
            }
            val requestImage = imageDataUrl ?: return ScreenshotAiEnrichmentResult(
                candidates, partialCandidate, "无法读取截图原图，未调用模型"
            )
            val startedAt = nowMillis()
            Log.i(
                AI_LOG_TAG,
                "模型兜底开始：provider=${config.providerId.name} model=${config.model} capture=$captureKey"
            )
            val analyze = suspend { providerFor(config.providerId).analyze(
                config = config,
                apiKey = snapshot.apiKey,
                request = ScreenshotAiRequest(
                    captureKey = captureKey,
                    applicationId = AI_APPLICATION_ID,
                    taskType = SCREENSHOT_TASK_TYPE,
                    ocrText = "",
                    categorySchema = categoryCatalog.promptSchema(),
                    imageDataUrl = requestImage,
                    personalClassificationContext = personalContext
                )
            ) }
            // All candidates, including the last, have the same complete-response ceiling.
            // A successful earlier candidate ends the chain immediately.
            val remaining = chainDeadline - availabilityClock()
            if (remaining <= 0L) {
                failures += "本轮模型等待时间已用尽，原图保留待核对"
                return@forEach
            }
            val responseBudget = minOf(ScreenshotAiProviderRouting.responseBudgetMillis(config), remaining)
            val result = try {
                kotlinx.coroutines.withTimeoutOrNull(responseBudget) { analyze() }
                    ?: ScreenshotAiProviderResult.Failure(
                        "${config.providerId.displayName} 在本次等待预算内未完成识别，已停止等待；本次费用未知，继续已配置备用服务",
                        retryable = true, outcomeUnknown = true)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ScreenshotAiProviderResult.Failure(
                    "${config.providerId.displayName} 识别调用异常，本次费用未知，继续已配置备用服务",
                    retryable = false, outcomeUnknown = true)
            }
            if (result is ScreenshotAiProviderResult.Failure && result.httpStatus in setOf(401, 402)) {
                blockedProviders += config.providerId
            }
            rememberAvailability(availabilityKey, result)
            when (result) {
                is ScreenshotAiProviderResult.Success -> {
                    Log.i(
                        AI_LOG_TAG,
                        "模型结构化完成：provider=${config.providerId.name} capture=$captureKey " +
                            "fields=merchant:${!result.candidate.merchant.isNullOrBlank()}," +
                            "amount:${result.candidate.amount != null}," +
                            "category:${!result.candidate.categoryHint.isNullOrBlank()}," +
                            "product:${!(result.candidate.productName ?: result.candidate.remark).isNullOrBlank()}"
                    )
                    val complete = canFinish(result.candidate, categoryCatalog)
                    val missing = if (complete) emptyList() else ScreenshotAiCandidateUsefulness.missingFields(result.candidate, categoryCatalog)
                    audit.recordUsage(
                        captureKey = captureKey,
                        providerId = config.providerId,
                        model = config.model,
                        analysisIdentity = analysisIdentity,
                        result = result.copy(validationIssue = missing.takeIf { it.isNotEmpty() }?.joinToString("、")),
                        startedAt = startedAt,
                        completedAt = nowMillis()
                    )
                    if (!complete) {
                        // 保留整笔较完整结果；禁止把不同模型的交易字段拼接成一笔。
                        if (partialCandidate == null ||
                            ScreenshotAiCandidateUsefulness.missingFields(result.candidate, categoryCatalog).size <
                            ScreenshotAiCandidateUsefulness.missingFields(requireNotNull(partialCandidate), categoryCatalog).size
                        ) partialCandidate = result.candidate
                        failures += "${config.providerId.displayName} 已返回部分信息，识别时未能确认：" +
                            ScreenshotAiCandidateUsefulness.missingFields(result.candidate, categoryCatalog).joinToString("、")
                        Log.w(
                            AI_LOG_TAG,
                            "模型结构化没有可用于裁决的字段：provider=${config.providerId.name} " +
                                "identity=${analysisIdentity.take(12)} capture=$captureKey；不缓存并继续下一个模型"
                        )
                        return@forEach
                    }
                    audit.recordAnalysis(
                        captureKey = captureKey,
                        assetId = assetId,
                        providerId = config.providerId,
                        model = config.model,
                        analysisIdentity = analysisIdentity,
                        rawResponse = result.rawResponse,
                        candidate = result.candidate,
                        createdAt = nowMillis()
                    )
                    return ScreenshotAiEnrichmentResult(
                        candidates = candidates + result.candidate.toEvidenceCandidate(),
                        modelCandidate = result.candidate
                    )
                }
                is ScreenshotAiProviderResult.NotConfigured,
                is ScreenshotAiProviderResult.UnsupportedInput,
                is ScreenshotAiProviderResult.Failure -> {
                    failures += when (result) {
                        is ScreenshotAiProviderResult.Failure -> result.message
                        is ScreenshotAiProviderResult.NotConfigured -> result.message
                        is ScreenshotAiProviderResult.UnsupportedInput -> result.message
                        else -> "模型调用失败"
                    }
                    Log.w(
                        AI_LOG_TAG,
                        "模型兜底失败：provider=${config.providerId.name} result=${result::class.simpleName} capture=$captureKey"
                    )
                    audit.recordUsage(
                        captureKey = captureKey,
                        providerId = config.providerId,
                        model = config.model,
                        analysisIdentity = analysisIdentity,
                        result = result,
                        startedAt = startedAt,
                        completedAt = nowMillis()
                    )
                }
            }
        }
        return ScreenshotAiEnrichmentResult(candidates, partialCandidate, failures.joinToString("；"))
    }

    private fun asImageDataUrl(open: () -> InputStream): String? = runCatching {
        val bytes = open().use { input -> input.readBytesBounded(MAX_IMAGE_UPLOAD_BYTES) } ?: return null
        val upload = ScreenshotUploadImage.encode(bytes)
        "data:${upload.mime};base64," + Base64.encodeToString(upload.bytes, Base64.NO_WRAP)
    }.getOrNull()

    private fun InputStream.readBytesBounded(limit: Int): ByteArray? {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count <= 0) break
            if (output.size() + count > limit) return null
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun ScreenshotAiFieldCandidate.toEvidenceCandidate(): OcrTextCandidate {
        val text = buildList {
            merchant?.let { add("商户：$it") }
            amount?.let { add("实付金额：$it") }
            transactionTimeText?.let { add("交易时间：$it") }
            orderId?.takeIf(String::isNotBlank)?.let { add("订单号：$it") }
            platform?.let { add("平台：$it") }
            categoryHint?.let { add("分类建议：$it") }
            (productName ?: remark)?.let { add("商品服务：$it") }
            paymentMethod?.let { add("支付方式：$it") }
            rationale?.let { add("模型依据：$it") }
        }.joinToString("\n")
        return OcrTextCandidate(
            text = text,
            spatialText = text,
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.AI,
                preprocessKind = OcrPreprocessKind.AI_STRUCTURED
            )
        )
    }

    private companion object {
        const val MAX_IMAGE_UPLOAD_BYTES = 6 * 1024 * 1024
    }
}

internal object ScreenshotAiAnalysisIdentity {
    fun create(
        config: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig,
        categoryCatalog: CategoryRuntimeCatalog
    ): String = listOf(
        PROMPT_VERSION,
        categoryCatalog.fingerprint,
        config.providerId.name,
        config.model.trim(),
        config.baseUrl.trimEnd('/'),
        config.inputMode.name
    ).joinToString("|").sha256()
}

internal object ScreenshotAiRetryPolicy {
    private const val MAX_ATTEMPTS_PER_IDENTITY = 2

    fun canAttempt(previousAttempts: Int): Boolean = previousAttempts < MAX_ATTEMPTS_PER_IDENTITY
}

/**
 * 缓存和自动录入要求完整结果；不完整结果仍保留已知字段供复核。
 * isUsable 仅表示存在可用证据，不能代替 isComplete 放行自动录入。
 */
internal object ScreenshotAiCandidateUsefulness {
    fun missingFields(candidate: ScreenshotAiFieldCandidate, catalog: CategoryRuntimeCatalog): List<String> = buildList {
        if (candidate.merchant?.let(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant) != true &&
            candidate.productName.isNullOrBlank() && LedgerRemarkComposer.compose(candidate.ledgerRemark).isBlank()) add("交易内容")
        if (candidate.amount?.let { it.isFinite() && kotlin.math.abs(it) > 0.0 } != true) add("金额")
        if (catalog.canonicalAutomaticChoice(candidate.categoryHint?.let(catalog::resolveLabel)) == null) add("分类")
        if (candidate.eventType !in setOf("EXPENSE", "INCOME", "REFUND", "TRANSFER", "REPAYMENT")) add("收支类型")
        if (LedgerRemarkComposer.compose(candidate.ledgerRemark).isBlank()) add("备注")
        if (!candidate.transactionTimeText.isNullOrBlank() && candidate.transactionTimeText.modelTransactionTimestamp(System.currentTimeMillis(), candidate.transactionYearVisible) == null) add("交易时间")
    }

    fun isComplete(candidate: ScreenshotAiFieldCandidate, catalog: CategoryRuntimeCatalog): Boolean =
        candidate.eventType == "NOT_TRANSACTION" || missingFields(candidate, catalog).isEmpty()

    private val transactionTimePattern = Regex(
        "(?:20\\d{2})[-/.年](?:0?[1-9]|1[0-2])[-/.月](?:0?[1-9]|[12]\\d|3[01])"
    )

    fun isUsable(candidate: ScreenshotAiFieldCandidate, categoryCatalog: CategoryRuntimeCatalog): Boolean =
        candidate.merchant
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?.let(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant) == true ||
            candidate.amount?.let { it.isFinite() && kotlin.math.abs(it) > 0.0 } == true ||
            candidate.categoryHint?.let(categoryCatalog::resolveLabel) != null ||
            candidate.transactionTimeText?.let(transactionTimePattern::containsMatchIn) == true ||
            LedgerRemarkComposer.compose(candidate.productName ?: candidate.remark).isNotBlank()
}

private fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }

/**
 * OCR 只负责快速识别“这是不是交易页”；一旦用户配置了模型，交易页就必须进入模型
 * 结构化解析。不能让本地 OCR 自己先判“字段够了”而把模型变成几乎永远不会运行的例外。
 */
internal object ScreenshotAiFallbackPolicy {
    fun shouldEnrich(
        decision: com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisDecision,
        event: com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent?,
        rawText: String
    ): Boolean {
        @Suppress("UNUSED_VARIABLE")
        val ignoredLocalResult = decision to event
        return rawText.isTransactionPage()
    }

    private fun String.isTransactionPage(): Boolean {
        val normalized = replace('費', '费').replace('計', '计')
        val hasTransactionContext = Regex(
            "(?:交易成功|支付成功|账单详情|订单信息|支付时间|付款时间|交易时间|商品说明|收款方|商户全称|订单金额|实付)"
        ).containsMatchIn(normalized)
        return hasTransactionContext
    }
}

interface ScreenshotAiAuditStore {
    /** 同一截图、同一完整规则身份的成功结果才可复用。 */
    suspend fun reusableCandidate(
        captureKey: String,
        analysisIdentity: String
    ): ScreenshotAiFieldCandidate? = null

    /** 失败不会永久锁死截图，但每个规则身份必须有明确重试上限。 */
    suspend fun attemptCount(captureKey: String, analysisIdentity: String): Int = 0

    suspend fun recordUsage(
        captureKey: String,
        providerId: ScreenshotAiProviderId,
        model: String,
        analysisIdentity: String,
        result: ScreenshotAiProviderResult,
        startedAt: Long,
        completedAt: Long
    )

    suspend fun recordAnalysis(
        captureKey: String,
        assetId: String?,
        providerId: ScreenshotAiProviderId,
        model: String,
        analysisIdentity: String,
        rawResponse: String,
        candidate: ScreenshotAiFieldCandidate,
        createdAt: Long
    )
}

class RoomScreenshotAiAuditStore(
    private val usageDao: AiUsageDao,
    private val analysisDao: AiAnalysisDao,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : ScreenshotAiAuditStore {
    override suspend fun reusableCandidate(
        captureKey: String,
        analysisIdentity: String
    ): ScreenshotAiFieldCandidate? =
        analysisDao.latestForCaptureAndIdentity(captureKey, analysisIdentity)
            ?.candidateJson
            ?.let { payload -> runCatching { json.decodeFromString<ScreenshotAiFieldCandidate>(payload) }.getOrNull() }

    override suspend fun attemptCount(captureKey: String, analysisIdentity: String): Int =
        usageDao.listForCapture(captureKey).count {
            it.analysisIdentity == analysisIdentity && it.completedAt >= nowMillis() - 60_000L
        }

    override suspend fun recordUsage(
        captureKey: String,
        providerId: ScreenshotAiProviderId,
        model: String,
        analysisIdentity: String,
        result: ScreenshotAiProviderResult,
        startedAt: Long,
        completedAt: Long
    ) {
        val usage = (result as? ScreenshotAiProviderResult.Success)?.usage
        val status = when (result) {
            is ScreenshotAiProviderResult.Success -> if (result.validationIssue == null) "SUCCESS" else "INCOMPLETE"
            is ScreenshotAiProviderResult.NotConfigured -> "NOT_CONFIGURED"
            is ScreenshotAiProviderResult.UnsupportedInput -> "UNSUPPORTED_INPUT"
            is ScreenshotAiProviderResult.Failure -> if (result.outcomeUnknown) "UNKNOWN" else "FAILURE"
        }
        val message = when (result) {
            is ScreenshotAiProviderResult.Success -> result.validationIssue?.let { "请求已返回，但缺少可用字段：$it；继续备用模型" }.orEmpty()
            is ScreenshotAiProviderResult.NotConfigured -> result.message
            is ScreenshotAiProviderResult.UnsupportedInput -> result.message
            is ScreenshotAiProviderResult.Failure -> result.message
        }
        usageDao.insert(
            AiUsageEntity(
                captureKey = captureKey,
                applicationId = AI_APPLICATION_ID,
                taskType = SCREENSHOT_TASK_TYPE,
                analysisIdentity = analysisIdentity,
                providerId = providerId,
                model = model,
                inputTokens = usage?.inputTokens,
                outputTokens = usage?.outputTokens,
                costAmount = usage?.costAmount,
                providerCurrency = usage?.currency,
                balance = usage?.balance,
                status = status,
                errorMessage = message,
                createdAt = startedAt,
                completedAt = completedAt
            )
        )
    }

    override suspend fun recordAnalysis(
        captureKey: String,
        assetId: String?,
        providerId: ScreenshotAiProviderId,
        model: String,
        analysisIdentity: String,
        rawResponse: String,
        candidate: ScreenshotAiFieldCandidate,
        createdAt: Long
    ) {
        analysisDao.insert(
            AiAnalysisEntity(
                captureKey = captureKey,
                assetId = assetId,
                providerId = providerId,
                model = model,
                promptVersion = analysisIdentity,
                responseJson = rawResponse,
                candidateJson = json.encodeToString(candidate),
                createdAt = createdAt
            )
        )
    }

    private companion object {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    }
}
