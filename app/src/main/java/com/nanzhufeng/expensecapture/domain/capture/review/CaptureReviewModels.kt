package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.model.EventType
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
    val rawText: String = ""
) {
    val canConfirmDirectly: Boolean
        get() = amount != null && amount > 0.0 && !merchant.isNullOrBlank() &&
            timestamp != null && l1Category != null && !l2Category.isNullOrBlank()
}

@Serializable
enum class CaptureReviewIssueCode {
    MERCHANT_CONFLICT, AMOUNT_CONFLICT, MISSING_MERCHANT, MISSING_AMOUNT,
    CATEGORY_CONFLICT, STATUS_UNCERTAIN, EXTRACTION_DEFECT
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
