package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotOrderPageEvidenceTest {
    @Test
    fun merchantPlatformWinsOverAlipayContainerAndPaymentChannel() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    账单详情
                    全部账单
                    收款方：京东商城
                    付款方式：花呗
                    交易成功
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotPlatform.JD, result.platform?.value)
    }

    @Test
    fun recommendedPlatformTextIsExcludedFromOrderPagePlatformEvidence() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    订单已完成
                    商品费用
                    猜你喜欢：京东好物推荐
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(null, result.platform)
    }

    @Test
    fun advertisementTailIsScopedToItsOwnOcrCandidate() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    广告
                    淘宝闪购
                    """
                ),
                candidate(
                    """
                    账单详情
                    全部账单
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotPlatform.ALIPAY, result.platform?.value)
    }

    @Test
    fun `recommendation above the active order cannot hide Taobao structure or promote its payment instrument`() {
        val candidate = OcrTextCandidate(
            text = """
                用户专享推荐
                推荐品牌馆
                骑士正赶往商家
                闪购 星河汉堡(中心店)...
                价格明细
                总优惠 ¥8.00 实付 ¥26.90
                店铺集点返红包
                支付方式
                支付宝免密支付
                订单信息
            """.trimIndent(),
            spatialText = "",
            lines = listOf(
                OcrLineBox("用户专享推荐", 40, 320, 410, 380),
                OcrLineBox("推荐品牌馆", 40, 520, 410, 580),
                OcrLineBox("骑士正赶往商家", 40, 690, 520, 750),
                OcrLineBox("闪购 星河汉堡(中心店)...", 40, 930, 820, 995),
                OcrLineBox("价格明细", 40, 1_210, 290, 1_270),
                OcrLineBox("总优惠 ¥8.00 实付 ¥26.90", 520, 1_205, 1_090, 1_275),
                OcrLineBox("店铺集点返红包", 40, 1_420, 520, 1_480),
                OcrLineBox("支付方式", 40, 2_350, 250, 2_410),
                OcrLineBox("支付宝免密支付", 760, 2_350, 1_090, 2_410),
                OcrLineBox("订单信息", 40, 2_500, 290, 2_560)
            )
        )

        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(candidate),
            capturedAt = CAPTURED_AT
        )

        assertEquals("闪购 星河汉堡(中心店)", result.merchant?.value)
        assertEquals(26.90, result.settlementAmount?.value ?: 0.0, 0.001)
        assertEquals(ScreenshotPlatform.TAOBAO, result.platform?.value)
        assertFalse(result.merchantConflict)
    }

    @Test
    fun paymentSuccessFieldsRemainIndependentWhenChargedAmountIsMissing() {
        val result = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(
            listOf(
                candidate(
                    """
                    支付成功
                    南枫城市建设集团 | ¥5.00
                    """
                )
            )
        )

        assertEquals("南枫城市建设集团", result?.merchant?.value)
        assertNull(result?.chargedAmount)
        assertNull(result?.platform)
    }

    @Test
    fun paymentSuccessPlatformDoesNotRequireMerchantOrAmount() {
        val result = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(
            listOf(
                candidate(
                    """
                    支付成功
                    账单贴纸+1
                    学分+50
                    """
                )
            )
        )

        assertNull(result?.merchant)
        assertNull(result?.chargedAmount)
        assertEquals(ScreenshotPlatform.ALIPAY, result?.platform?.value)
    }

    @Test
    fun genericDiscountCopyReconcilesAmountWithoutClaimingPlatform() {
        val result = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(
            listOf(
                candidate(
                    """
                    支付成功
                    ¥4.00
                    南枫城市建设集团 | ¥5.00
                    支付优惠 -¥1.00
                    """
                )
            )
        )

        assertEquals("南枫城市建设集团", result?.merchant?.value)
        assertEquals(4.0, result?.chargedAmount?.value ?: 0.0, 0.001)
        assertNull(result?.platform)
    }

    @Test
    fun realPaymentSuccessLayoutAcceptsOcrPrefixAndReconcilesChargedAmount() {
        val result = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(
            listOf(
                OcrTextCandidate(
                    text = "o支付成功\n¥19.99\n杭州深度求索\nY 20.00\n百次立减\n-Y0.01\n交易方式",
                    spatialText = "o支付成功\n¥19.99\n杭州深度求索 | Y 20.00\n百次立减 | -Y0.01\n交易方式",
                    lines = listOf(
                        OcrLineBox("o支付成功", 214, 90, 339, 118),
                        OcrLineBox("¥19.99", 191, 156, 365, 202),
                        OcrLineBox("杭州深度求索", 33, 254, 144, 272),
                        OcrLineBox("Y 20.00", 462, 256, 525, 271),
                        OcrLineBox("百次立减", 34, 291, 107, 308),
                        OcrLineBox("-Y0.01", 468, 292, 524, 307),
                        OcrLineBox("交易方式", 33, 325, 104, 344)
                    )
                )
            )
        )

        assertEquals("杭州深度求索", result?.merchant?.value)
        assertEquals(19.99, result?.chargedAmount?.value ?: 0.0, 0.001)
        assertEquals(ScreenshotPlatform.ALIPAY, result?.platform?.value)
    }

    @Test
    fun longMeituanOrderIsCertifiedFromIndependentPageFeatures() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = findN5LongMeituan3072(),
            capturedAt = CAPTURED_AT
        )

        assertTrue(
            "${result.blockingReason}; completion=${result.completion}; merchant=${result.merchant}; settlement=${result.settlementAmount}",
            result.isCertified
        )
        assertEquals("星马快送超市(相城店)", result.merchant?.value)
        assertEquals(33.09, result.settlementAmount?.value ?: 0.0, 0.001)
        assertEquals(ScreenshotTransactionTimeSource.EXPECTED_TIME, result.timestamp.source)
        assertEquals(ScreenshotPlatform.MEITUAN, result.platform?.value)
    }

    @Test
    fun settlementTotalWinsOverMultipleItemPaidAmounts() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = findN5LongMeituan3072(),
            capturedAt = CAPTURED_AT
        )

        assertEquals(33.09, result.settlementAmount?.value ?: 0.0, 0.001)
    }

    @Test
    fun settlementLabelAndAmountOnTheSameVisualRowArePairedBeforeItemPaidAmounts() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                OcrTextCandidate(
                    text = "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n商品A 实付¥3.99\n实付款\n¥27.65\n订单信息\n期望时间 7月12日19:56-20:11",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                        OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                        OcrLineBox("商品A 实付¥3.99", 70, 700, 780, 750),
                        OcrLineBox("实付款", 83, 941, 266, 1003),
                        OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                        OcrLineBox("订单信息", 70, 1200, 280, 1250),
                        OcrLineBox("期望时间 7月12日19:56-20:11", 70, 1300, 900, 1350)
                    )
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals(27.65, result.settlementAmount?.value ?: 0.0, 0.001)
        assertTrue(result.settlementAmount?.snippets.orEmpty().any { it.contains("实付款") && it.contains("27.65") })
    }

    @Test
    fun merchantHeaderIgnoresNonMerchantNavigationLabelsInTheSameOrderPage() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                OcrTextCandidate(
                    text = """
                        订单已完成
                        满佳喜超市(相城中心店)>
                        实付款
                        y27.25v
                        查看权益>
                        订单信息
                    """.trimIndent(),
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("满佳喜超市(相城中心店)>", 44, 277, 486, 314),
                        OcrLineBox("实付款", 59, 1463, 189, 1508),
                        OcrLineBox("y27.25v", 889, 1457, 1074, 1504),
                        OcrLineBox("查看权益>", 902, 1880, 1055, 1911),
                        OcrLineBox("订单信息", 58, 2413, 234, 2458)
                    )
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals("满佳喜超市(相城中心店)", result.merchant?.value)
        assertEquals(27.25, result.settlementAmount?.value ?: 0.0, 0.001)
        assertFalse(result.merchantConflict)
        assertTrue(result.blockingReason, result.isCertified)
    }

    @Test
    fun settlementUsesCommaDecimalFromAnotherRecognizerAtTheSameVisualPosition() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                OcrTextCandidate(
                    text = "订单信息\n商品费用\n南枫记·示例餐厅(星河中心店)>\n合计¥3293",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("订单信息", 59, 950, 237, 992),
                        OcrLineBox("商品费用", 58, 1459, 233, 1502),
                        OcrLineBox("南枫记·示例餐厅(星河中心店)〉", 58, 1567, 647, 1598),
                        OcrLineBox("合计¥3293", 852, 1678, 1081, 1733)
                    )
                ),
                OcrTextCandidate(
                    text = "at¥32,93",
                    spatialText = "",
                    lines = listOf(OcrLineBox("at¥32,93", 852, 1679, 1081, 1732))
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals(32.93, result.settlementAmount?.value ?: 0.0, 0.001)
    }

    @Test
    fun `Find N5 truncated crop total does not override the repeated full settlement amount`() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                OcrTextCandidate(
                    text = "支付方式美团月付(实付¥32.93)\n商品费用\n南枫记·示例餐厅(星河中心店)>\n合计¥32.93",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("支付方式美团月付(实付¥32.93)", 58, 120, 616, 156),
                        OcrLineBox("商品费用", 58, 360, 234, 405),
                        OcrLineBox("南枫记·示例餐厅(星河中心店)>", 58, 470, 647, 501),
                        OcrLineBox("合计¥32.93", 851, 580, 1081, 634)
                    )
                ),
                OcrTextCandidate(
                    text = "支付方式美团月付(实付¥32.93)\n合计¥32.9:",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("支付方式美团月付(实付¥32.93)", 164, 127, 1727, 230),
                        OcrLineBox("合计¥32.9:", 2387, 1456, 2972, 1602)
                    )
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(32.93, result.settlementAmount?.value ?: 0.0, 0.001)
    }

    @Test
    fun completedMeituanProductSectionKeepsItsMerchantWhenOcrDropsTheHeaderArrow() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    尊敬的黑金会员，本单已提前2分钟送达
                    商品费用
                    满佳喜超市（相城中心店）
                    劲仔香辣味小鱼
                    实付款 ¥27.65
                    安心闪购
                    订单信息
                    期望时间 7月12日19:56-20:11
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals("满佳喜超市（相城中心店）", result.merchant?.value)
    }

    @Test
    fun meituanMerchantArrowIsNotInvalidatedByReturnPolicyArrows() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    尊敬的黑金会员，本单已提前2分钟送达
                    商品费用
                    满佳喜超市（相城中心店）>
                    7天无理由退货（一次性包装拆封不支持）>
                    实付款 ¥27.65
                    安心闪购
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals("满佳喜超市（相城中心店）", result.merchant?.value)
    }

    @Test
    fun productFeeMerchantTitleWinsOverUnrelatedArrowActions() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = listOf(
                candidate(
                    """
                    尊敬的黑金会员，本单已提前2分钟送达
                    商品费用
                    满佳喜超市（相城中心店）>
                    查看权益>
                    退货免运费>
                    实付款 ¥27.65
                    安心闪购
                    期望时间7月12日19:56-20:11
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals("满佳喜超市（相城中心店）", result.merchant?.value)
    }

    @Test
    fun screenshotAnalysisRetainsTheCertifiedOrderEvidenceAsItsSingleDecisionInput() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                OcrTextCandidate(
                    text = "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n实付款\n¥27.65\n订单信息\n期望时间 7月12日19:56-20:11",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                        OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                        OcrLineBox("实付款", 83, 941, 266, 1003),
                        OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                        OcrLineBox("订单信息", 70, 1200, 280, 1250),
                        OcrLineBox("期望时间 7月12日19:56-20:11", 70, 1300, 900, 1350)
                    )
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(27.65, result.orderEvidence.settlementAmount?.value ?: 0.0, 0.001)
        assertEquals("满佳喜超市(相城中心店)", result.orderEvidence.merchant?.value)
        assertEquals(27.65, result.event?.amount ?: 0.0, 0.001)
        assertEquals("满佳喜超市(相城中心店)", result.event?.merchant)
    }

    @Test
    fun paymentDetailIsAlsoReadyThroughTheSharedScreenshotAnalysis() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    付款成功
                    收款方：苏州供电公司
                    支付金额：¥10.00
                    付款方式：花呗
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(10.0, result.event?.amount ?: 0.0, 0.001)
        assertEquals("苏州供电公司", result.event?.merchant)
    }

    @Test
    fun explicitPayeeAndDecimalPaymentAmountAreEnoughForSharedPaymentDetailAnalysis() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(candidate("付款完成\n收款方：苏州供电公司\n支付金额 10.00")),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(10.0, result.event?.amount ?: 0.0, 0.001)
        assertEquals("苏州供电公司", result.event?.merchant)
    }

    @Test
    fun bankTransactionDetailUsesCounterpartyAndDebitInsteadOfBalance() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    明细
                    支出金额(人民币元)
                    628.00
                    对方账户
                    名称/账号
                    程支付-去哪儿网 Z200******015N
                    交易时间
                    2026/08/31 17:34:37
                    记账时间
                    2026/08/31 17:34:37
                    交易类型
                    网上快捷支付
                    交易后余额
                    人民币元 26,925.00
                    交易渠道/场所
                    在线交易网关
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.REQUIRES_REVIEW, result.decision)
        assertEquals(628.0, result.orderDecision.reviewSuggestion?.draft?.amount ?: 0.0, 0.001)
        assertEquals("程支付-去哪儿网", result.orderDecision.reviewSuggestion?.draft?.merchant)
        assertEquals(SourceType.BANK_CARD, result.orderDecision.reviewSuggestion?.draft?.sourceType)
        assertEquals(ScreenshotPlatform.BANK_CARD, result.orderEvidence.platform?.value)
    }

    @Test
    fun signedAlipayBillDetailIsAlsoAnalyzedBeforeTheCaptureCoordinatorWritesIt() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    苏州供电公司
                    -10.00
                    交易成功
                    付款方式 花呗
                    缴费说明 电费
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(10.0, result.event?.amount ?: 0.0, 0.001)
        assertEquals("苏州供电公司", result.event?.merchant)
    }

    @Test
    fun completedJdOrderIsAnalyzedBeforeTheCaptureCoordinatorWritesIt() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    完成
                    三星京东自营官方旗舰店 >
                    三星(SAMSUNG) 45W充电器
                    实付款
                    共减¥10 合计¥269
                    订单编号
                    2600875663921
                    支付万式
                    银行卡支付
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(269.0, result.event?.amount ?: 0.0, 0.001)
        assertEquals("三星京东自营官方旗舰店", result.event?.merchant)
    }

    @Test
    fun completedMarketplaceOrderIsAnalyzedBeforeTheCaptureCoordinatorWritesIt() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    交易完成
                    美团
                    龙太姜食官方旗舰店 料音旗直播
                    【龙大姜食】轻卤肥肠猪大肠... ¥97.90
                    实付款 | 97.90
                    订单編号
                    6949348199250138872复制
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(97.90, result.event?.amount ?: 0.0, 0.001)
        assertEquals("龙太姜食官方旗舰店", result.event?.merchant)
    }

    @Test
    fun completedCompactOrderPageIsAnalyzedBeforeTheCaptureCoordinatorWritesIt() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate("商品待取件\n订单信息\n商品费用\n喜茶(苏州北高铁站吾悦店) >\n共4件\n合计¥17.5")
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(17.5, result.event?.amount ?: 0.0, 0.001)
        assertEquals("喜茶(苏州北高铁站吾悦店)", result.event?.merchant)
    }

    @Test
    fun refundStatusRecordsTheScreenshotAsARefundInsteadOfBlockingIt() {
        val result = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(
                candidate(
                    """
                    退款成功
                    商家：IPASON攀升官方旗舰店
                    微星RTX4090 SUPRIM超龙X 24G
                    合计¥155.98
                    """
                )
            ),
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, result.decision)
        assertEquals(155.98, result.event?.amount ?: 0.0, 0.001)
        assertEquals(EventType.REFUND, result.event?.eventType)
    }

    @Test
    fun completedOrderWithoutOrderTimeFallsBackToCaptureTime() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = findN5LongMeituan3072().map { candidate ->
                candidate.copy(
                    text = candidate.text.replace(Regex("期望时间.*"), ""),
                    spatialText = candidate.spatialText.replace(Regex("期望时间.*"), "")
                )
            },
            capturedAt = CAPTURED_AT
        )

        assertTrue(result.blockingReason, result.isCertified)
        assertEquals(ScreenshotTransactionTimeSource.CAPTURED_AT, result.timestamp.source)
        assertEquals(CAPTURED_AT, result.timestamp.epochMillis)
    }

    @Test
    fun `Find N5 Fulaiwei candidate topology keeps source merchant despite traditional crop`() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates(),
            capturedAt = CAPTURED_AT
        )

        assertEquals("南枫记·示例餐厅(星河中心店)", result.merchant?.value)
        assertEquals(24.8, result.settlementAmount?.value ?: 0.0, 0.001)
        assertTrue(result.blockingReason, result.isCertified)
    }

    @Test
    fun `Find N5 evidence 210 leaves merchant for review when text order disagrees with vertical layout`() {
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence210Candidates(),
            capturedAt = CAPTURED_AT
        )

        assertNull(result.merchant)
        assertEquals(ScreenshotPlatform.MEITUAN, result.platform?.value)
        assertFalse(result.isCertified)
    }

    @Test
    fun `Find N5 evidence 211 records merchant and unique total regardless of order status`() {
        val candidatesWithoutStatus = ScreenshotFindN5OrderFixtures.fulaiweiEvidence211Candidates()
            .map { candidate ->
                candidate.copy(
                    text = candidate.text.replace("尊敬的黑金会员,骑手正在为您送货", "尊敬的黑金会员"),
                    spatialText = candidate.spatialText.replace("骑手正在为您送货", "")
                )
            }
        val result = ScreenshotOrderPageEvidenceExtractor.extract(
            candidates = candidatesWithoutStatus,
            capturedAt = CAPTURED_AT
        )

        assertEquals(null, result.completion)
        assertTrue(result.isCertified)
        assertEquals(32.93, result.settlementAmount?.value ?: 0.0, 0.001)
        assertEquals(ScreenshotPlatform.MEITUAN, result.platform?.value)
    }

    @Test
    fun orderPageMissingMerchantReportsMerchantReasonInsteadOfDecimalPoint() {
        val result = ScreenshotAnalysisEngine.analyzeRawText(
            rawText = "订单已完成\n商品费用\n合计¥24.8",
            capturedAt = CAPTURED_AT
        )

        assertEquals(ScreenshotAnalysisDecision.REQUIRES_REVIEW, result.decision)
        assertEquals("缺少可确认商户", result.reason)
    }

    private fun findN5LongMeituan3072(): List<OcrTextCandidate> = listOf(
        candidate(
            """
            尊敬的黑金会员，本单已提前21分钟送达
            星马快送超市(相城店)>
            商品A | 实付¥10.26
            展开商品(共15件)
            实付款 | ¥33.09
            安心闪购
            订单信息
            期望时间 6月30日16:21-16:36
            """
        )
    )

    private fun candidate(text: String): OcrTextCandidate = OcrTextCandidate(
        text = text.trimIndent(),
        spatialText = text.trimIndent(),
        lines = emptyList()
    )

    private companion object {
        const val CAPTURED_AT = 1783918327000L
    }
}
