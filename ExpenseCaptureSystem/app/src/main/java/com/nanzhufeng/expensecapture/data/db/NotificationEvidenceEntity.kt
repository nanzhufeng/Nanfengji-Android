package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType

@Entity(tableName = "notification_evidence")
data class NotificationEvidenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val rawText: String,
    val parsedAmount: Double?,
    val parsedMerchant: String?,
    val detectedSourceType: SourceType,
    val eventType: EventType,
    val timestamp: Long,
    val linkedExpenseId: Long?,
    val dedupGroupId: String?,
    val confidence: Double,
    val notificationKey: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val decision: NotificationCaptureDecision = NotificationCaptureDecision.REQUIRES_REVIEW,
    val decisionReason: String = ""
)
