package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiUsageDao {
    @Insert
    suspend fun insert(record: AiUsageEntity): Long

    @Query("SELECT COUNT(*) FROM ai_usage_records")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM ai_usage_records ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<AiUsageEntity>>

    @Query("SELECT * FROM ai_usage_records WHERE captureKey = :captureKey ORDER BY id")
    suspend fun listForCapture(captureKey: String): List<AiUsageEntity>

    @Query("SELECT COUNT(*) FROM ai_usage_records WHERE captureKey = :captureKey AND analysisIdentity = :analysisIdentity")
    suspend fun attemptCount(captureKey: String, analysisIdentity: String): Int
}
