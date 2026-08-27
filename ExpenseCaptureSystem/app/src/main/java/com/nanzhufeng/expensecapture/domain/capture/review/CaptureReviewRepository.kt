package com.nanzhufeng.expensecapture.domain.capture.review

import kotlinx.coroutines.flow.Flow

interface CaptureReviewRepository {
    fun observePending(): Flow<List<CaptureReviewCase>>
    fun observePendingCount(): Flow<Int>
    suspend fun get(taskKey: String): CaptureReviewCase?
    suspend fun createPending(case: CaptureReviewCase): Boolean
    suspend fun completeImported(
        taskKey: String,
        edited: Boolean,
        expenseId: Long,
        duplicate: Boolean,
        reason: String,
        now: Long
    )
    suspend fun markUserRejected(taskKey: String, now: Long)
}
