package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Test

class EventTypeDetectorTest {
    @Test
    fun detectsNormalExpense() {
        assertEquals(EventType.EXPENSE, EventTypeDetector.detect("微信支付 支付成功 42.80元"))
    }

    @Test
    fun detectsRepayment() {
        assertEquals(EventType.REPAYMENT, EventTypeDetector.detect("支付宝 京东白条还款成功 599.00元"))
        assertEquals(EventType.REPAYMENT, EventTypeDetector.detect("美团月付 本月账单已还清 42.80元"))
    }

    @Test
    fun detectsRefundAndTransfer() {
        assertEquals(EventType.REFUND, EventTypeDetector.detect("退款成功 18.00元"))
        assertEquals(EventType.TRANSFER, EventTypeDetector.detect("转账到账 200.00元"))
    }
}
