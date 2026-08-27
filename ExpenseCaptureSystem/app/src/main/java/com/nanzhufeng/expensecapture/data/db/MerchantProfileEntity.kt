package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Entity(tableName = "merchant_profiles")
data class MerchantProfileEntity(
    @PrimaryKey val normalizedMerchant: String,
    val merchant: String,
    val preferredCategory: L1Category,
    val lastUpdated: Long,
    val totalCorrections: Int,
    val consistentCorrections: Int = 0
)
