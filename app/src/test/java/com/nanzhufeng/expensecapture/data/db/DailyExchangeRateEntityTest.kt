package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyExchangeRateEntityTest {
    @Test
    fun cnyExpenseStartsWithResolvedSelfRate() {
        val expense = expense(region = Region.CN, currencyCode = "CNY")

        assertEquals(RateStatus.RESOLVED, expense.rateStatus)
        assertEquals(RateSource.CNY_SELF, expense.rateSource)
        assertEquals(1.0, expense.cnyRate ?: 0.0, 0.0)
    }

    @Test
    fun foreignExpenseWithoutSnapshotStartsPending() {
        val expense = expense(region = Region.US, currencyCode = "USD")

        assertEquals(RateStatus.PENDING, expense.rateStatus)
        assertNull(expense.rateSource)
        assertNull(expense.cnyRate)
    }

    private fun expense(region: Region, currencyCode: String) = ExpenseEntity(
        amount = 100.0,
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "测试",
        l1Category = L1Category.FOOD,
        region = region,
        currencyCode = currencyCode,
        timestamp = 1_752_508_800_000L,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "rate-test"
    )
}
