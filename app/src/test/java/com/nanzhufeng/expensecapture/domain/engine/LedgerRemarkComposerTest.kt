package com.nanzhufeng.expensecapture.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerRemarkComposerTest {
    @Test
    fun `page actions tracking fields and corrupt text are not product names`() {
        listOf("联系卖家", "查看物流", "订单编号 123456789012", "�锟斤拷�", "|||@@@###", "商品费用").forEach {
            assertEquals(it, "", LedgerRemarkComposer.compose(it))
        }
        assertEquals("维达抽纸 3层100抽", LedgerRemarkComposer.compose("维达抽纸 3层100抽"))
    }

    @Test
    fun directProductIsKeptWithoutPlatformMerchantOrFieldLabels() {
        assertEquals("牛肉汉堡", LedgerRemarkComposer.compose("牛肉汉堡"))
    }

    @Test
    fun genericPageWordsAndUnknownProductProduceBlankRemark() {
        assertEquals("", LedgerRemarkComposer.compose("商品费用"))
        assertEquals("", LedgerRemarkComposer.compose("账单详情"))
        assertEquals("", LedgerRemarkComposer.compose(null))
    }

    @Test
    fun directForeignFaceValueIsShownOnlyWithDirectProduct() {
        assertEquals(
            "Apple Gift Card（10美元）",
            LedgerRemarkComposer.compose("Apple Gift Card", "10美元")
        )
        assertEquals("", LedgerRemarkComposer.compose(null, "10美元"))
    }

    @Test
    fun evidenceOcrUsesOnlyDirectServiceOrProductAndOtherwiseReturnsBlank() {
        assertEquals(
            "Apple Gift Card（10美元）",
            LedgerRemarkComposer.fromOcrEvidence("支付成功\nApple Gift Card US\n面值 10美元\n账单详情")
        )
        assertEquals("水电缴费", LedgerRemarkComposer.fromOcrEvidence("苏州供电公司\n支付成功\n水费"))
        assertEquals("", LedgerRemarkComposer.fromOcrEvidence("美团\n商品费用\n订单信息\n合计¥41.10"))
    }

    @Test
    fun structuredProductHintKeepsReadableServiceButRemovesRechargePrefixAndTransactionId() {
        assertEquals(
            "阿里云服务购买",
            LedgerRemarkComposer.fromStructuredProductHints(
                listOf("充值：阿里云服务购买，业务交易号:CFP202608060538447305")
            )
        )
    }
}
