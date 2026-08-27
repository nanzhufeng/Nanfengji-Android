package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion

enum class NotificationCaptureDecision {
    IMPORTED,
    DUPLICATE,
    REQUIRES_REVIEW,
    REJECTED_PENDING,
    REJECTED_FAILURE
}

data class NotificationCaptureEvaluation(
    val decision: NotificationCaptureDecision,
    val reason: String,
    val parsedEvent: ParsedExpenseEvent? = null,
    val reviewSuggestion: CaptureReviewSuggestion? = null
)
