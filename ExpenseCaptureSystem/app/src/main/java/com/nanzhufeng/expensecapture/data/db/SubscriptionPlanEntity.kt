package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence

@Entity(
    tableName = "subscription_plans",
    indices = [Index(value = ["planKey"], unique = true)]
)
data class SubscriptionPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planKey: String,
    val displayName: String,
    val merchant: String,
    val normalizedMerchant: String,
    val amount: Double,
    val l1Category: L1Category = L1Category.MEMBERSHIP,
    val region: Region,
    val currencyCode: String,
    val accountName: String,
    val l2Category: String,
    val note: String,
    val cadence: SubscriptionCadence,
    val billingMonth: Int?,
    val billingDay: Int,
    val effectiveStartEpochDay: Long,
    val paused: Boolean = false,
    val archivedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
