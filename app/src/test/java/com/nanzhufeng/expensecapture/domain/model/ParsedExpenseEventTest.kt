package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ParsedExpenseEventTest {
    @Test
    fun ledgerNoteDefaultsToExistingRawTextForUnchangedImportPaths() {
        val event = event(rawText = "原始导入备注")

        assertEquals("原始导入备注", event.ledgerNote)
    }

    @Test
    fun ledgerNoteCanDifferFromOcrRawText() {
        val event = event(rawText = "账单详情\n支付方式\n牛肉汉堡").copy(ledgerNote = "牛肉汉堡")

        assertEquals("账单详情\n支付方式\n牛肉汉堡", event.rawText)
        assertEquals("牛肉汉堡", event.ledgerNote)
    }

    private fun event(rawText: String) = ParsedExpenseEvent(
        amount = 12.34,
        merchant = "测试商户",
        normalizedMerchant = "测试商户",
        rawText = rawText,
        l1Category = L1Category.FOOD,
        l2Category = "外卖聚餐",
        region = Region.CN,
        timestamp = 1_000L,
        sourceType = SourceType.IMAGE,
        eventType = EventType.EXPENSE,
        confidence = 0.9
    )
}
