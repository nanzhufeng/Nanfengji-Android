package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity

enum class RateStatus { RESOLVED, PENDING }

enum class RateSource { CNY_SELF, ECB_FRANKFURTER }

enum class RateCacheStatus { RESOLVED, FAILED }

@Entity(
    tableName = "daily_exchange_rates",
    primaryKeys = ["currencyCode", "requestedEpochDay"]
)
data class DailyExchangeRateEntity(
    val currencyCode: String,
    val requestedEpochDay: Long,
    val referenceEpochDay: Long?,
    val rateToCny: Double?,
    val source: RateSource?,
    val fetchedAt: Long,
    val status: RateCacheStatus,
    val lastError: String = ""
)
