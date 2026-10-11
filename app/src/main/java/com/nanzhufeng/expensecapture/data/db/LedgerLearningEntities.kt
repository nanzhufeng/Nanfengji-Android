package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.domain.model.EventType

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** 仅保存自动截图流水首次被人工保存修改时的最小差异，不保存原始截图或完整 OCR。 */
@Entity(
    tableName = "ledger_learning_corrections",
    indices = [Index(value = ["state", "createdAt"]), Index(value = ["expenseId"], unique = true)]
)
data class LedgerLearningCorrectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val evidenceId: Long,
    val originalL1: L1Category,
    val originalL2: String,
    val correctedL1: L1Category,
    val correctedL2: String,
    val normalizedMerchant: String,
    val merchantSemantic: String,
    val productSemantic: String,
    val changedFields: String,
    val state: String = "PENDING",
    val createdAt: Long,
    val processedAt: Long? = null,
    val originalEventType: EventType? = null,
    val correctedEventType: EventType? = null,
    val originalSource: com.nanzhufeng.expensecapture.domain.model.SourceType? = null,
    val correctedSource: com.nanzhufeng.expensecapture.domain.model.SourceType? = null,
    val originalCurrencyCode: String? = null,
    val correctedCurrencyCode: String? = null,
    val originalRemark: String? = null,
    val correctedRemark: String? = null
)

/** 可清除的个人分类规则；运行时必须同时匹配商户和商品语义，不能退化为平台或商户兜底。 */
@Entity(
    tableName = "personal_category_rules",
    indices = [Index(value = ["normalizedMerchant", "enabled"]), Index(value = ["createdAt"])]
)
data class PersonalCategoryRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedMerchant: String,
    val requiredKeywords: String,
    val l1Category: L1Category,
    val l2Category: String,
    val rationale: String,
    val sourceCorrectionIds: String,
    val enabled: Boolean = true,
    /** ACTIVE 可自动应用；SHADOW 仅记录候选；其余状态绝不改写流水。 */
    val status: String = "ACTIVE",
    val evidenceCount: Int = 0,
    val appliedCount: Int = 0,
    val overriddenCount: Int = 0,
    val disabledReason: String = "",
    val lastAppliedAt: Long? = null,
    val lastOverriddenAt: Long? = null,
    val version: Int = 1,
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
