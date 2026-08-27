package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId

/** 保留模型字段候选与原始响应，供后续纠错、复盘和重新裁决使用。 */
@Entity(
    tableName = "ai_analysis_records",
    indices = [
        Index(value = ["captureKey"]),
        Index(value = ["assetId"]),
        Index(value = ["createdAt"])
    ]
)
data class AiAnalysisEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val captureKey: String,
    val assetId: String?,
    val providerId: ScreenshotAiProviderId,
    val model: String,
    val promptVersion: String,
    val responseJson: String,
    val candidateJson: String,
    val createdAt: Long
)
