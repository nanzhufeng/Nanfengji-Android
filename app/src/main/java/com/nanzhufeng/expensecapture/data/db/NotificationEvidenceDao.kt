package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationEvidenceDao {
    @Query("SELECT * FROM notification_evidence ORDER BY id ASC")
    fun observeAll(): Flow<List<NotificationEvidenceEntity>>

    @Query("SELECT * FROM notification_evidence ORDER BY id ASC")
    suspend fun listAll(): List<NotificationEvidenceEntity>

    suspend fun findById(evidenceId: Long): NotificationEvidenceEntity? =
        listAll().firstOrNull { it.id == evidenceId }

    /** Detach only this row's links without loading unrelated evidence bodies. */
    @Query("""UPDATE notification_evidence SET linkedExpenseId = NULL, decision = 'REQUIRES_REVIEW',
        decisionReason = CASE WHEN decisionReason = '' THEN :reason ELSE decisionReason || '；' || :reason END
        WHERE linkedExpenseId = :expenseId""")
    suspend fun detachExpense(expenseId: Long, reason: String): Int

    @Query("DELETE FROM notification_evidence")
    suspend fun deleteAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(evidence: NotificationEvidenceEntity): Long

    @Update
    suspend fun update(evidence: NotificationEvidenceEntity)
}
