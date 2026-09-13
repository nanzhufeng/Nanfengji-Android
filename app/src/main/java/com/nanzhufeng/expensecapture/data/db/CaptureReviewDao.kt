package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import kotlinx.coroutines.flow.Flow

@Dao
interface CaptureReviewDao {
    @Query("SELECT * FROM capture_review_cases ORDER BY createdAt ASC, taskKey ASC")
    suspend fun listAll(): List<CaptureReviewEntity>

    @Query("DELETE FROM capture_review_cases")
    suspend fun deleteAll(): Int

    @Query("SELECT * FROM capture_review_cases WHERE state = 'PENDING' ORDER BY createdAt DESC, taskKey DESC")
    fun observePending(): Flow<List<CaptureReviewEntity>>

    @Query("SELECT COUNT(*) FROM capture_review_cases WHERE state = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM capture_review_cases WHERE taskKey = :taskKey LIMIT 1")
    suspend fun get(taskKey: String): CaptureReviewEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: CaptureReviewEntity): Long

    @Query("UPDATE capture_review_cases SET reasonCode = :reasonCode, reasonMessage = :reason, draftJson = :draftJson, issuesJson = :issuesJson, updatedAt = :now WHERE taskKey = :taskKey AND state = 'PENDING'")
    suspend fun refreshPending(taskKey: String, reasonCode: com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode, reason: String, draftJson: String, issuesJson: String, now: Long): Int

    @Query("UPDATE capture_review_cases SET state = :state, linkedExpenseId = :expenseId, reasonMessage = :reason, updatedAt = :now WHERE taskKey = :taskKey")
    suspend fun complete(taskKey: String, state: CaptureReviewState, expenseId: Long, reason: String, now: Long): Int

    @Query("UPDATE capture_review_cases SET state = 'USER_REJECTED', updatedAt = :now WHERE taskKey = :taskKey")
    suspend fun reject(taskKey: String, now: Long): Int
}
