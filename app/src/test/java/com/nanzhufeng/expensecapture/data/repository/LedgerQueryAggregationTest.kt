package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerQueryAggregationTest {
    @Test
    fun summaryUsesPerExpenseSnapshotsAndExcludesPendingForeignRates() {
        val summary = LedgerQueryAggregation.summary(
            listOf(
                summaryRow(Region.CN, "CNY", 1.0, RateStatus.RESOLVED, EventType.EXPENSE, true, 80.0, 1),
                summaryRow(Region.US, "USD", 7.2, RateStatus.RESOLVED, EventType.EXPENSE, true, 10.0, 1),
                summaryRow(Region.HK, "HKD", null, RateStatus.PENDING, EventType.EXPENSE, true, 10.0, 1),
                summaryRow(Region.CN, "CNY", 1.0, RateStatus.RESOLVED, EventType.REFUND, true, 5.0, 1),
                summaryRow(Region.US, "USD", 7.2, RateStatus.RESOLVED, EventType.INCOME, false, 2.0, 1)
            )
        )

        assertEquals(5, summary.recordCount)
        assertEquals(152.0, summary.spendingCny, 0.000_001)
        assertEquals(157.0, summary.outflowCny, 0.000_001)
        assertEquals(14.4, summary.incomeCny, 0.000_001)
        assertEquals(-142.6, summary.balanceCny, 0.000_001)
        assertEquals(1, summary.pendingForeignRateCount)
    }

    @Test
    fun categoryBucketsReuseEffectiveCategoryClassifierExactly() {
        val facts = listOf(
            fact(id = 3L, stored = L1Category.TRANSPORT, l2 = "打车公交", raw = "奶茶"),
            fact(id = 2L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "奶茶"),
            fact(id = 1L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "滴滴打车")
        )

        val buckets = LedgerQueryAggregation.categoryBuckets(facts)

        assertEquals(12.0, buckets.single { it.key == L1Category.FOOD.name }.spendingCny, 0.0)
        assertEquals(24.0, buckets.single { it.key == L1Category.TRANSPORT.name }.spendingCny, 0.0)
    }

    @Test
    fun effectiveCategoryFilterKeepsStoredAndInferredMatchesOnly() {
        val facts = listOf(
            fact(id = 3L, stored = L1Category.FOOD, l2 = "正餐", raw = ""),
            fact(id = 2L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "酸奶"),
            fact(id = 1L, stored = L1Category.OTHER_ABNORMAL, l2 = "", raw = "地铁票 乘车")
        )

        assertEquals(
            listOf(3L, 2L),
            LedgerQueryAggregation.filterEffectiveCategory(facts, L1Category.FOOD).map { it.id }
        )
    }

    @Test
    fun dayBucketsRespectTheRequestedZoneAndHalfOpenBoundaries() {
        val zone = ZoneId.of("Asia/Shanghai")
        val firstDay = LocalDate.of(2026, 7, 15)
        val facts = listOf(
            fact(id = 2L, timestamp = firstDay.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()),
            fact(id = 1L, timestamp = firstDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        )

        val buckets = LedgerQueryAggregation.buckets(
            facts = facts,
            dimension = LedgerBucketDimension.DAY,
            zoneId = zone
        )

        assertEquals(listOf("2026-07-16", "2026-07-15"), buckets.map { it.key })
        assertEquals(firstDay.startMillis(zone), buckets.last().startInclusive)
        assertEquals(firstDay.plusDays(1).startMillis(zone), buckets.last().endExclusive)
    }

    @Test
    fun merchantBucketsUseNormalizedMerchantAndStableAmountRanking() {
        val facts = listOf(
            fact(id = 3L, merchant = "商户甲", normalizedMerchant = "甲", amount = 10.0),
            fact(id = 2L, merchant = "商户乙", normalizedMerchant = "乙", amount = 20.0),
            fact(id = 1L, merchant = "商户甲", normalizedMerchant = "甲", amount = 10.0)
        )

        val buckets = LedgerQueryAggregation.merchantBuckets(facts)

        assertEquals(listOf("乙", "甲"), buckets.map { it.key })
        assertEquals(listOf(20.0, 20.0), buckets.map { it.spendingCny })
    }

    private fun summaryRow(
        region: Region,
        currencyCode: String,
        cnyRate: Double?,
        rateStatus: RateStatus,
        eventType: EventType,
        included: Boolean,
        amount: Double,
        count: Int
    ) = LedgerSummaryRow(
        region = region,
        eventType = eventType,
        includedInSpending = included,
        netAmount = amount,
        recordCount = count,
        currencyCode = currencyCode,
        cnyRate = cnyRate,
        rateStatus = rateStatus
    )

    private fun fact(
        id: Long,
        amount: Double = 12.0,
        timestamp: Long = 1_000L,
        stored: L1Category = L1Category.FOOD,
        l2: String = "正餐",
        merchant: String = "测试商户",
        normalizedMerchant: String = merchant,
        raw: String = ""
    ) = LedgerCategoryFact(
        id = id,
        amount = amount,
        refundAmount = 0.0,
        timestamp = timestamp,
        region = Region.CN,
        currencyCode = "CNY",
        cnyRate = 1.0,
        rateStatus = RateStatus.RESOLVED,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        source = SourceType.MANUAL,
        l1Category = stored,
        l2Category = l2,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant,
        rawText = raw
    )

    private fun LocalDate.startMillis(zoneId: ZoneId): Long =
        atStartOfDay(zoneId).toInstant().toEpochMilli()
}
