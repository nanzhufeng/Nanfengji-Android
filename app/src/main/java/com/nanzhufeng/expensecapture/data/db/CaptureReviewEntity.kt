package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState

@Entity(
    tableName = "capture_review_cases",
    indices = [
        Index(value = ["sourceKind", "sourceEvidenceId"], unique = true),
        Index(value = ["state", "createdAt"])
    ]
)
data class CaptureReviewEntity(
    @PrimaryKey val taskKey: String,
    val sourceKind: CaptureReviewSourceKind,
    val sourceEvidenceId: Long,
    val state: CaptureReviewState,
    val reasonCode: CaptureReviewIssueCode,
    val reasonMessage: String,
    val draftJson: String,
    val issuesJson: String,
    val linkedExpenseId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)
