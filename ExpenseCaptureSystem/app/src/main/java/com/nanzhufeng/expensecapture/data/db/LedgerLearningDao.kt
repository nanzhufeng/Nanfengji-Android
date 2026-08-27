package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface LedgerLearningDao {
    @Query("SELECT * FROM ledger_learning_corrections ORDER BY id")
    suspend fun listAllCorrections(): List<LedgerLearningCorrectionEntity>

    @Query("SELECT * FROM personal_category_rules ORDER BY id")
    suspend fun listAllRules(): List<PersonalCategoryRuleEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCorrection(correction: LedgerLearningCorrectionEntity): Long

    @Query("SELECT * FROM ledger_learning_corrections WHERE state = 'PENDING' AND createdAt >= :consentSince ORDER BY createdAt, id LIMIT :limit")
    suspend fun listPendingSince(consentSince: Long, limit: Int): List<LedgerLearningCorrectionEntity>

    @Query("UPDATE ledger_learning_corrections SET state = 'EXCLUDED_BY_CONSENT', processedAt = :processedAt WHERE state = 'PENDING' AND createdAt < :consentSince")
    suspend fun excludePendingBefore(consentSince: Long, processedAt: Long): Int

    @Query("UPDATE ledger_learning_corrections SET state = :state, processedAt = :processedAt WHERE id IN (:ids)")
    suspend fun markProcessed(ids: List<Long>, state: String, processedAt: Long): Int

    @Query("DELETE FROM ledger_learning_corrections")
    suspend fun deleteCorrections(): Int

    @Query("SELECT * FROM personal_category_rules WHERE normalizedMerchant = :normalizedMerchant AND enabled = 1 AND status = 'ACTIVE' ORDER BY updatedAt DESC, id DESC")
    suspend fun enabledRulesForMerchant(normalizedMerchant: String): List<PersonalCategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: PersonalCategoryRuleEntity): Long

    @Query("UPDATE personal_category_rules SET appliedCount = appliedCount + 1, lastAppliedAt = :now, updatedAt = :now WHERE id = :ruleId AND enabled = 1 AND status = 'ACTIVE'")
    suspend fun markRuleApplied(ruleId: Long, now: Long): Int

    @Query(
        "UPDATE personal_category_rules SET overriddenCount = overriddenCount + 1, lastOverriddenAt = :now, updatedAt = :now, " +
            "status = CASE WHEN evidenceCount <= 2 THEN 'DISABLED' ELSE 'SHADOW' END, " +
            "enabled = CASE WHEN evidenceCount <= 2 THEN 0 ELSE enabled END, " +
            "disabledReason = CASE WHEN evidenceCount <= 2 THEN 'USER_OVERRODE' ELSE 'USER_OVERRIDE_REVIEW' END " +
            "WHERE id = :ruleId"
    )
    suspend fun registerUserOverride(ruleId: Long, now: Long): Int

    @Query("DELETE FROM personal_category_rules")
    suspend fun deleteRules(): Int
}
