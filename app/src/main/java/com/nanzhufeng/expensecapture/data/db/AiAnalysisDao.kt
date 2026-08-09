package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface AiAnalysisDao {
    @Insert
    suspend fun insert(record: AiAnalysisEntity): Long

    @Query("SELECT * FROM ai_analysis_records WHERE captureKey = :captureKey ORDER BY id")
    suspend fun listForCapture(captureKey: String): List<AiAnalysisEntity>

    @Query("SELECT * FROM ai_analysis_records WHERE captureKey = :captureKey ORDER BY id DESC LIMIT 1")
    suspend fun latestForCapture(captureKey: String): AiAnalysisEntity?

    @Query("SELECT * FROM ai_analysis_records WHERE captureKey = :captureKey AND promptVersion = :analysisIdentity ORDER BY id DESC LIMIT 1")
    suspend fun latestForCaptureAndIdentity(captureKey: String, analysisIdentity: String): AiAnalysisEntity?
}
