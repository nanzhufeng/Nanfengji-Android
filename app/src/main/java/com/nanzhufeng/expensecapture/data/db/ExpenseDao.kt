package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow

private const val ONE_SHOT_SOURCE_REPAIR_WHERE = """source = 'IMAGE' AND userCorrected = 0 AND correctionLearningPending = 0
          AND EXISTS (
            SELECT 1 FROM screenshot_evidence e WHERE e.linkedExpenseId = expenses.id
              AND e.sourceKind = 'ONE_SHOT_WINDOW' AND e.decision = 'IMPORTED'
          )
          AND NOT EXISTS (
            SELECT 1 FROM screenshot_evidence e WHERE e.linkedExpenseId = expenses.id
              AND e.sourceKind != 'ONE_SHOT_WINDOW' AND e.decision = 'IMPORTED'
          )"""

@Dao
interface ExpenseDao {
    @Query("SELECT COUNT(*) FROM expenses WHERE " + ONE_SHOT_SOURCE_REPAIR_WHERE)
    suspend fun pendingOneShotSourceReconciliationCount(): Int

    /** Atomic source-only correction, gated by exclusive original capture evidence. */
    @Query("UPDATE expenses SET source = 'ONE_SHOT_CAPTURE', updatedAt = :updatedAt WHERE " + ONE_SHOT_SOURCE_REPAIR_WHERE)
    suspend fun reconcileOneShotCaptureSources(updatedAt: Long): Int

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun countAll(): Int

    @Query("DELETE FROM expenses")
    suspend fun deleteAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    /** 已有账单必须原地更新，不能用 REPLACE 的“先删后插”破坏关联事实。 */
    @Update
    suspend fun update(expense: ExpenseEntity): Int

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ExpenseEntity?

    @Query(
        "UPDATE expenses SET rawText = :rawText, updatedAt = :updatedAt " +
            "WHERE id = :id AND userCorrected = 0"
    )
    suspend fun updateRawTextIfUncorrected(id: Long, rawText: String, updatedAt: Long): Int

    @Query("SELECT * FROM expenses WHERE importEvidence = :importEvidence LIMIT 1")
    suspend fun findByImportEvidence(importEvidence: String): ExpenseEntity?

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query(
        """
        UPDATE expenses SET
            cnyRate = :cnyRate,
            rateReferenceEpochDay = :referenceEpochDay,
            rateSource = :source,
            rateStatus = :resolvedStatus,
            updatedAt = :updatedAt
        WHERE currencyCode = :currencyCode
          AND timestamp >= :startInclusive
          AND timestamp < :endExclusive
          AND rateStatus = :pendingStatus
        """
    )
    suspend fun resolvePendingRate(
        currencyCode: String,
        startInclusive: Long,
        endExclusive: Long,
        cnyRate: Double,
        referenceEpochDay: Long,
        source: RateSource,
        resolvedStatus: RateStatus,
        pendingStatus: RateStatus,
        updatedAt: Long
    ): Int

    @Query("SELECT * FROM expenses WHERE timestamp BETWEEN :start AND :end AND includedInSpending = 1 ORDER BY timestamp DESC")
    suspend fun listIncludedExpenses(start: Long, end: Long): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE source = :source AND timestamp >= :start AND timestamp < :end ORDER BY timestamp DESC")
    suspend fun listBySourceAndPeriod(source: SourceType, start: Long, end: Long): List<ExpenseEntity>

    @Query("DELETE FROM expenses WHERE source = :source AND userCorrected = 0 AND timestamp >= :start AND timestamp < :end")
    suspend fun deleteUncorrectedBySourceAndPeriod(
        source: SourceType,
        start: Long,
        end: Long
    ): Int

