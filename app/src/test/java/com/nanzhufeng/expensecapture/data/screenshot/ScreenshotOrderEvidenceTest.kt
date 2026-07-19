package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotOrderEvidenceTest {
    @Test
    fun `Meituan order number label is extracted as an order identifier`() {
        val evidence = ScreenshotOrderEvidence.from(
            "订单信息\n商品费用\n合计¥41.1\n订单号码 302208351711172260",
            41.1
        )

        assertEquals("302208351711172260", evidence?.orderId)
    }

    @Test
    fun `grouped Meituan order number is normalized as one exact identifier`() {
        val evidence = ScreenshotOrderEvidence.from(
            "订单信息\n商品费用\n合计¥17.5\n订单号码 30220700 3980 1026 54",
            17.5
        )

        assertEquals("302207003980102654", evidence?.orderId)
    }

    @Test
    fun `same address and item count identify one order while page status is ignored`() {
        val deliveryPage = ScreenshotOrderEvidence.from(
            "订单信息\n配送地址天成时代商务广场(1号楼一单元914)\n商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)>\n共7件\n骑手正在为您送货\n合计¥32.93",
            32.93
        )
        val completedPage = ScreenshotOrderEvidence.from(
            "订单已完成\n订单信息\n配送地址天成时代商务广场(1号楼一单元914)\n商品费用\n福来魏·凉涼皮大王肉夹馍(泰元商业街店)>\n共7件\n合计¥32.93",
            32.93
        )

        assertEquals(deliveryPage?.deliveryAddress, completedPage?.deliveryAddress)
        assertEquals(deliveryPage?.itemCount, completedPage?.itemCount)
    }

    @Test
    fun `Taobao instant retail order keeps Taobao as the order platform`() {
        val evidence = ScreenshotOrderEvidence.from(
            "淘宝闪购\n订单信息\n商品费用\n共3件\n实付 ¥26.60",
            26.60
        )

        assertEquals(ScreenshotPlatform.TAOBAO, evidence?.platform)
    }

}
