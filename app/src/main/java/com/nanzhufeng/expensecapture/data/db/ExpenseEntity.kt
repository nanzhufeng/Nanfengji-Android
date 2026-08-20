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
        Index(value = ["hiddenFromDefaultViews", "timestamp", "id"])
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
    val rateStatus: RateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
)
