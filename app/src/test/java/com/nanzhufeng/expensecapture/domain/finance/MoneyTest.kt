package com.nanzhufeng.expensecapture.domain.finance

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun resolvedForeignExpenseUsesItsOwnImmutableRate() {
        val expense = expense(
            region = Region.US,
            currencyCode = "USD",
            cnyRate = 7.25,
            rateStatus = RateStatus.RESOLVED,
            rateSource = RateSource.ECB_FRANKFURTER
        )

        assertEquals(725.0, expense.cnyAmountOrNull() ?: 0.0, 0.001)
    }

    @Test
    fun pendingForeignExpenseHasNoInventedCnyAmount() {
        val expense = expense(
            region = Region.HK,
            currencyCode = "HKD",
            cnyRate = null,
            rateStatus = RateStatus.PENDING,
            rateSource = null
        )

        assertNull(expense.cnyAmountOrNull())
    }

    private fun expense(
        region: Region,
        currencyCode: String,
        cnyRate: Double?,
        rateStatus: RateStatus,
        rateSource: RateSource?
    ) = ExpenseEntity(
        amount = 100.0,
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "测试",
        l1Category = L1Category.FOOD,
        region = region,
        currencyCode = currencyCode,
        cnyRate = cnyRate,
        rateStatus = rateStatus,
        rateSource = rateSource,
        timestamp = 1_752_508_800_000L,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "money-test"
    )
}
