package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {
    @Test
    fun parsesWechatExpense() {
        val event = NotificationParser.parse(
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "你向美团支付42.80元",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(42.80, event!!.amount, 0.001)
        assertEquals("美团", event.merchant)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals(Region.CN, event.region)
        assertEquals(SourceType.WECHAT_PAY, event.sourceType)
        assertEquals(EventType.EXPENSE, event.eventType)
    }

    @Test
    fun parsesJdBaitiaoExpense() {
        val event = NotificationParser.parse(
            packageName = "com.jingdong.app.mall",
            title = "京东白条",
            text = "白条支付成功，金额599.00元，商户京东",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(599.00, event!!.amount, 0.001)
        assertEquals(L1Category.SHOPPING, event.l1Category)
        assertEquals(SourceType.JD_BAITIAO, event.sourceType)
        assertEquals(EventType.EXPENSE, event.eventType)
    }

    @Test
    fun parsesMeituanMonthlyRepayment() {
        val event = NotificationParser.parse(
            packageName = "com.sankuai.meituan",
            title = "美团月付",
            text = "美团月付账单已还清42.80元",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.REPAYMENT, event!!.eventType)
    }

    @Test
    fun keepsFailedMerchantPaymentAsAbnormal() {
        val event = NotificationParser.parse(
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "你向美团支付42.80元失败",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.ABNORMAL, event!!.eventType)
        assertEquals(false, event.includedInSpending)
    }

    @Test
    fun keepsFailedJdBaitiaoPaymentAsAbnormal() {
        val event = NotificationParser.parse(
            packageName = "com.jingdong.app.mall",
            title = "京东白条",
            text = "白条支付失败，金额599.00元，商户京东",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.ABNORMAL, event!!.eventType)
        assertEquals(false, event.includedInSpending)
    }

    @Test
    fun keepsTimedOutMeituanMonthlyPaymentAsAbnormal() {
        val event = NotificationParser.parse(
            packageName = "com.sankuai.meituan",
            title = "美团月付",
            text = "月付支付超时42.80元",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.ABNORMAL, event!!.eventType)
        assertEquals(false, event.includedInSpending)
    }

    @Test
    fun keepsPendingMerchantPaymentAsAbnormal() {
        val event = NotificationParser.parse(
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "你向美团支付42.80元待支付",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.ABNORMAL, event!!.eventType)
        assertEquals(false, event.includedInSpending)
    }

    @Test
    fun ignoresTaobaoAndPinduoduoAsPrimarySources() {
        assertNull(
            NotificationParser.parse(
                packageName = "com.taobao.taobao",
                title = "淘宝",
                text = "订单已支付88.00元",
                timestamp = 1000L
            )
        )
        assertNull(
            NotificationParser.parse(
                packageName = "com.xunmeng.pinduoduo",
                title = "拼多多",
                text = "支付成功19.90元",
                timestamp = 1000L
            )
        )
    }

    @Test
    fun ignoresTaobaoAndPinduoduoPackageNamesEvenWithTrustedPaymentText() {
        assertNull(
            NotificationParser.parse(
                packageName = "com.taobao.taobao",
                title = "淘宝",
                text = "微信支付成功88.00元",
                timestamp = 1000L
            )
        )
        assertNull(
            NotificationParser.parse(
                packageName = "com.xunmeng.pinduoduo",
                title = "拼多多",
                text = "支付宝支付成功19.90元",
                timestamp = 1000L
            )
        )
    }

    @Test
    fun returnsNullForUnknownSource() {
        assertNull(
            NotificationParser.parse(
                packageName = "com.example.unknown",
                title = "普通通知",
                text = "消费88.00元",
                timestamp = 1000L
            )
        )
    }

    @Test
    fun returnsNullWhenAmountIsMissing() {
        assertNull(
            NotificationParser.parse(
                packageName = "com.tencent.mm",
                title = "微信支付",
                text = "你向美团支付成功",
                timestamp = 1000L
            )
        )
    }

    @Test
    fun parsesRealisticPlatformExpenseNotifications() {
        val cases = listOf(
            PlatformCase(
                packageName = "com.tencent.mm",
                title = "微信支付",
                text = "收款方：星巴克中国\n金额：¥32.00\n支付成功",
                amount = 32.00,
                merchant = "星巴克中国",
                source = SourceType.WECHAT_PAY,
                l1 = L1Category.FOOD
            ),
            PlatformCase(
                packageName = "com.eg.android.AlipayGphone",
                title = "支付宝",
                text = "付款成功 ￥43.80\n商家：鸭喜香轻柠茶",
                amount = 43.80,
                merchant = "鸭喜香轻柠茶",
                source = SourceType.ALIPAY,
                l1 = L1Category.FOOD
            ),
            PlatformCase(
                packageName = "com.cmbchina.ccd.pluto.cmbActivity",
                title = "招商银行动账提醒",
                text = "您尾号1234的储蓄卡07月09日10:21快捷支付人民币329.00元，商户：电波条纹毛衣",
                amount = 329.00,
                merchant = "电波条纹毛衣",
                source = SourceType.BANK_CARD,
                l1 = L1Category.SHOPPING
            ),
            PlatformCase(
                packageName = "com.icbc",
                title = "信用卡动账提醒",
                text = "您尾号6666信用卡消费人民币299.00元，商户XUMA25F/W卫衣",
                amount = 299.00,
                merchant = "XUMA25F/W卫衣",
                source = SourceType.CREDIT_CARD,
                l1 = L1Category.SHOPPING
            ),
            PlatformCase(
                packageName = "com.jingdong.app.mall",
                title = "京东白条",
                text = "白条支付成功，交易金额¥599.00，商户：京东自营",
                amount = 599.00,
                merchant = "京东自营",
                source = SourceType.JD_BAITIAO,
                l1 = L1Category.SHOPPING
            ),
            PlatformCase(
                packageName = "com.sankuai.meituan",
                title = "美团月付",
                text = "月付支付成功，商家：美团外卖，金额42.80元",
                amount = 42.80,
                merchant = "美团外卖",
                source = SourceType.MEITUAN_MONTHLY_PAY,
                l1 = L1Category.FOOD
            )
        )

        cases.forEach { sample ->
            val event = NotificationParser.parse(
                packageName = sample.packageName,
                title = sample.title,
                text = sample.text,
                timestamp = 1000L
            )

            assertNotNull("应该识别：${sample.title} ${sample.text}", event)
            assertEquals(sample.amount, event!!.amount, 0.001)
            assertEquals(sample.merchant, event.merchant)
            assertEquals(sample.source, event.sourceType)
            assertEquals(sample.l1, event.l1Category)
            assertEquals(EventType.EXPENSE, event.eventType)
            assertTrue(event.includedInSpending)
        }
    }

    @Test
    fun classifiesRealisticPlatformNonExpensesWithoutAddingSpending() {
        val nonExpenses = listOf(
            Triple("com.eg.android.AlipayGphone", "支付宝", "退款成功，已退回¥43.80，商家：鸭喜香轻柠茶") to EventType.REFUND,
            Triple("com.tencent.mm", "微信支付", "转账给张三 ¥200.00 已完成") to EventType.TRANSFER,
            Triple("com.cmbchina.ccd.pluto.cmbActivity", "招商银行", "您尾号1234账户收入人民币8000.00元，工资到账") to EventType.INCOME,
            Triple("com.sankuai.meituan", "美团月付", "美团月付自动还款42.80元成功") to EventType.REPAYMENT
        )

        nonExpenses.forEach { (sample, expectedType) ->
            val event = NotificationParser.parse(
                packageName = sample.first,
                title = sample.second,
                text = sample.third,
                timestamp = 1000L
            )

            assertNotNull("应该识别为非支出事件：${sample.second} ${sample.third}", event)
            assertEquals(expectedType, event!!.eventType)
            assertEquals(false, event.includedInSpending)
        }
    }

    private data class PlatformCase(
        val packageName: String,
        val title: String,
        val text: String,
        val amount: Double,
        val merchant: String,
        val source: SourceType,
        val l1: L1Category
    )
}