    @Query("SELECT * FROM expenses ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ExpenseEntity>>

    @RawQuery(observedEntities = [ExpenseEntity::class])
    fun observeLedgerPage(query: SupportSQLiteQuery): Flow<List<ExpenseEntity>>

    @RawQuery(observedEntities = [ExpenseEntity::class])
    fun observeLedgerAmountFacts(query: SupportSQLiteQuery): Flow<List<LedgerAmountFact>>

    @RawQuery(observedEntities = [ExpenseEntity::class])
    fun observeLedgerCategoryFacts(query: SupportSQLiteQuery): Flow<List<LedgerCategoryFact>>

    @RawQuery(observedEntities = [ExpenseEntity::class])
    fun observeLedgerSummary(query: SupportSQLiteQuery): Flow<List<LedgerSummaryRow>>

    @RawQuery(observedEntities = [ExpenseEntity::class])
    fun observeLedgerSourceStatusesQuery(query: SupportSQLiteQuery): Flow<List<LedgerSourceStatusRow>>

    @Query(
        "SELECT source, COUNT(*) AS recordCount, MAX(timestamp) AS latestTimestamp " +
            "FROM expenses GROUP BY source"
    )
    fun observeLedgerSourceStatuses(): Flow<List<LedgerSourceStatusRow>>

    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    suspend fun listAll(): List<ExpenseEntity>

    /** 恢复未完成的最新修正；没有事件的历史自动流水另作一次性本地回填。 */
    @Query(
        """
        SELECT e.* FROM expenses e
        WHERE e.correctionLearningPending = 1
           OR (
              e.userCorrected = 1
              AND e.source NOT IN ('MANUAL', 'CSV', 'XLSX', 'SUBSCRIPTION_PLAN', 'UNKNOWN')
              AND NOT EXISTS (
                  SELECT 1 FROM correction_learning_events c WHERE c.expenseId = e.id
              )
          )
        ORDER BY e.updatedAt ASC, e.id ASC
        LIMIT :limit
        """
    )
    suspend fun listHistoricalAutomaticCorrectionsWithoutLearning(limit: Int): List<ExpenseEntity>

    @Query(
        "UPDATE expenses SET correctionLearningPending = 0, " +
            "correctionLearningOriginalL1 = NULL, correctionLearningOriginalL2 = '', " +
            "correctionLearningOriginalSource = NULL, correctionLearningOriginalEventType = NULL, correctionLearningOriginalCurrencyCode = NULL, correctionLearningOriginalRemark = NULL " +
            "WHERE id = :expenseId"
    )
    suspend fun clearCorrectionLearningRecovery(expenseId: Long): Int

    @Query("UPDATE expenses SET appliedRuleId = :ruleId, appliedMemoryId = :memoryId WHERE id = :expenseId")
    suspend fun updateAppliedLearningReferences(expenseId: Long, ruleId: Long?, memoryId: Long?): Int

    @Query("SELECT * FROM expenses WHERE dedupGroupId = :dedupGroupId LIMIT 1")
    suspend fun findByDedupGroupId(dedupGroupId: String): ExpenseEntity?

    @Query(
        """
        SELECT * FROM expenses
        WHERE normalizedMerchant = :normalizedMerchant
          AND amount BETWEEN :minAmount AND :maxAmount
          AND timestamp BETWEEN :start AND :end
          AND eventType = :eventType
          AND currencyCode = :currencyCode
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findSimilar(
        normalizedMerchant: String,
        minAmount: Double,
        maxAmount: Double,
        start: Long,
        end: Long,
        eventType: EventType,
        currencyCode: String
    ): ExpenseEntity?

    @Query(
        """
        SELECT * FROM expenses
        WHERE userCorrected = 0
          AND source = 'IMAGE'
          AND currencyCode = :currencyCode
          AND eventType = :eventType
          AND amount BETWEEN :minAmount AND :maxAmount
          AND timestamp BETWEEN :start AND :end
        ORDER BY ABS(timestamp - :targetTimestamp) ASC, id DESC
        LIMIT 2
        """
    )
    suspend fun findUncorrectedAmountTimeCandidates(
        minAmount: Double,
        maxAmount: Double,
        start: Long,
        end: Long,
        targetTimestamp: Long,
        currencyCode: String,
        eventType: EventType
    ): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE source = :source AND userCorrected = 0 AND timestamp BETWEEN :start AND :end AND rawText LIKE '%' || :merchant || '%' ORDER BY timestamp DESC")
    suspend fun findAutomaticImageCandidatesByMerchantEvidence(
        source: SourceType,
        merchant: String,
        start: Long,
        end: Long
    ): List<ExpenseEntity>

    @Query(
        """
        SELECT * FROM expenses
        WHERE eventType = :eventType
          AND includedInSpending = 1
          AND l1Category = :l1Category
          AND region = :region
          AND timestamp BETWEEN :start AND :end
          AND amount >= :minAmount
          AND (:normalizedMerchant = '' OR normalizedMerchant = :normalizedMerchant OR normalizedMerchant = '')
        ORDER BY ABS(amount - :minAmount) ASC, timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRefundTarget(
        l1Category: L1Category,
        region: Region,
        normalizedMerchant: String,
        minAmount: Double,
        start: Long,
        end: Long,
        eventType: EventType
    ): ExpenseEntity?
}
