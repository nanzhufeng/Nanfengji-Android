package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscription_plans WHERE archivedAt IS NULL ORDER BY paused ASC, updatedAt DESC")
    fun observePlans(): Flow<List<SubscriptionPlanEntity>>

    @Query("SELECT * FROM subscription_plans WHERE paused = 0 AND archivedAt IS NULL ORDER BY id")
    suspend fun listRunnablePlans(): List<SubscriptionPlanEntity>

    @Query("SELECT * FROM subscription_plans ORDER BY id")
    suspend fun allPlans(): List<SubscriptionPlanEntity>

    @Query("SELECT * FROM subscription_plans WHERE id = :id LIMIT 1")
    suspend fun findPlanById(id: Long): SubscriptionPlanEntity?

    @Query("SELECT * FROM subscription_plans WHERE planKey = :planKey LIMIT 1")
    suspend fun findPlanByKey(planKey: String): SubscriptionPlanEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlan(plan: SubscriptionPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: SubscriptionPlanEntity)

    @Query("UPDATE subscription_plans SET paused = :paused, effectiveStartEpochDay = :effectiveStartEpochDay, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePauseState(id: Long, paused: Boolean, effectiveStartEpochDay: Long, updatedAt: Long)

    @Query("UPDATE subscription_plans SET archivedAt = :archivedAt, updatedAt = :archivedAt WHERE id = :id")
    suspend fun archivePlan(id: Long, archivedAt: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrenceIgnore(occurrence: SubscriptionOccurrenceEntity): Long

    @Query("UPDATE subscription_occurrences SET expenseId = :expenseId WHERE id = :occurrenceId")
    suspend fun updateOccurrenceExpenseId(occurrenceId: Long, expenseId: Long)

    @Query("SELECT * FROM subscription_occurrences WHERE planId = :planId ORDER BY scheduledAt")
    suspend fun occurrencesForPlan(planId: Long): List<SubscriptionOccurrenceEntity>

    @Query("SELECT * FROM subscription_occurrences ORDER BY scheduledAt")
    suspend fun allOccurrences(): List<SubscriptionOccurrenceEntity>

    @Query("SELECT * FROM subscription_occurrences WHERE expenseId = :expenseId LIMIT 1")
    suspend fun findOccurrenceByExpenseId(expenseId: Long): SubscriptionOccurrenceEntity?

    @Query("DELETE FROM subscription_occurrences")
    suspend fun deleteAllOccurrences(): Int

    @Query("DELETE FROM subscription_plans")
    suspend fun deleteAllPlans(): Int
}
