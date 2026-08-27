package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotPlatformEvidenceClassifierTest {
    @Test
    fun everySupportedPlatformHasOneExplicitSourceMapping() {
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, ScreenshotPlatform.MEITUAN.sourceType)
        assertEquals(SourceType.ALIPAY, ScreenshotPlatform.ALIPAY.sourceType)
        assertEquals(SourceType.WECHAT_PAY, ScreenshotPlatform.WECHAT_PAY.sourceType)
        assertEquals(SourceType.JD_BAITIAO, ScreenshotPlatform.JD.sourceType)
        assertEquals(SourceType.PINDUODUO, ScreenshotPlatform.PINDUODUO.sourceType)
        assertEquals(SourceType.BANK_CARD, ScreenshotPlatform.BANK_CARD.sourceType)
        assertEquals(SourceType.IMAGE, ScreenshotPlatform.DIDI.sourceType)
        assertEquals(SourceType.IMAGE, ScreenshotPlatform.GAODE.sourceType)
    }

    @Test
    fun merchantPlatformWinsOverAlipayContainer() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("账单详情", PlatformEvidenceArea.ORDER_HEADER),
                line("全部账单", PlatformEvidenceArea.ORDER_HEADER),
                line("收款方：京东商城", PlatformEvidenceArea.MERCHANT),
                line("付款方式：花呗", PlatformEvidenceArea.PAYMENT)
            )
        )

        assertEquals(ScreenshotPlatform.JD, decision.platform)
        assertEquals(PlatformDecisionTier.CORROBORATED_BRAND, decision.tier)
    }

    @Test
    fun alipayNeedsCorroboratedBillStructureOrBrandAndOrderContext() {
        assertEquals(
            ScreenshotPlatform.OTHER,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line("账单详情", PlatformEvidenceArea.ORDER_HEADER))
            ).platform
        )
        assertEquals(
            ScreenshotPlatform.ALIPAY,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(
                    line("账单详情", PlatformEvidenceArea.ORDER_HEADER),
                    line("全部账单", PlatformEvidenceArea.ORDER_HEADER)
                )
            ).platform
        )
        assertEquals(
            ScreenshotPlatform.OTHER,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line("付款方式：花呗", PlatformEvidenceArea.PAYMENT))
            ).platform
        )
        assertEquals(
            ScreenshotPlatform.ALIPAY,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(
                    line("支付宝", PlatformEvidenceArea.ORDER_HEADER),
                    line("交易金额 ¥17.50", PlatformEvidenceArea.SETTLEMENT)
                )
            ).platform
        )
    }

    @Test
    fun alipayBillStructureSurvivesOneCharacterBillDetailHeaderOcrError() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("账单详惰", PlatformEvidenceArea.ORDER_HEADER),
                line("全部账单", PlatformEvidenceArea.ORDER_HEADER),
                line("付款方式 中国银行储蓄卡(7460)", PlatformEvidenceArea.PAYMENT),
                line("支付时间 2026-07-22 17:38:24", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )

        assertEquals(ScreenshotPlatform.ALIPAY, decision.platform)
        assertEquals(PlatformDecisionTier.CORROBORATED_COMBINATION, decision.tier)
    }

    @Test
    fun explicitPlatformBrandsNeedIndependentOrderContext() {
        val cases = listOf(
            "滴滴出行" to ScreenshotPlatform.DIDI,
            "微信支付" to ScreenshotPlatform.WECHAT_PAY,
            "拼多多" to ScreenshotPlatform.PINDUODUO,
            "京东" to ScreenshotPlatform.JD
        )

        cases.forEach { (text, platform) ->
            assertEquals(
                text,
                ScreenshotPlatform.OTHER,
                ScreenshotPlatformEvidenceClassifier.classify(
                    listOf(line(text, PlatformEvidenceArea.ORDER_DETAIL))
                ).platform
            )
            val decision = ScreenshotPlatformEvidenceClassifier.classify(
                listOf(
                    line(text, PlatformEvidenceArea.ORDER_DETAIL),
                    line("订单信息", PlatformEvidenceArea.ORDER_HEADER)
                )
            )
            assertEquals(text, platform, decision.platform)
            assertEquals(text, PlatformDecisionTier.CORROBORATED_BRAND, decision.tier)
        }
    }

    @Test
    fun repeatedBrandMentionsWithoutIndependentOrderContextStayOtherAndNeverCrash() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("中国互联网企业京东的商业模式", PlatformEvidenceArea.ORDER_DETAIL),
                line("京东在全国拥有物流体系", PlatformEvidenceArea.ORDER_HEADER)
            )
        )

        assertEquals(ScreenshotPlatform.OTHER, decision.platform)
        assertEquals(PlatformDecisionTier.OTHER, decision.tier)
    }

    @Test
    fun taobaoFlashSaleHasAnExplicitSourceMapping() {
        assertEquals(SourceType.TAOBAO, ScreenshotPlatform.TAOBAO.sourceType)
        assertEquals(
            ScreenshotPlatform.OTHER,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line("淘宝闪购", PlatformEvidenceArea.ORDER_HEADER))
            ).platform
        )
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("淘宝闪购", PlatformEvidenceArea.ORDER_HEADER),
                line("改订单信息", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )
        assertEquals(ScreenshotPlatform.TAOBAO, decision.platform)
        assertEquals(PlatformDecisionTier.CORROBORATED_COMBINATION, decision.tier)
    }

    @Test
    fun twoImportantSignalsForTheSamePlatformClassifyButOneDoesNot() {
        assertEquals(
            ScreenshotPlatform.OTHER,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line("合计 ¥269", PlatformEvidenceArea.SETTLEMENT))
            ).platform
        )
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("合计 ¥269", PlatformEvidenceArea.SETTLEMENT),
                line("售后服务", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )

        assertEquals(ScreenshotPlatform.JD, decision.platform)
        assertEquals(PlatformDecisionTier.IMPORTANT_COMBINATION, decision.tier)
    }

    @Test
    fun differentPlatformImportantSignalsDoNotCombine() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("合计 ¥12.93", PlatformEvidenceArea.SETTLEMENT),
                line("支付成功", PlatformEvidenceArea.ORDER_HEADER)
            )
        )

        assertEquals(ScreenshotPlatform.OTHER, decision.platform)
        assertEquals(PlatformDecisionTier.OTHER, decision.tier)
    }

    @Test
    fun strongCombinationsClassifyWechatAndMeituanButGenericOrderControlsDoNotDecidePinduoduo() {
        val wechat = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("商户全称", PlatformEvidenceArea.ORDER_DETAIL),
                line("账单服务", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )
        val pinduoduo = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("订单号：260622-594186", PlatformEvidenceArea.ORDER_DETAIL),
                line("联系商家", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )
        val meituan = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("尊敬的黑金会员", PlatformEvidenceArea.ORDER_HEADER),
                line("安心闪购", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )

        assertEquals(ScreenshotPlatform.WECHAT_PAY, wechat.platform)
        assertEquals(ScreenshotPlatform.OTHER, pinduoduo.platform)
        assertEquals(ScreenshotPlatform.MEITUAN, meituan.platform)
    }

    @Test
    fun `taobao delivery roles classify only when multiple areas corroborate`() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("闪购 山野牛肉汤(中心城店)", PlatformEvidenceArea.MERCHANT),
                line("改订单信息", PlatformEvidenceArea.ORDER_DETAIL),
                line("蜂鸟准时达", PlatformEvidenceArea.ORDER_DETAIL),
                line("集点返红包", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )

        assertEquals(ScreenshotPlatform.TAOBAO, decision.platform)
        assertEquals(PlatformDecisionTier.CORROBORATED_COMBINATION, decision.tier)
        assertTrue(decision.matchedEvidence.size >= 2)
    }

    @Test
    fun `payment instrument cannot override corroborated Taobao order platform`() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("闪购 山野牛肉汤(中心城店)", PlatformEvidenceArea.MERCHANT),
                line("改订单信息", PlatformEvidenceArea.ORDER_DETAIL),
                line("蜂鸟准时达", PlatformEvidenceArea.ORDER_DETAIL),
                line("付款方式：花呗", PlatformEvidenceArea.PAYMENT),
                line("实付 ¥38.90", PlatformEvidenceArea.SETTLEMENT)
            )
        )

        assertEquals(ScreenshotPlatform.TAOBAO, decision.platform)
        assertEquals(PlatformDecisionTier.CORROBORATED_COMBINATION, decision.tier)
    }

    @Test
    fun `payment instruments never decide the consumption platform by themselves`() {
        listOf("花呗", "京东白条", "零钱", "信用卡支付", "银行卡支付", "支付宝免密支付").forEach { text ->
            val decision = ScreenshotPlatformEvidenceClassifier.classify(
                listOf(
                    line(text, PlatformEvidenceArea.PAYMENT),
                    line("订单信息", PlatformEvidenceArea.ORDER_HEADER),
                    line("实付 ¥26.90", PlatformEvidenceArea.SETTLEMENT)
                )
            )

            assertEquals(text, ScreenshotPlatform.OTHER, decision.platform)
            assertEquals(text, PlatformDecisionTier.OTHER, decision.tier)
        }
    }

    @Test
    fun `delivery completion and payment status never decide platform`() {
        val statusOnlyCases = listOf(
            listOf("行程已结束"),
            listOf("当前状态", "账单服务"),
            listOf("尊敬的黑金会员", "配送骑手"),
            listOf("完成", "支付方式")
        )

        statusOnlyCases.forEach { texts ->
            val decision = ScreenshotPlatformEvidenceClassifier.classify(
                texts.map { text -> line(text, PlatformEvidenceArea.ORDER_DETAIL) }
            )
            assertEquals(texts.joinToString(), ScreenshotPlatform.OTHER, decision.platform)
        }
    }

    @Test
    fun recommendationOrAdvertisementTextDoesNotParticipateInClassification() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("订单已完成", PlatformEvidenceArea.ORDER_HEADER),
                line("商品费用", PlatformEvidenceArea.ORDER_DETAIL),
                line("京东好物推荐", PlatformEvidenceArea.EXCLUDED),
                line("拼单立减", PlatformEvidenceArea.EXCLUDED)
            )
        )

        assertEquals(ScreenshotPlatform.OTHER, decision.platform)
        assertEquals(PlatformDecisionTier.OTHER, decision.tier)
        assertTrue(decision.matchedEvidence.isEmpty())
    }

    @Test
    fun refundSignalCanSupportPinduoduoPlatformButDoesNotChangeEvidenceTier() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(
                line("退款成功", PlatformEvidenceArea.ORDER_HEADER),
                line("商品快照", PlatformEvidenceArea.ORDER_DETAIL)
            )
        )

        assertEquals(ScreenshotPlatform.PINDUODUO, decision.platform)
        assertEquals(PlatformDecisionTier.IMPORTANT_COMBINATION, decision.tier)
    }

    private fun line(text: String, area: PlatformEvidenceArea) = PlatformEvidenceLine(text, area)
}
