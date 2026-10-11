package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nanzhufeng.expensecapture.data.evidence.HistoricalEvidenceSource
import kotlinx.coroutines.flow.Flow

@Dao
interface ScreenshotEvidenceDao : HistoricalEvidenceSource {
    @Query("SELECT * FROM screenshot_evidence ORDER BY capturedAt DESC, id DESC")
    fun observeAll(): Flow<List<ScreenshotEvidenceEntity>>

    @Query("SELECT * FROM screenshot_evidence ORDER BY id")
    suspend fun listAll(): List<ScreenshotEvidenceEntity>

    @Query("SELECT * FROM screenshot_evidence ORDER BY capturedAt DESC, id DESC LIMIT 1")
    fun observeLatest(): Flow<ScreenshotEvidenceEntity?>

    @Query("SELECT * FROM screenshot_evidence WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun findByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity?

    @Query("SELECT * FROM screenshot_evidence WHERE linkedExpenseId = :expenseId AND decision = 'IMPORTED' ORDER BY id DESC LIMIT 1")
    suspend fun importedForExpense(expenseId: Long): ScreenshotEvidenceEntity?

    @Query("SELECT * FROM screenshot_evidence WHERE id = :evidenceId LIMIT 1")
    suspend fun findById(evidenceId: Long): ScreenshotEvidenceEntity?

    @Query("SELECT * FROM screenshot_evidence WHERE sourceKind = 'ONE_SHOT_WINDOW' AND decision = 'REQUIRES_REVIEW' AND decisionReason = '采集中' ORDER BY id LIMIT 100")
    suspend fun pendingWindowCaptures(): List<ScreenshotEvidenceEntity>

    @Query("SELECT * FROM screenshot_evidence WHERE linkedExpenseId IS NOT NULL AND decision IN ('IMPORTED', 'DUPLICATE') ORDER BY id DESC LIMIT :limit")
    suspend fun listAutomaticLedgerCandidates(limit: Int): List<ScreenshotEvidenceEntity>

    @Query("SELECT * FROM screenshot_evidence WHERE capturedAt BETWEEN :start AND :end AND linkedExpenseId IS NOT NULL AND decision IN ('IMPORTED', 'DUPLICATE') ORDER BY capturedAt DESC, id DESC")
    suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity>

    @Query(
        """
        SELECT screenshot_evidence.* FROM screenshot_evidence
        INNER JOIN expenses ON expenses.id = screenshot_evidence.linkedExpenseId
        WHERE screenshot_evidence.decision IN ('IMPORTED', 'DUPLICATE')
        ORDER BY screenshot_evidence.capturedAt DESC, screenshot_evidence.id DESC
        """
    )
    suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity>

    @Query("SELECT * FROM screenshot_evidence WHERE assetId IS NULL ORDER BY id LIMIT :limit")
    override suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity>

    @Query("UPDATE screenshot_evidence SET assetId = :assetId WHERE id = :evidenceId AND assetId IS NULL")
    override suspend fun linkAsset(evidenceId: Long, assetId: String): Int

    @Query("SELECT COUNT(*) FROM screenshot_evidence WHERE assetId IS NULL")
    override suspend fun countWithoutAsset(): Int

    /** Detach only this row's links without loading unrelated evidence bodies. */
    @Query("""UPDATE screenshot_evidence SET linkedExpenseId = NULL, decision = 'REQUIRES_REVIEW',
        decisionReason = CASE WHEN decisionReason = '' THEN :reason ELSE decisionReason || '；' || :reason END
        WHERE linkedExpenseId = :expenseId""")
    suspend fun detachExpense(expenseId: Long, reason: String): Int

    @Query("DELETE FROM screenshot_evidence")
    suspend fun deleteAll(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(evidence: ScreenshotEvidenceEntity): Long

    @Update
    suspend fun update(evidence: ScreenshotEvidenceEntity)
}
