package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId

/** 每次模型调用的不可变审计行；不保存 API Key，也不把原图复制到这里。 */
@Entity(
    tableName = "ai_usage_records",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["providerId", "model"]),
        Index(value = ["applicationId", "taskType"]),
        Index(value = ["captureKey"]),
        Index(value = ["captureKey", "analysisIdentity"])
    ]
)
data class AiUsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val captureKey: String,
    val applicationId: String,
    val taskType: String,
    /** 提示词、分类目录、供应商、模型和输入方式共同形成的规则身份。 */
    val analysisIdentity: String = "",
    val providerId: ScreenshotAiProviderId,
    val model: String,
    val inputTokens: Long? = null,
    val outputTokens: Long? = null,
    val costAmount: Double? = null,
    val providerCurrency: String? = null,
    val balance: Double? = null,
    val status: String,
    val errorMessage: String = "",
    val createdAt: Long,
    val completedAt: Long
)
