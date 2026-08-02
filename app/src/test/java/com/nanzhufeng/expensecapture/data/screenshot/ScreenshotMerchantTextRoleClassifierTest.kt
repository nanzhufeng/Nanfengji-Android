package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotMerchantTextRoleClassifierTest {
    @Test
    fun `layout spacing and ocr joining never change non merchant roles`() {
        mapOf(
            "服务 超20分钟免单 送达赔2元 可叠加红包>" to MerchantTextRole.SERVICE_PROMISE,
            "服务超20分钟免单12:27后送达赔2.1元可叠加红包>" to MerchantTextRole.SERVICE_PROMISE,
            "服务｜超20分钟免单｜配送赔2元" to MerchantTextRole.SERVICE_PROMISE,
            "送至 星河商务中心2号楼3单元502 13800001234" to MerchantTextRole.ADDRESS_OR_CONTACT,
            "¥10 下1单,返10元外卖红包" to MerchantTextRole.PROMOTION_OR_BENEFIT,
            "支付方式｜支付宝免密支付" to MerchantTextRole.PAYMENT_FIELD,
            "改订单信息 联系商家" to MerchantTextRole.PAGE_ACTION,
            "进店>" to MerchantTextRole.PAGE_ACTION,
            "共5件 >" to MerchantTextRole.ORDER_METADATA
        ).forEach { (text, role) ->
            assertEquals(text, role, ScreenshotMerchantTextRoleClassifier.classify(text))
        }
    }

    @Test
    fun `role classifier does not reject a real store because of one shared word`() {
        listOf(
            "服务牛肉汤(中心店)>",
            "保障便利店>",
            "红包餐厅>"
        ).forEach { merchant ->
            assertTrue(merchant, ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant))
        }
    }
}
