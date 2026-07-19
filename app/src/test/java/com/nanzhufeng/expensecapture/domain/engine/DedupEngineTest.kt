package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupEngineTest {
    @Test
    fun detectsSameExpenseWithinTimeWindow() {
        val first = event(42.80, "美团", 1_000L, SourceType.WECHAT_PAY)
        val second = event(42.80, "美团外卖", 1_000L + 120_000L, SourceType.MEITUAN_MONTHLY_PAY)

        assertTrue(DedupEngine.isDuplicate(first, second))
    }

    @Test
    fun doesNotMergeRepaymentIntoOriginalExpense() {
        val expense = event(599.00, "京东", 1_000L, SourceType.JD_BAITIAO)
        val repayment = event(599.00, "京东白条还款", 1_000L + 60_000L, SourceType.ALIPAY, EventType.REPAYMENT)

        assertFalse(DedupEngine.isDuplicate(expense, repayment))
    }

    @Test
    fun doesNotMergeWhenEitherNormalizedMerchantIsBlank() {
        val blankMerchant = event(12.00, "未知", 1_000L, SourceType.ALIPAY, normalizedMerchant = " ")
        val merchant = event(12.00, "便利店", 1_000L + 60_000L, SourceType.WECHAT_PAY)

        assertFalse(DedupEngine.isDuplicate(blankMerchant, merchant))
        assertFalse(DedupEngine.isDuplicate(merchant, blankMerchant))
    }

    @Test
    fun doesNotMergeShortMerchantByContainsOnly() {
        val shortMerchant = event(8.00, "店", 1_000L, SourceType.ALIPAY, normalizedMerchant = "店")
        val longerMerchant = event(8.00, "便利店", 1_000L + 60_000L, SourceType.WECHAT_PAY, normalizedMerchant = "便利店")

        assertFalse(DedupEngine.isDuplicate(shortMerchant, longerMerchant))
    }

    @Test
    fun doesNotMergeWhenAmountDifferenceExceedsTolerance() {
        val first = event(42.80, "美团", 1_000L, SourceType.WECHAT_PAY)
        val second = event(42.82, "美团外卖", 1_000L + 60_000L, SourceType.MEITUAN_MONTHLY_PAY)

        assertFalse(DedupEngine.isDuplicate(first, second))
    }

    @Test
    fun doesNotMergeWhenTimeDifferenceExceedsWindow() {
        val first = event(42.80, "美团", 1_000L, SourceType.WECHAT_PAY)
        val second = event(42.80, "美团外卖", 1_000L + 10 * 60 * 1000L + 1L, SourceType.MEITUAN_MONTHLY_PAY)

        assertFalse(DedupEngine.isDuplicate(first, second))
    }

    @Test
    fun doesNotMergeNonExpenseEvents() {
        val expense = event(30.00, "便利店", 1_000L, SourceType.ALIPAY)
        val refund = event(30.00, "便利店", 1_000L + 60_000L, SourceType.ALIPAY, EventType.REFUND)
        val transfer = event(30.00, "便利店", 1_000L + 60_000L, SourceType.ALIPAY, EventType.TRANSFER)
        val abnormal = event(30.00, "便利店", 1_000L + 60_000L, SourceType.ALIPAY, EventType.ABNORMAL)

        assertFalse(DedupEngine.isDuplicate(expense, refund))
        assertFalse(DedupEngine.isDuplicate(expense, transfer))
        assertFalse(DedupEngine.isDuplicate(expense, abnormal))
    }

    private fun event(
        amount: Double,
        merchant: String,
        timestamp: Long,
        source: SourceType,
        eventType: EventType = EventType.EXPENSE,
        normalizedMerchant: String = MerchantNormalizer.normalize(merchant)
    ) = ParsedExpenseEvent(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant,
        rawText = merchant,
        l1Category = L1Category.OTHER_ABNORMAL,
        region = Region.CN,
        timestamp = timestamp,
        sourceType = source,
        eventType = eventType,
        confidence = 0.7
    )
}
