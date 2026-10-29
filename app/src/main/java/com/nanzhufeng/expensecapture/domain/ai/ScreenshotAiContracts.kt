package com.nanzhufeng.expensecapture.domain.ai

import kotlinx.serialization.Serializable

/** 云端模型仅提供可追溯候选；最终入账仍由截图裁决用例统一执行。 */
enum class ScreenshotAiProviderId(
    val displayName: String,
    val supportsImage: Boolean
) {
    /** 历史存储槽位保留 QWEN 名称，用户可见服务已迁移为智谱。 */
    QWEN("智谱", true),
    DEEPSEEK("DeepSeek", true),
    OPEN_ROUTER("OpenRouter", true),
    /** 历史调用账本兼容标识；不是可配置模型服务，也不可进入调用调度。 */
    NANFENG_AI("南枫 AI", true)
}

enum class ScreenshotAiInputMode {
    OCR_TEXT_ONLY,
    OCR_TEXT_AND_IMAGE
}

data class ScreenshotAiProviderConfig(
    val providerId: ScreenshotAiProviderId,
    val enabled: Boolean = false,
    val baseUrl: String,
    val model: String,
    val inputMode: ScreenshotAiInputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY,
    val balanceEndpoint: String? = null
)

data class ScreenshotAiRequest(
    val captureKey: String,
    val applicationId: String,
    val taskType: String,
    val ocrText: String,
    val categorySchema: String,
    val imageDataUrl: String? = null,
    val personalClassificationContext: String = ""
)

/**
 * 编辑后的账本修正仅以最小化的商品／服务语义和字段差异构成批次；禁止附带截图、订单号、
 * 地址、账号或原始 OCR。外部模型只归纳规则提案，不能直接修改账本。
 */
data class LedgerLearningAiRequest(
    val categorySchema: String,
    val correctionSamples: String
)

data class LedgerLearningAiProposal(
    val sourceCorrectionIds: List<Long>,
    val merchant: String,
    val requiredKeywords: List<String>,
    val categoryHint: String,
    val rationale: String,
    val eventType: String? = null,
    val platform: String? = null,
    val currencyCode: String? = null,
    val remark: String? = null
)

/**
 * 修正学习调用的安全返回元数据。规则内容与 Token/金额元数据分开保存，
 * 以便调用台账可以如实显示本地金额估算，而不持久化提示词或响应正文。
 */
data class LedgerLearningAiResult(
    val proposals: List<LedgerLearningAiProposal>,
    val usage: ScreenshotAiUsage = ScreenshotAiUsage()
)

@Serializable
data class ScreenshotAiFieldCandidate(
    val merchant: String? = null,
    /** 同一订单页同时可见的品牌、门店或别称；用于归入同一商户学习组。 */
    val merchantAliases: List<String> = emptyList(),
    val amount: Double? = null,
    val transactionTimeText: String? = null,
    val platform: String? = null,
    val categoryHint: String? = null,
    /** 原图中可见的商品或服务名称，用于截图记录和同商家多分类时的辅助学习。 */
    val productName: String? = null,
    /** 兼容已入队的旧模型响应；新请求一律使用 productName。 */
    val remark: String? = null,
    val paymentMethod: String? = null,
    val rationale: String? = null,
    val eventType: String? = null,
    /** 模型按备注规则生成的最终展示值；与用于分类学习的 productName 分开。 */
    val ledgerRemark: String? = null,
    /** Optional strongest order identity, never a recording prerequisite. */
    val orderId: String? = null,
    /** Whether the year is actually visible; false forbids a model-invented year. Null reads legacy results. */
    val transactionYearVisible: Boolean? = null
)

data class ScreenshotAiUsage(
    val inputTokens: Long? = null,
    val outputTokens: Long? = null,
    val costAmount: Double? = null,
    val currency: String? = null,
    val balance: Double? = null
)

/** 服务端模型清单，只保存可调用的模型标识与同步时间，不保存密钥或响应正文。 */
data class ScreenshotAiModelCatalogResult(
    val modelIds: List<String> = emptyList(),
    val failureReason: String? = null
) {
    val isSuccess: Boolean get() = failureReason == null
}

sealed interface ScreenshotAiProviderResult {
    data class Success(
        val candidate: ScreenshotAiFieldCandidate,
        val rawResponse: String,
        val usage: ScreenshotAiUsage = ScreenshotAiUsage(),
        val validationIssue: String? = null
    ) : ScreenshotAiProviderResult

    data class NotConfigured(val message: String) : ScreenshotAiProviderResult
    data class UnsupportedInput(val message: String) : ScreenshotAiProviderResult
    data class Failure(val message: String, val retryable: Boolean, val httpStatus: Int? = null, val outcomeUnknown: Boolean = false) : ScreenshotAiProviderResult
}

interface ScreenshotAiProvider {
    val providerId: ScreenshotAiProviderId

    suspend fun analyze(
        config: ScreenshotAiProviderConfig,
        apiKey: String?,
        request: ScreenshotAiRequest
    ): ScreenshotAiProviderResult

    suspend fun queryBalance(
        config: ScreenshotAiProviderConfig,
        apiKey: String?
    ): ScreenshotAiProviderResult

    /** 读取服务端当前可用模型，设置页只能从这份清单选择，不能手写模型标识。 */
    suspend fun listModels(
        config: ScreenshotAiProviderConfig,
        apiKey: String?
    ): ScreenshotAiModelCatalogResult = ScreenshotAiModelCatalogResult(
        failureReason = "当前模型服务不支持同步模型清单"
    )

    /** 默认拒绝，避免旧 Provider 或未配置服务意外上传用户修正记录。 */
    suspend fun summarizeLedgerCorrections(
        config: ScreenshotAiProviderConfig,
        apiKey: String?,
        request: LedgerLearningAiRequest
    ): Result<LedgerLearningAiResult> = Result.failure(
        UnsupportedOperationException("当前模型服务不支持账本修正学习")
    )

}
