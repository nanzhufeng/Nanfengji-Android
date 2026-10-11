package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.domain.model.EventType

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType

/**
 * 用户保存自动流水后的权威修正事件。它是 append-only 审计事实；不可外发的原因也必须留在这里，
 * 不能再用“没有证据/模型/网络”静默丢弃。
 */
@Entity(
    tableName = "correction_learning_events",
    indices = [
        Index(value = ["expenseId", "revision"], unique = true),
        Index(value = ["status", "updatedAt"]),
        Index(value = ["normalizedMerchant"]),
        Index(value = ["jobId"])
    ]
)
data class CorrectionLearningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val revision: Int,
    val sourceType: SourceType,
    val originalL1: L1Category,
    val originalL2: String,
    val correctedL1: L1Category,
    val correctedL2: String,
    val decisionSource: String,
    val correctedRuleId: Long? = null,
    val normalizedMerchant: String,
    /** 已脱敏的、仅用于本地匹配和经同意后的 AI 归纳的商品语义。 */
    val safeProductSemantic: String,
    val evidenceId: Long? = null,
    val evidenceState: String,
    val consentAtCreation: Boolean,
    val localApplied: Boolean,
    val excludedFromAi: Boolean = false,
    val status: String,
    val statusReason: String = "",
    val jobId: Long? = null,
    val usageId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val originalEventType: EventType? = null,
    val correctedEventType: EventType? = null,
    val originalSource: com.nanzhufeng.expensecapture.domain.model.SourceType? = null,
    val correctedSource: com.nanzhufeng.expensecapture.domain.model.SourceType? = null,
    val originalCurrencyCode: String? = null,
    val correctedCurrencyCode: String? = null,
    val originalRemark: String? = null,
    val correctedRemark: String? = null
)

/**
 * 离线个人分类记忆的一条可撤销贡献。每条记忆绑定一个修正事件，避免把同一笔流水的中间分类
 * 误累积为多份独立证据。
 */
@Entity(
    tableName = "personal_category_memories",
    indices = [
        Index(value = ["eventId"], unique = true),
        Index(value = ["expenseId", "enabled"]),
        Index(value = ["normalizedMerchant", "productFingerprint", "enabled"])
    ]
)
data class PersonalCategoryMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val expenseId: Long,
    val normalizedMerchant: String,
    /** 非空时才允许首次修正直接自动应用；空值只作观察，不做商户级覆盖。 */
    val productFingerprint: String,
    val l1Category: L1Category,
    val l2Category: String,
    val specificity: String,
    val enabled: Boolean = true,
    val pinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val lastAppliedAt: Long? = null
)

/** 可恢复的 AI 归纳任务；真实 HTTP 调用与它的 usageId 关联。 */
@Entity(
    tableName = "learning_jobs",
    indices = [Index(value = ["status", "nextRunAt"]), Index(value = ["idempotencyKey"], unique = true)]
)
data class LearningJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val idempotencyKey: String,
    val status: String,
    val statusReason: String = "",
    val attempt: Int = 0,
    val nextRunAt: Long? = null,
    val leaseUntil: Long? = null,
    val usageId: Long? = null,
    val errorCategory: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
