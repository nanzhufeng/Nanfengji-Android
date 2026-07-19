package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

data class LedgerAmountFact(
    val id: Long,
    val amount: Double,
    val refundAmount: Double,
    val timestamp: Long,
    val region: Region,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val source: SourceType,
    val l1Category: L1Category,
    val currencyCode: String = if (region == Region.CN) "CNY" else if (region == Region.HK) "HKD" else "USD",
    val cnyRate: Double? = if (currencyCode == "CNY") 1.0 else null,
    val rateStatus: RateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
)

data class LedgerCategoryFact(
    val id: Long,
    val amount: Double,
    val refundAmount: Double,
    val timestamp: Long,
    val region: Region,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val source: SourceType,
    val l1Category: L1Category,
    val l2Category: String,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val currencyCode: String = if (region == Region.CN) "CNY" else if (region == Region.HK) "HKD" else "USD",
    val cnyRate: Double? = if (currencyCode == "CNY") 1.0 else null,
    val rateStatus: RateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
)

data class LedgerSummaryRow(
    val region: Region,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val netAmount: Double,
    val recordCount: Int,
    val currencyCode: String = if (region == Region.CN) "CNY" else if (region == Region.HK) "HKD" else "USD",
    val cnyRate: Double? = if (currencyCode == "CNY") 1.0 else null,
    val rateStatus: RateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
)

data class LedgerSourceStatusRow(
    val source: SourceType,
    val recordCount: Int,
    val latestTimestamp: Long?
)
