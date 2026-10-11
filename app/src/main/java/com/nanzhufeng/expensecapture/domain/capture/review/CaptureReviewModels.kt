package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.serialization.Serializable

@Serializable
data class CaptureReviewDraft(
    val amount: Double? = null,
    val merchant: String? = null,
    val timestamp: Long? = null,
    val l1Category: L1Category? = null,
    val l2Category: String? = null,
    val sourceType: SourceType = SourceType.UNKNOWN,
    val region: Region = Region.CN,
    val eventType: EventType = EventType.EXPENSE,
    /** 面向用户的商品／服务备注；不得在待核对或自动确认过程中丢失。 */
    val ledgerNote: String = "",
    val rawText: String = "",
    /** 最终备注独立保存，商品语义 ledgerNote 继续供分类使用。 */
    val userRemark: String? = null
) {
    val displayRemark: String get() = userRemark ?: ledgerNote

    fun withUserRemark(input: String): CaptureReviewDraft = copy(userRemark = input.trim())

    val canConfirmDirectly: Boolean
        get() = missingRequiredFields().isEmpty()

    /** 表单提示、按钮和写入入口使用同一份校验；目录传入时同时检查分类是否仍启用。 */
    fun missingRequiredFields(catalog: CategoryRuntimeCatalog? = null): Set<String> = buildSet {
        if (amount == null || !amount.isFinite() || amount <= 0.0) add("amount")
        if (timestamp == null) add("timestamp")
        if (l1Category == null || l2Category.isNullOrBlank() ||
            (catalog != null && l2Category !in catalog.l2OptionsFor(l1Category))) add("category")
        if (eventType == EventType.ABNORMAL) add("eventType")
    }
}

@Serializable
enum class CaptureReviewIssueCode {
    MERCHANT_CONFLICT, AMOUNT_CONFLICT, MISSING_MERCHANT, MISSING_AMOUNT,
    CATEGORY_CONFLICT, STATUS_UNCERTAIN, MODEL_FAILURE, MODEL_NOT_TRANSACTION, EXTRACTION_DEFECT, AUTO_COMMIT_PREVIEW
}

@Serializable
data class CaptureReviewIssue(
    val code: CaptureReviewIssueCode,
    val message: String,
    val candidateValues: List<String> = emptyList()
)

@Serializable
data class CaptureReviewSuggestion(
    val draft: CaptureReviewDraft,
    val issues: List<CaptureReviewIssue>
)

@Serializable
enum class CaptureReviewSourceKind { SCREENSHOT, NOTIFICATION, MANUAL_IMAGE, TABLE_ROW }

@Serializable
enum class CaptureReviewState { PENDING, IMPORTED_CONFIRMED, IMPORTED_EDITED, USER_REJECTED }

data class CaptureReviewCase(
    val taskKey: String,
    val sourceKind: CaptureReviewSourceKind,
    val sourceEvidenceId: Long,
    val state: CaptureReviewState,
    val reasonCode: CaptureReviewIssueCode,
    val reasonMessage: String,
    val draft: CaptureReviewDraft,
    val issues: List<CaptureReviewIssue>,
    val linkedExpenseId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

/** 完整 AI 草稿只是在短暂倒计时内允许修改，不是需要用户处理的待核对任务。 */
val CaptureReviewCase.isAutoCommitPreview: Boolean
    get() = issues.any { it.code == CaptureReviewIssueCode.AUTO_COMMIT_PREVIEW }
