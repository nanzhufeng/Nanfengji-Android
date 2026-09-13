package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 不可变的截图自动录入阶段审计。
 *
 * 只保存管线状态与有限错误码，绝不保存原图、OCR 全文、账号信息或 API Key。
 */
@Entity(
    tableName = "screenshot_pipeline_stage",
    indices = [
        Index(value = ["mediaStoreId", "wallClockMillis"]),
        Index(value = ["stage", "wallClockMillis"])
    ]
)
data class ScreenshotPipelineStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaStoreId: Long,
    val capturedAtMillis: Long,
    val capturedAtClockSource: String,
    val stage: String,
    val outcome: String,
    val reasonCode: String,
    val detail: String = "",
    val processName: String,
    val appVersionCode: Long,
    val wallClockMillis: Long,
    val elapsedRealtimeMillis: Long
)
