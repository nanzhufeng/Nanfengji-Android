package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Entity(
    tableName = "merchant_category_weights",
    primaryKeys = ["normalizedMerchant", "l1Category"]
)
data class MerchantCategoryWeightEntity(
    val normalizedMerchant: String,
    val l1Category: L1Category,
    val weight: Double,
    val lastUpdated: Long
)
