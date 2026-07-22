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
        assertEquals(PlatformDecisionTier.STRONG, decision.tier)
    }

    @Test
    fun alipayNeedsAllBillsAlongsideBillDetailUnlessItHasDirectBrandEvidence() {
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
            ScreenshotPlatform.ALIPAY,
            ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line("付款方式：花呗", PlatformEvidenceArea.PAYMENT))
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
        assertEquals(PlatformDecisionTier.STRONG, decision.tier)
    }

    @Test
    fun directPlatformTermsClassifyDidiWechatPinduoduoAndBankCard() {
        val cases = listOf(
            "滴滴出行 全程12.5公里" to ScreenshotPlatform.DIDI,
            "零钱" to ScreenshotPlatform.WECHAT_PAY,
            "再次拼单" to ScreenshotPlatform.PINDUODUO,
            "信用卡支付" to ScreenshotPlatform.BANK_CARD,
            "京东白条" to ScreenshotPlatform.JD
        )

        cases.forEach { (text, platform) ->
            val decision = ScreenshotPlatformEvidenceClassifier.classify(
                listOf(line(text, PlatformEvidenceArea.ORDER_DETAIL))
            )
            assertEquals(text, platform, decision.platform)
            assertEquals(text, PlatformDecisionTier.STRONG, decision.tier)
        }
    }

    @Test
    fun taobaoFlashSaleHasAnExplicitSourceMapping() {
        assertEquals(SourceType.TAOBAO, ScreenshotPlatform.TAOBAO.sourceType)
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(line("淘宝闪购", PlatformEvidenceArea.ORDER_HEADER))
        )
        assertEquals(ScreenshotPlatform.TAOBAO, decision.platform)
        assertEquals(PlatformDecisionTier.STRONG, decision.tier)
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
    fun strongCombinationsClassifyWechatPinduoduoAndMeituan() {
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
        assertEquals(ScreenshotPlatform.PINDUODUO, pinduoduo.platform)
        assertEquals(ScreenshotPlatform.MEITUAN, meituan.platform)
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
