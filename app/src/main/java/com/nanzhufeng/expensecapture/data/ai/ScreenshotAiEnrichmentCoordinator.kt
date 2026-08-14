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
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiTask
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantTextRoleClassifier
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.security.MessageDigest

private const val AI_APPLICATION_ID = "nanfengji-android"
private const val SCREENSHOT_TASK_TYPE = "screenshot_capture"
private const val PROMPT_VERSION = "screenshot-transaction-v4-runtime-category-validity"
private const val AI_LOG_TAG = "NanfengScreenshotAi"

/** 模型结构化结果的唯一跨层载体；不要把类型字段重新解析成 OCR 文本。 */
data class ScreenshotAiEnrichmentResult(
    val candidates: List<OcrTextCandidate>,
    val modelCandidate: ScreenshotAiFieldCandidate? = null
)

/**
 * 本地 OCR 负责识别交易页和提供证据；已配置的模型负责整页结构化理解。AI 字段回到
 * 同一裁决核心，绝不直接写数据库或绕过去重。
 */
class ScreenshotAiEnrichmentCoordinator(
    private val settings: SecureScreenshotAiSettings,
    private val registry: ScreenshotAiProviderRegistry,
    private val audit: ScreenshotAiAuditStore,
    private val categoryCatalogProvider: suspend () -> CategoryRuntimeCatalog = { CategoryRuntimeCatalog.defaults() },
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun enrichWhenLocalUncertain(
        captureKey: String,
        assetId: String?,
        candidates: List<OcrTextCandidate>,
        openImage: (() -> InputStream)?
    ): ScreenshotAiEnrichmentResult {
        val rawText = candidates.flatMap(OcrTextCandidate::textVariants).joinToString("\n").trim()
        if (rawText.isBlank()) return ScreenshotAiEnrichmentResult(candidates)
        val categoryCatalog = categoryCatalogProvider()
        val localAnalysis = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisEngine
            .analyze(candidates, nowMillis(), categoryCatalog = categoryCatalog)
        if (!ScreenshotAiFallbackPolicy.shouldEnrich(
                decision = localAnalysis.decision,
                event = localAnalysis.event,
                rawText = rawText
            )
        ) {
            Log.d(AI_LOG_TAG, "模型结构化跳过：不是交易页，capture=$captureKey")
            return ScreenshotAiEnrichmentResult(candidates)
        }
        val modelSelection = settings.captureModelSelection()
        if (modelSelection == null) {
            Log.w(AI_LOG_TAG, "模型兜底未调用：CONFIG_BRIDGE_UNAVAILABLE，capture=$captureKey")
            return ScreenshotAiEnrichmentResult(candidates)
        }
        val routedModels = ScreenshotAiProviderRouting.modelsFor(ScreenshotAiTask.SCREENSHOT_IMPORT, modelSelection)
        val enabled = routedModels.mapNotNull { preset ->
            val providerId = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets.providerIdFor(preset)
            settings.captureSnapshot(providerId)
                ?.takeIf { snapshot -> snapshot.config.enabled && !snapshot.apiKey.isNullOrBlank() }
                ?.let { snapshot ->
                    snapshot.copy(config = snapshot.config.forRoutedPreset(preset))
                }
        }
        if (enabled.isEmpty()) {
            Log.w(AI_LOG_TAG, "模型兜底未调用：NO_ENABLED_ROUTED_MODEL，capture=$captureKey")
            return ScreenshotAiEnrichmentResult(candidates)
        }

        enabled.forEach { snapshot ->
            val config = snapshot.config
            val analysisIdentity = ScreenshotAiAnalysisIdentity.create(config, categoryCatalog)
            audit.reusableCandidate(captureKey, analysisIdentity)?.let { cached ->
                Log.i(
                    AI_LOG_TAG,
                    "模型结构化复用：provider=${config.providerId.name} identity=${analysisIdentity.take(12)} capture=$captureKey"
                )
                return ScreenshotAiEnrichmentResult(candidates + cached.toEvidenceCandidate(), cached)
            }
            val attemptCount = audit.attemptCount(captureKey, analysisIdentity)
            if (!ScreenshotAiRetryPolicy.canAttempt(attemptCount)) {
                Log.w(
                    AI_LOG_TAG,
                    "模型结构化达到有限重试上限：provider=${config.providerId.name} attempts=$attemptCount " +
                        "identity=${analysisIdentity.take(12)} capture=$captureKey"
                )
                return@forEach
            }
            val startedAt = nowMillis()
            Log.i(
                AI_LOG_TAG,
                "模型兜底开始：provider=${config.providerId.name} model=${config.model} capture=$captureKey"
            )
            val imageDataUrl = if (
                config.inputMode == ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE &&
                config.providerId.supportsImage
            ) {
                openImage?.let(::asImageDataUrl)
            } else {
                null
            }
            val result = registry.provider(config.providerId).analyze(
                config = config,
                apiKey = snapshot.apiKey,
                request = ScreenshotAiRequest(
                    captureKey = captureKey,
                    applicationId = AI_APPLICATION_ID,
                    taskType = SCREENSHOT_TASK_TYPE,
                    ocrText = rawText,
                    categorySchema = categoryCatalog.promptSchema(),
                    imageDataUrl = imageDataUrl
                )
            )
            when (result) {
                is ScreenshotAiProviderResult.Success -> {
                    Log.i(
                        AI_LOG_TAG,
                        "模型结构化完成：provider=${config.providerId.name} capture=$captureKey " +
                            "fields=merchant:${!result.candidate.merchant.isNullOrBlank()}," +
                            "amount:${result.candidate.amount != null}," +
                            "category:${!result.candidate.categoryHint.isNullOrBlank()}," +
                            "remark:${!result.candidate.remark.isNullOrBlank()}"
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
                    if (!ScreenshotAiCandidateUsefulness.isUsable(result.candidate, categoryCatalog)) {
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
        return ScreenshotAiEnrichmentResult(candidates)
    }

    private fun asImageDataUrl(open: () -> InputStream): String? = runCatching {
        val bytes = open().use { input -> input.readBytesBounded(MAX_IMAGE_UPLOAD_BYTES) } ?: return null
        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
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
            platform?.let { add("平台：$it") }
            categoryHint?.let { add("分类建议：$it") }
            remark?.let { add("备注：$it") }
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

    private fun ScreenshotAiProviderConfig.forRoutedPreset(
        preset: com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPreset
    ): ScreenshotAiProviderConfig = copy(
        model = preset.model,
        baseUrl = preset.baseUrl,
        inputMode = preset.inputMode
    )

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
 * 模型不需要同时填满多个字段；任一字段真正可用于裁决即可。这里只阻止操作文案、
 * 非正金额、已删除分类和空备注被当成“成功分析”永久缓存。
 */
internal object ScreenshotAiCandidateUsefulness {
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
            LedgerRemarkComposer.compose(candidate.remark).isNotBlank()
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
    private val analysisDao: AiAnalysisDao
) : ScreenshotAiAuditStore {
    override suspend fun reusableCandidate(
        captureKey: String,
        analysisIdentity: String
    ): ScreenshotAiFieldCandidate? =
        analysisDao.latestForCaptureAndIdentity(captureKey, analysisIdentity)
            ?.candidateJson
            ?.let { payload -> runCatching { json.decodeFromString<ScreenshotAiFieldCandidate>(payload) }.getOrNull() }

    override suspend fun attemptCount(captureKey: String, analysisIdentity: String): Int =
        usageDao.attemptCount(captureKey, analysisIdentity)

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
            is ScreenshotAiProviderResult.Success -> "SUCCESS"
            is ScreenshotAiProviderResult.NotConfigured -> "NOT_CONFIGURED"
            is ScreenshotAiProviderResult.UnsupportedInput -> "UNSUPPORTED_INPUT"
            is ScreenshotAiProviderResult.Failure -> "FAILURE"
        }
        val message = when (result) {
            is ScreenshotAiProviderResult.Success -> ""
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
