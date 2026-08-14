package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface LedgerLearningDao {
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

    @Query("SELECT * FROM personal_category_rules WHERE normalizedMerchant = :normalizedMerchant AND enabled = 1 ORDER BY updatedAt DESC, id DESC")
    suspend fun enabledRulesForMerchant(normalizedMerchant: String): List<PersonalCategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: PersonalCategoryRuleEntity): Long

    @Query("DELETE FROM personal_category_rules")
    suspend fun deleteRules(): Int
}
