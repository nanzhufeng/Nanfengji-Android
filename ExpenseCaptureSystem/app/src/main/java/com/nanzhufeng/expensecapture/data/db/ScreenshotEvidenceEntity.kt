package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision

@Entity(
    tableName = "screenshot_evidence",
    indices = [Index(value = ["mediaStoreId"], unique = true)]
)
data class ScreenshotEvidenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaStoreId: Long?,
    val contentUri: String,
    val capturedAt: Long,
    val observedAt: Long,
    val rawText: String,
    val parsedAmount: Double? = null,
    val parsedMerchant: String? = null,
    val linkedExpenseId: Long? = null,
    val decision: ScreenshotCaptureDecision,
    val decisionReason: String,
    val analysisSummary: String = "",
    val assetId: String? = null,
    @ColumnInfo(defaultValue = "'AUTO_SCREENSHOT'")
    val sourceKind: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT
)
