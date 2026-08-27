package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import kotlinx.coroutines.flow.Flow

interface SubscriptionPlanRepository {
    fun observePlans(): Flow<List<SubscriptionPlanEntity>>
    suspend fun save(plan: SubscriptionPlanEntity): Long
    suspend fun pause(id: Long)
    suspend fun resume(id: Long)
    suspend fun archive(id: Long)
}
