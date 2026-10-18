package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.finance.Money
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.Instant
import java.time.ZoneId

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["timestamp", "id"]),
        Index(value = ["source", "timestamp", "id"]),
        Index(value = ["l1Category", "timestamp", "id"]),
        Index(value = ["eventType", "includedInSpending", "timestamp", "id"]),
        Index(value = ["hiddenFromDefaultViews", "timestamp", "id"]),
        Index(value = ["dedupGroupId"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val refundAmount: Double = 0.0,
    val refundNote: String = "",
    val refundUpdatedAt: Long? = null,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val userRemark: String? = null,
    val l1Category: L1Category,
    val l2Category: String = "",
    val region: Region,
    val currencyCode: String = Money.currencyCode(region),
    val accountName: String = "",
    val importEvidence: String = "",
    val timestamp: Long,
    val source: SourceType,
    val confidence: Double,
    val userCorrected: Boolean = false,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val dedupGroupId: String,
    /** 用户选择“从列表移除”后为 true；记录与证据保留，仅默认视图不展示。 */
    val hiddenFromDefaultViews: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val cnyRate: Double? = if (currencyCode == "CNY") 1.0 else null,
    val rateReferenceEpochDay: Long? = if (currencyCode == "CNY") {
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    } else {
        null
    },
    val rateSource: RateSource? = if (currencyCode == "CNY") RateSource.CNY_SELF else null,
    val rateStatus: RateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING,
    /** 自动分类的最终来源；用户编辑不抹去原自动来源，供修正学习反向追踪。 */
    val decisionSource: String = "AUTOMATIC",
    /** 自动分类实际命中的 AI 泛化规则；null 代表未由该类规则覆盖。 */
    val appliedRuleId: Long? = null,
    /** 自动分类实际命中的离线个人记忆；null 代表未由该类记忆覆盖。 */
    val appliedMemoryId: Long? = null,
    /** 决策合同版本，便于未来安全演进而不重解释历史账本。 */
    val decisionVersion: Int = 1,
    /**
     * 人工修正已保存，但对应学习事件尚未原子写入时保留恢复快照。
     * 这不是“保存失败”：账单事实已经落库，后台会据此补齐学习事件。
     */
    val correctionLearningPending: Boolean = false,
    val correctionLearningOriginalL1: L1Category? = null,
    val correctionLearningOriginalL2: String = "",
    val correctionLearningOriginalSource: SourceType? = null,
    val correctionLearningOriginalEventType: EventType? = null,
    val correctionLearningOriginalCurrencyCode: String? = null,
    val correctionLearningOriginalRemark: String? = null
)
