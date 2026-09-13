package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotOrderDecisionTest {
    @Test
    fun `user flash meal order keeps store name and never saves page buttons`() {
        val raw = """
            18:27
            订单已送达
            客服
            多单挑战 剩3天03时51分
            完成挑战，恭喜获得3张1对1急送券
            实付满15即可计入任务进度
            去领奖
            闪购 湘当有饭·湖南下饭菜(高铁吾悦… >
            蜂鸟准时达
            共5件
            价格明细 总优惠 ¥30.8 实付 ¥35.6
            收货信息
            测试园区1号楼
            订购人电话
            13800000000
            备注 放门口就行了，不用打电话 / 依据餐量提供餐具
            发票 该店支持外卖小票扫码开票 >
            配送骑士 测试骑士 >
            订单号 809940000000000001 复制
            送达时间 尽快送达
            下单时间 2026-09-12 12:19:40.738
            支付方式 支付宝免密支付
            我的评价 查看评价 >
            订单信息
            安心权益 2项服务保障中 查看全部 >
            食无忧 去申请 >
            号码保护
        """.trimIndent()
        val result = decide(listOf(OcrTextCandidate(raw, raw, emptyList())), CAPTURE_213)
        assertEquals("$result", ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        val event = result.eventDecisions.single().event
        assertTrue(event.merchant, event.merchant.contains("湘当有饭"))
        assertEquals(35.6, event.amount, 0.001)
        assertEquals("外卖聚餐", event.l2Category)
        assertEquals("", event.ledgerNote)
        listOf("客服", "去申请", "去领奖", "号码保护", "食无忧").forEach {
            assertTrue(it, !ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(it))
            assertEquals(it, "", com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer.compose(it))
        }
    }

    @Test
    fun `jd product skips seller actions and shipping metadata`() {
        val raw = """
            京东
            订单详情
            维达官方旗舰店 >
            联系卖家
            查看物流
            维达抽纸 3层100抽
            数量 2
            实付款 ¥19.90
            订单编号 123456789012
        """.trimIndent()
        assertEquals("维达抽纸 3层100抽", ScreenshotCommerceOrderEvidenceExtractor.jdProduct(raw))
    }

    @Test
    fun `unrelated model remark cannot overwrite local structured product`() {
        val raw = """
            账单详情
            OpenRouter, Inc
            -20.00
            交易成功
            支付时间 2026-08-07 22:15:28
            商品说明 OPENROUTER, INC
            收款方全称 OpenRouter, Inc
        """.trimIndent()
        val model = OcrTextCandidate("商户：OpenRouter, Inc\n实付金额：20.00\n分类建议：数字服务/网络服务\n备注：火星香蕉量子旅游", "", emptyList(),
            origin = OcrRecognitionEvidence(recognizerKind = OcrRecognizerKind.AI, preprocessKind = OcrPreprocessKind.AI_STRUCTURED))
        val result = decide(listOf(OcrTextCandidate(raw, raw, emptyList()), model), CAPTURE_213)
        assertEquals("OPENROUTER, INC", result.eventDecisions.single().event.ledgerNote)
    }

    @Test
    fun `configured model fields resolve an otherwise ambiguous payment page as one automatic draft`() {
        val localOcr = """
            账单详情
            OpenRouter, Inc
            -357.81
            交易成功
            订单金额 357.82元(52.75美元)
            百次立减 -0.01
            支付时间 2026-08-07 22:15:28
            付款方式 北京银行信用购
            商品说明 OPENROUTER, INC
            收款方全称 OpenRouter, Inc
        """.trimIndent()
        val model = OcrTextCandidate(
            text = """
                商户：OpenRouter, Inc
                实付金额：357.81
                交易时间：2026-08-07 22:15:28
                平台：支付宝
                分类建议：数字服务/网络服务
                备注：OpenRouter 模型服务
            """.trimIndent(),
            spatialText = "",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.AI,
                preprocessKind = OcrPreprocessKind.AI_STRUCTURED
            )
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(localOcr, localOcr, emptyList()), model),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals(1, result.eventDecisions.size)
        val event = result.eventDecisions.single().event
        assertEquals("OpenRouter, Inc", event.merchant)
        assertEquals(357.81, event.amount, 0.001)
        assertEquals(SourceType.ALIPAY, event.sourceType)
        assertEquals(L1Category.MEMBERSHIP, event.l1Category)
        assertEquals("OpenRouter", event.l2Category)
        assertEquals("OpenRouter 模型服务", event.ledgerNote)
    }

    @Test
    fun `complete model draft is not vetoed by conflicting local OCR merchant or amount lines`() {
        val localOcr = """
            支付成功
            广告商户 99.00
            优惠券 -5.00
            收款方全称 本地候选商户
            交易时间 2026-08-08 16:21:41
        """.trimIndent()
        val model = OcrTextCandidate(
            text = """
                商户：合成云服务
                实付金额：20.00
                交易时间：2026-08-08 16:21:41
                平台：支付宝
                分类建议：数字服务/网络服务
                备注：云服务订阅
            """.trimIndent(),
            spatialText = "",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.AI,
                preprocessKind = OcrPreprocessKind.AI_STRUCTURED
            )
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(localOcr, localOcr, emptyList()), model),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals(1, result.eventDecisions.size)
        assertEquals("合成云服务", result.eventDecisions.single().event.merchant)
        assertEquals(20.00, result.eventDecisions.single().event.amount, 0.001)
    }

    @Test
    fun `complete model draft remains available when a specialized extractor also matches`() {
        val localOcr = """
            高德打车 行程结束
            实付 35.00
            上车时间 2026-08-08 16:00
            下车时间 2026-08-08 16:20
        """.trimIndent()
        val model = OcrTextCandidate(
            text = """
                商户：合成出行服务
                实付金额：20.00
                平台：高德
                分类建议：交通出行/打车
                备注：自动草稿
            """.trimIndent(),
            spatialText = "",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.AI,
                preprocessKind = OcrPreprocessKind.AI_STRUCTURED
            )
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(localOcr, localOcr, emptyList()), model),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals("合成出行服务", result.eventDecisions.single().event.merchant)
        assertEquals(20.00, result.eventDecisions.single().event.amount, 0.001)
    }

    @Test
    fun `structured model action text is rejected as merchant`() {
        val localOcr = """
            支付成功
            实付 20.00
            交易时间 2026-08-08 16:21:41
        """.trimIndent()
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_213,
                candidates = listOf(OcrTextCandidate(localOcr, localOcr, emptyList())),
                historicalOrders = emptyList(),
                aiCandidate = ScreenshotAiFieldCandidate(
                    merchant = "收起",
                    amount = 20.00,
                    platform = "支付宝",
                    categoryHint = "其他/组织会费",
                    remark = "组织会费"
                )
            )
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertNull(result.facts)
        assertEquals("", result.reviewSuggestion?.draft?.ledgerNote)
    }

    @Test
    fun `typed model candidate reaches the order decision without text re-parsing`() {
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_213,
                candidates = listOf(OcrTextCandidate("支付成功", "支付成功", emptyList())),
                historicalOrders = emptyList(),
                aiCandidate = ScreenshotAiFieldCandidate(
                    merchant = "合成模型商户",
                    amount = -19.99,
                    platform = "支付宝",
                    categoryHint = "数字服务/网络服务",
                    remark = "合成服务"
                )
            )
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals("合成模型商户", result.eventDecisions.single().event.merchant)
        assertEquals(19.99, result.eventDecisions.single().event.amount, 0.001)
    }

    @Test
    fun `model remark semantics override a generic other category`() {
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_213,
                candidates = listOf(OcrTextCandidate("支付成功\n商品说明 云服务购买", "支付成功\n商品说明 云服务购买", emptyList())),
                historicalOrders = emptyList(),
                aiCandidate = ScreenshotAiFieldCandidate(
                    merchant = "合成技术服务",
                    amount = -20.00,
                    platform = "支付宝",
                    categoryHint = "其他/其他消费",
                    remark = "云服务购买"
                )
            )
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        val event = result.eventDecisions.single().event
        assertEquals(L1Category.DIGITAL_SERVICE, event.l1Category)
        assertEquals("网络服务", event.l2Category)
    }

    @Test
    fun `model category and model remark conflict requires review`() {
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_213,
                candidates = listOf(OcrTextCandidate("支付成功\n商品说明 云服务购买", "支付成功\n商品说明 云服务购买", emptyList())),
                historicalOrders = emptyList(),
                aiCandidate = ScreenshotAiFieldCandidate(
                    merchant = "合成服务商户",
                    amount = 20.00,
                    platform = "支付宝",
                    categoryHint = "社交消费/组织会费",
                    remark = "云服务购买"
                )
            )
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertEquals(ScreenshotDecisionReason.FIELD_CONFLICT, result.reasonCode)
    }

    @Test
    fun `generic other category without usable semantics requires category review`() {
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_213,
                candidates = listOf(OcrTextCandidate("支付成功", "支付成功", emptyList())),
                historicalOrders = emptyList(),
                aiCandidate = ScreenshotAiFieldCandidate(
                    merchant = "合成服务商户",
                    amount = -20.00,
                    platform = "支付宝",
                    categoryHint = "其他/其他消费",
                    remark = "服务购买"
                )
            )
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertEquals(ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE, result.reasonCode)
    }

    @Test
    fun `model semantic supplement fills category and remark after local transaction fields already resolve`() {
        val rawText = """
            账单详情
            星河托管服务
            -20.00
            交易成功
            支付时间 2026-08-06 05:38:56
            收款方全称 星河托管服务有限公司
        """.trimIndent()
        val result = decide(
            candidates = listOf(
                OcrTextCandidate(rawText, rawText, emptyList()),
                OcrTextCandidate(
                    text = "分类建议：网络服务\n备注：云资源托管",
                    spatialText = "分类建议：网络服务\n备注：云资源托管",
                    lines = emptyList(),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.AI,
                        preprocessKind = OcrPreprocessKind.AI_STRUCTURED
                    )
                )
            ),
            capturedAt = CAPTURE_213
        )

        val event = result.eventDecisions.single().event
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals(L1Category.DIGITAL_SERVICE, event.l1Category)
        assertEquals("网络服务", event.l2Category)
        assertEquals("云资源托管", event.ledgerNote)
    }

    @Test
    fun `Alipay payment success page ignores Taobao advertisement and resolves merchant charged amount`() {
        val result = decide(
            candidates = listOf(alipayPaymentSuccessCandidate()),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        val event = result.eventDecisions.single().event
        assertEquals("中国共产党南枫市委员会组织部", event.merchant)
        assertEquals(4.80, event.amount, 0.001)
        assertEquals(SourceType.ALIPAY, event.sourceType)
        assertEquals(L1Category.SOCIAL, event.l1Category)
        assertEquals("组织会费", event.l2Category)
    }

    @Test
    fun `Alipay payment success page without discount still resolves equal charged and original amount`() {
        val result = decide(
            candidates = listOf(
                alipayPaymentSuccessCandidate(
                    chargedAmount = "12.80",
                    originalAmount = "12.80",
                    discountAmount = null
                )
            ),
            capturedAt = CAPTURE_213
        )

        val event = result.eventDecisions.single().event
        assertEquals("中国共产党南枫市委员会组织部", event.merchant)
        assertEquals(12.80, event.amount, 0.001)
        assertEquals(SourceType.ALIPAY, event.sourceType)
    }

    @Test
    fun `Alipay payment success page does not require reward copy when discount and method corroborate`() {
        val result = decide(
            candidates = listOf(alipayPaymentSuccessCandidate(includeRewards = false)),
            capturedAt = CAPTURE_213
        )

        val event = result.eventDecisions.single().event
        assertEquals(4.80, event.amount, 0.001)
        assertEquals(SourceType.ALIPAY, event.sourceType)
    }

    @Test
    fun `unattributed payment result keeps image source instead of adopting advertisement platform`() {
        val result = decide(
            candidates = listOf(
                alipayPaymentSuccessCandidate(
                    chargedAmount = "12.80",
                    originalAmount = "12.80",
                    discountAmount = null,
                    includeRewards = false
                )
            ),
            capturedAt = CAPTURE_213
        )

        val event = result.eventDecisions.single().event
        assertEquals(12.80, event.amount, 0.001)
        assertEquals(SourceType.IMAGE, event.sourceType)
    }

    @Test
    fun `corroborated Taobao delivery roles set the order source without a single deciding label`() {
        val rawText = """
            商家正在备餐
            改订单信息
            集点返红包
            闪购 山野牛肉汤(中心城店)>
            蜂鸟准时达
            价格明细
            实付 ¥38.90
            订单号 8000000000000000000
        """.trimIndent()
        val result = decide(
            candidates = listOf(
                OcrTextCandidate(
                    text = rawText,
                    spatialText = rawText,
                    lines = listOf(
                        OcrLineBox("商家正在备餐", 50, 260, 520, 340),
                        OcrLineBox("改订单信息", 50, 870, 420, 930),
                        OcrLineBox("集点返红包", 50, 1380, 420, 1440),
                        OcrLineBox("闪购 山野牛肉汤(中心城店)>", 50, 1710, 760, 1780),
                        OcrLineBox("蜂鸟准时达", 900, 1710, 1090, 1780),
                        OcrLineBox("价格明细", 50, 2000, 280, 2060),
                        OcrLineBox("实付 ¥38.90", 750, 1990, 1090, 2060),
                        OcrLineBox("订单号 8000000000000000000", 50, 2410, 900, 2470)
                    )
                )
            ),
            capturedAt = CAPTURE_213
        )

        val event = result.eventDecisions.single().event
        assertEquals("闪购 山野牛肉汤(中心城店)", event.merchant)
        assertEquals(38.90, event.amount, 0.001)
        assertEquals(SourceType.TAOBAO, event.sourceType)
    }

    @Test
    fun `merged Taobao merchant and delivery badge still produce one importable food delivery event`() {
        val rawText = """
            商家正在备餐
            改订单信息
            闪购 暖野牛肉汤(中心店)> 蜂鸟准时达
            价格明细
            总优惠 ¥3.00
            实付 ¥38.90
            订单号 8000000000000000001
            订单时间 2026-08-01 13:58:20
        """.trimIndent()

        val result = decide(
            candidates = listOf(
                OcrTextCandidate(
                    text = rawText,
                    spatialText = rawText,
                    lines = listOf(
                        OcrLineBox("商家正在备餐", 42, 180, 520, 250),
                        OcrLineBox("改订单信息", 42, 300, 420, 360),
                        OcrLineBox("闪购 暖野牛肉汤(中心店)> 蜂鸟准时达", 42, 405, 1092, 449),
                        OcrLineBox("价格明细", 42, 670, 310, 730),
                        OcrLineBox("总优惠 ¥3.00", 650, 610, 1092, 665),
                        OcrLineBox("实付 ¥38.90", 720, 670, 1092, 730),
                        OcrLineBox("订单号 8000000000000000001", 42, 1405, 900, 1465),
                        OcrLineBox("订单时间 2026-08-01 13:58:20", 42, 1818, 900, 1880)
                    )
                )
            ),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        val event = result.eventDecisions.single().event
        assertEquals("闪购 暖野牛肉汤(中心店)", event.merchant)
        assertEquals(38.90, event.amount, 0.001)
        assertEquals(SourceType.TAOBAO, event.sourceType)
        assertEquals("外卖聚餐", event.l2Category)
    }

    @Test
    fun `same merchant and amount without category semantics requires review instead of other consumption`() {
        val rawText = "收款方：测试服务公司\n支付金额：¥23.40"
        val previous = HistoricalOrderFacts(
            evidenceId = 10L,
            linkedExpenseId = 20L,
            capturedAt = CAPTURE_213,
            rawText = rawText,
            parsedAmount = 23.40,
            parsedMerchant = "测试服务公司",
            analysisSummary = ""
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213 + 10 * 60_000L,
            history = listOf(previous)
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertTrue(result.eventDecisions.isEmpty())
        assertEquals(ScreenshotDecisionReason.INSUFFICIENT_IMAGE_EVIDENCE, result.reasonCode)
    }

    @Test
    fun `same itemized order remains duplicate when recaptured two hours later without order number`() {
        val rawText = """
            美团
            商品费用
            满佳壹超市（相城中心店）>
            周长江小豆条 12g/袋
            认养一头牛浓浓系列牛乳冰淇淋
            展开商品(共15件)
            实付款 ¥26.05
        """.trimIndent()
        val previous = HistoricalOrderFacts(
            evidenceId = 12L,
            linkedExpenseId = 22L,
            capturedAt = CAPTURE_213,
            rawText = rawText,
            parsedAmount = 26.05,
            parsedMerchant = "满住喜超市(相城中心店)",
            analysisSummary = ""
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213 + 2 * 60 * 60_000L,
            history = listOf(previous)
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, result.eventDecisions.single().ledgerAction)
        assertEquals(12L, result.eventDecisions.single().matchedEvidenceId)
    }

    @Test
    fun `different products remain distinct beyond the normal window despite matching store amount and item count`() {
        val previousText = """
            美团
            商品费用
            满佳壹超市（相城中心店）>
            周长江小豆条 12g/袋
            认养一头牛浓浓系列牛乳冰淇淋
            展开商品(共15件)
            实付款 ¥26.05
        """.trimIndent()
        val currentText = """
            美团
            商品费用
            满佳壹超市（相城中心店）>
            可口可乐无糖汽水
            新疆灰枣家庭装
            展开商品(共15件)
            实付款 ¥26.05
        """.trimIndent()
        val previous = HistoricalOrderFacts(
            evidenceId = 13L,
            linkedExpenseId = 23L,
            capturedAt = CAPTURE_213,
            rawText = previousText,
            parsedAmount = 26.05,
            parsedMerchant = "满佳壹超市(相城中心店)",
            analysisSummary = ""
        )

        val result = decide(
            candidates = listOf(OcrTextCandidate(currentText, currentText, emptyList())),
            capturedAt = CAPTURE_213 + 2 * 60 * 60_000L,
            history = listOf(previous)
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `duplicate with worse merchant OCR never requests automatic repair`() {
        val previousRaw = """
            订单信息
            订单号码 302211070536462493
            商品费用
            南枫记·示例餐厅(星河中心店)>
            共7件
            合计¥32.93
        """.trimIndent()
        val previous = HistoricalOrderFacts(
            evidenceId = 227L,
            linkedExpenseId = 13_229L,
            capturedAt = CAPTURE_225,
            rawText = previousRaw,
            parsedAmount = 32.93,
            parsedMerchant = "南枫记·示例餐厅(星河中心店)",
            analysisSummary = ""
        )
        val worse = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates().map { candidate ->
            candidate.copy(
                text = candidate.text.replace("示例餐厅(星河中心衔店)", "示例餐庁(星河中心店)"),
                spatialText = candidate.spatialText.replace("示例餐厅(星河中心衔店)", "示例餐庁(星河中心店)")
            )
        }

        val result = decide(worse, CAPTURE_226, listOf(previous))

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, result.eventDecisions.single().ledgerAction)
        assertEquals(false, result.eventDecisions.single().repairMatchedExpense)
    }

    @Test
    fun `a duplicate evidence row can deduplicate but can never authorize ledger repair`() {
        val rawText = """
            订单信息
            订单号码 302211070536462493
            商品费用
            测试餐厅>
            共2件
            合计¥18.00
            下单时间 2026-07-13 13:15:42
        """.trimIndent()
        val previous = HistoricalOrderFacts(
            evidenceId = 228L,
            linkedExpenseId = 13_229L,
            capturedAt = CAPTURE_213,
            rawText = rawText,
            parsedAmount = 18.0,
            parsedMerchant = "测试餐厅",
            analysisSummary = "",
            repairEligible = false
        )

        val result = decide(
            listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            CAPTURE_213 + 60_000L,
            listOf(previous)
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, result.eventDecisions.single().ledgerAction)
        assertEquals(false, result.eventDecisions.single().repairMatchedExpense)
    }

    @Test
    fun `real WeChat bill uses merchant full name without label prefix`() {
        val result = decide(ScreenshotFindN5OrderFixtures.wechatBill159Candidates(), CAPTURE_213)
        val event = result.eventDecisions.single().event

        assertEquals("古茗科技集团有限公司", event.merchant)
        assertEquals(113.0, event.amount, 0.001)
        assertEquals(SourceType.WECHAT_PAY, event.sourceType)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals("饮料咖啡", event.l2Category)
        assertEquals(
            LocalDateTime.of(2026, 6, 20, 15, 1, 56)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun `payment detail with a vehicle plate is categorized as parking`() {
        val rawText = """
            当前状态 支付成功
            支付时间 2026年6月21日 16:16:41
            商品 宿迁泗阳吾悦广场苏NDX5095
            商户全称 新城吾悦商业管理集团有限公司上海分公司
            收单机构 银联商务支付股份有限公司
            支付方式 零钱
            -2.80
        """.trimIndent()

        assertEquals(
            listOf("宿迁泗阳吾悦广场苏NDX5095"),
            ScreenshotPaymentDetailEvidenceExtractor.extract(rawText, CAPTURE_213)
                ?.fields
                .orEmpty()
                .filterIsInstance<ScreenshotFieldContribution.ProductHint>()
                .map(ScreenshotFieldContribution.ProductHint::value)
        )

        val result = decide(listOf(OcrTextCandidate(rawText, rawText, emptyList())), CAPTURE_213)
        val event = result.eventDecisions.single().event

        assertEquals("新城吾悦商业管理集团有限公司上海分公司", event.merchant)
        assertEquals(2.8, event.amount, 0.001)
        assertEquals(L1Category.TRANSPORT, event.l1Category)
        assertEquals("加油停车", event.l2Category)
        assertEquals(ScreenshotTransactionTimeSource.ORDER_TIME, result.facts?.timeSource)
    }

    @Test
    fun `completed phone recharge order keeps store amount and phone category`() {
        val rawText = """
            已充值
            香港测试旅游专营店 平台国际
            美国 ultra 紫卡充值话费 ultramobile paygo tmobile 美国电话卡充值
            购买份数 x1
            实付金额
            ¥158.00 明细
            订单详细信息
        """.trimIndent()

        val result = decide(listOf(OcrTextCandidate(rawText, rawText, emptyList())), CAPTURE_213)
        val event = result.eventDecisions.single().event

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals("香港测试旅游专营店", event.merchant)
        assertEquals(158.0, event.amount, 0.001)
        assertEquals(L1Category.DIGITAL_SERVICE, event.l1Category)
        assertEquals("手机话费", event.l2Category)
        assertEquals(CAPTURE_213, event.timestamp)
    }

    @Test
    fun `qr transfer detail uses signed amount exact time and transfer semantics`() {
        val rawText = """
            扫二维码付款-给小南
            -10.00
            当前状态 支付成功
            收款方备注 二维码收款
            支付方式 零钱
            转账时间 2026年6月16日 09:39:52
            转账单号 10001073012026061600323943662181
            本服务由财付通提供
        """.trimIndent()

        val result = decide(listOf(OcrTextCandidate(rawText, rawText, emptyList())), CAPTURE_213)
        val event = result.eventDecisions.single().event

        assertEquals("小南", event.merchant)
        assertEquals(10.0, event.amount, 0.001)
        assertEquals(SourceType.WECHAT_PAY, event.sourceType)
        assertEquals(com.nanzhufeng.expensecapture.domain.model.EventType.TRANSFER, event.eventType)
        assertEquals(
            LocalDateTime.of(2026, 6, 16, 9, 39, 52)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun `real JD home feed is not a transaction`() {
        val result = decide(ScreenshotFindN5OrderFixtures.jdHomeFeed224Candidates(), CAPTURE_213)

        assertEquals(ScreenshotLedgerAction.NOT_TRANSACTION, result.overallAction)
        assertTrue(result.eventDecisions.isEmpty())
    }

    @Test
    fun `same priority merchant disagreement is a field conflict`() {
        val first = "订单信息\n商品费用\n甲餐厅>\n共2件\n合计¥18.00"
        val second = "订单信息\n商品费用\n乙餐厅>\n共2件\n合计¥18.00"

        val result = decide(
            candidates = listOf(
                OcrTextCandidate(first, first, emptyList()),
                OcrTextCandidate(second, second, emptyList())
            ),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotDecisionReason.FIELD_CONFLICT, result.reasonCode)
        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertTrue(result.eventDecisions.isEmpty())
        assertEquals(18.0, result.reviewSuggestion?.draft?.amount ?: 0.0, 0.001)
        assertNull(result.reviewSuggestion?.draft?.merchant)
        val issue = result.reviewSuggestion?.issues?.single()
        assertEquals(CaptureReviewIssueCode.MERCHANT_CONFLICT, issue?.code)
        assertTrue(issue?.candidateValues.orEmpty().any { it.contains("甲餐厅") })
        assertTrue(issue?.candidateValues.orEmpty().any { it.contains("乙餐厅") })
    }

    @Test
    fun `order store is recorded while secondary payment payee stays trace evidence`() {
        val rawText = """
            订单信息
            商品费用
            山野小馆(中心店)>
            共2件
            合计¥32.93
            收款方：城市网络科技有限公司
        """.trimIndent()

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotDecisionReason.READY, result.reasonCode)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals("山野小馆(中心店)", result.facts?.merchant)
        assertEquals(32.93, result.facts?.settlementAmount ?: 0.0, 0.001)
    }

    @Test
    fun `conflicting product semantics keep resolved order fields for review`() {
        val rawText = "订单信息\n商品费用\n满佳喜超市(相城中心店)>\nQQ糖\n抽纸巾\n实付款¥27.25"

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertEquals("满佳喜超市(相城中心店)", result.reviewSuggestion?.draft?.merchant)
        assertEquals(27.25, result.reviewSuggestion?.draft?.amount ?: 0.0, 0.001)
        assertEquals(CaptureReviewIssueCode.CATEGORY_CONFLICT, result.reviewSuggestion?.issues?.single()?.code)
    }

    @Test
    fun `delivery order status text and discount cannot replace merchant or paid total`() {
        val rawText = """
            商家正在备餐>
            【1对1急送已开启】>
            闪购喜茶(苏州北高铁站吾悦店)>
            蜂鸟准时达
            共3件
            订单信息
            总优惠¥19.7 实付¥4
            订单号 8099400353259411720
            查看全部>
        """.trimIndent()

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213
        )

        val merchant = result.facts?.merchant ?: result.reviewSuggestion?.draft?.merchant
        val amount = result.facts?.settlementAmount ?: result.reviewSuggestion?.draft?.amount
        assertEquals("闪购喜茶(苏州北高铁站吾悦店)", merchant)
        assertEquals(4.0, amount ?: 0.0, 0.001)
        assertTrue(result.reviewSuggestion?.issues.orEmpty().none { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT })
        assertTrue(result.reviewSuggestion?.issues.orEmpty().none { it.code == CaptureReviewIssueCode.AMOUNT_CONFLICT })
    }

    @Test
    fun `order total label wins over spatial item paid amounts`() {
        val rawText = """
            订单信息
            商品费用
            示例超市(中心店)>
            商品甲
            商品乙
            商品丙
            实付款
        """.trimIndent()
        val candidate = OcrTextCandidate(
            text = rawText,
            spatialText = rawText,
            lines = listOf(
                OcrLineBox("订单信息", 24, 20, 160, 52),
                OcrLineBox("商品费用", 24, 80, 160, 112),
                OcrLineBox("示例超市(中心店)>", 24, 128, 300, 160),
                OcrLineBox("商品甲", 24, 200, 120, 232),
                OcrLineBox("实付", 360, 200, 424, 232),
                OcrLineBox("¥1.02", 450, 200, 530, 232),
                OcrLineBox("商品乙", 24, 252, 120, 284),
                OcrLineBox("实付", 360, 252, 424, 284),
                OcrLineBox("¥0.54", 450, 252, 530, 284),
                OcrLineBox("商品丙", 24, 304, 120, 336),
                OcrLineBox("实付", 360, 304, 424, 336),
                OcrLineBox("¥1.30", 450, 304, 530, 336),
                OcrLineBox("实付款", 300, 400, 400, 432),
                OcrLineBox("¥27.25", 450, 400, 550, 432)
            )
        )

        val result = decide(listOf(candidate), CAPTURE_213)

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals("零食水果", result.eventDecisions.single().event.l2Category)
        assertEquals(27.25, result.facts?.settlementAmount ?: 0.0, 0.001)
    }

    @Test
    fun `standalone order total label accepts repeated clean payment crop total`() {
        val source = OcrTextCandidate(
            text = """
                订单信息
                商品费用
                满佳喜超市(相城中心店)>
                商品甲 实付¥1.02
                商品乙 实付¥0.54
                商品丙 实付¥1.30
                实付款
            """.trimIndent(),
            spatialText = "",
            lines = emptyList()
        )
        val chineseCropOrigin = OcrRecognitionEvidence(
            recognizerKind = OcrRecognizerKind.CHINESE,
            preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        )
        val latinCropOrigin = OcrRecognitionEvidence(
            recognizerKind = OcrRecognizerKind.LATIN,
            preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        )
        val result = decide(
            candidates = listOf(
                source,
                OcrTextCandidate("实付¥1.30\n¥27.25", "", emptyList(), chineseCropOrigin),
                OcrTextCandidate("¥27.25", "", emptyList(), latinCropOrigin)
            ),
            capturedAt = CAPTURE_213
        )

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals(27.25, result.eventDecisions.single().event.amount, 0.001)
        assertTrue(result.eventDecisions.single().event.l1Category != L1Category.OTHER_ABNORMAL)
    }

    @Test
    fun `multi event ledger uses explicit supermarket category without other consumption`() {
        val rawText = """
            07/13 13:15 | 测试奶茶店 | - 18.00
            07/13 14:20 | 测试生活超市 | - 25.00
        """.trimIndent()
        val candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList()))
        val firstAnalysis = ScreenshotAnalysisEngine.analyze(candidates, CAPTURE_213)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, firstAnalysis.orderDecision.overallAction)
        assertEquals(2, firstAnalysis.orderDecision.eventDecisions.size)
        assertTrue(firstAnalysis.orderDecision.eventDecisions.none { it.event.l2Category == "其他消费" })
        assertEquals("零食水果", firstAnalysis.orderDecision.eventDecisions.first { it.event.merchant.contains("超市") }.event.l2Category)
    }

    @Test
    fun `single ledger row is accepted by the core without order status`() {
        val rawText = "07/13 13:15 | 测试奶茶店 | - 18.00"

        val result = decide(
            candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList())),
            capturedAt = CAPTURE_213
        )

        assertEquals(1, result.eventDecisions.size)
        assertEquals("测试奶茶店", result.eventDecisions.single().event.merchant)
        assertEquals(18.0, result.eventDecisions.single().event.amount, 0.001)
    }

    @Test
    fun `replayed coupon order deduplicates both meal and coupon`() {
        val candidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates()
        val firstAnalysis = ScreenshotAnalysisEngine.analyze(candidates, CAPTURE_213)
        assertEquals(2, firstAnalysis.orderDecision.eventDecisions.size)
        val historical = HistoricalOrderFacts(
            evidenceId = 208L,
            linkedExpenseId = null,
            capturedAt = CAPTURE_213,
            rawText = firstAnalysis.rawText,
            parsedAmount = firstAnalysis.event?.amount,
            parsedMerchant = firstAnalysis.event?.merchant,
            analysisSummary = ScreenshotAnalysisSummaryCodec.encode(firstAnalysis, CAPTURE_213)
        )

        val replay = decide(candidates, CAPTURE_213 + 5 * 60_000L, listOf(historical))

        assertEquals(2, replay.eventDecisions.size)
        assertTrue(replay.eventDecisions.all { it.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER })
    }

    @Test
    fun `exact order id never lets merchant conflict create a new coupon event`() {
        val orderId = "8000000000000000001"
        val base = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates()
        val first = base.first()
        val firstWithOrderId = first.copy(
            text = first.text + "\n订单号 $orderId",
            spatialText = first.spatialText + "\n订单号 $orderId"
        )
        val conflicting = firstWithOrderId.copy(
            text = firstWithOrderId.text.replace("南枫记·示例餐厅(星河中心衔店)", "另一家示例餐厅(星河中心店)"),
            spatialText = firstWithOrderId.spatialText.replace(
                "南枫记·示例餐厅(星河中心衔店)",
                "另一家示例餐厅(星河中心店)"
            )
        )
        val historical = HistoricalOrderFacts(
            evidenceId = 901L,
            linkedExpenseId = 902L,
            capturedAt = CAPTURE_213,
            rawText = "订单号 $orderId\n实付¥36.8",
            parsedAmount = 36.8,
            parsedMerchant = "历史示例商家",
            analysisSummary = ""
        )

        val replay = decide(
            candidates = listOf(firstWithOrderId, conflicting) + base.drop(1),
            capturedAt = CAPTURE_213 + 5 * 60_000L,
            history = listOf(historical)
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, replay.overallAction)
        assertTrue(replay.eventDecisions.isNotEmpty())
        assertTrue(replay.eventDecisions.all { it.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER })
        assertTrue(replay.eventDecisions.all { it.matchedEvidenceId == 901L })
        assertTrue(replay.eventDecisions.all { it.matchedExpenseId == 902L })
        assertTrue(replay.eventDecisions.none { it.repairMatchedExpense })
    }

    @Test
    fun `deleted exact order id cannot bypass merchant conflict`() {
        val orderId = "8000000000000000002"
        val first = "订单信息\n商品费用\n甲餐厅>\n实付¥18.00\n订单号 $orderId"
        val second = "订单信息\n商品费用\n乙餐厅>\n实付¥18.00\n订单号 $orderId"
        val detachedHistory = HistoricalOrderFacts(
            evidenceId = 903L,
            linkedExpenseId = null,
            capturedAt = CAPTURE_213,
            rawText = "订单号 $orderId\n实付¥18.00",
            parsedAmount = 18.0,
            parsedMerchant = "历史示例商家",
            analysisSummary = ""
        )

        val replay = decide(
            candidates = listOf(
                OcrTextCandidate(first, first, emptyList()),
                OcrTextCandidate(second, second, emptyList())
            ),
            capturedAt = CAPTURE_213 + 5 * 60_000L,
            history = listOf(detachedHistory)
        )

        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, replay.overallAction)
        assertEquals(ScreenshotDecisionReason.FIELD_CONFLICT, replay.reasonCode)
        assertTrue(replay.eventDecisions.isEmpty())
    }

    @Test
    fun `legacy screenshot extractors contribute fields without final events`() {
        val compact = ScreenshotCompactOrderEvidenceExtractor.extract(
            rawText = "商品费用\n测试餐厅>\n合计¥18.80",
            candidates = emptyList(),
            capturedAt = CAPTURE_213
        )

        assertTrue(compact?.fields.orEmpty().any { it is ScreenshotFieldContribution.Merchant })
        assertTrue(compact?.fields.orEmpty().any { it is ScreenshotFieldContribution.SettlementAmount })
    }

    @Test
    fun `payment detail contributes merchant and amount without completion status`() {
        val contribution = ScreenshotPaymentDetailEvidenceExtractor.extract(
            rawText = "收款方：测试服务公司\n支付金额：¥23.40",
            capturedAt = CAPTURE_213
        )

        assertTrue(contribution?.fields.orEmpty().any { it is ScreenshotFieldContribution.Merchant })
        assertTrue(contribution?.fields.orEmpty().any { it is ScreenshotFieldContribution.SettlementAmount })
    }

    @Test
    fun `commerce adapters contribute context while shared resolvers own merchant and amount`() {
        val jd = ScreenshotCommerceOrderEvidenceExtractor.extract(
            rawText = """
                三星京东自营官方旗舰店 >
                三星45W充电器
                实付款
                合计¥269
                订单编号 2600875663921
                支付方式 银行卡支付
            """.trimIndent(),
            capturedAt = CAPTURE_213
        )
        val marketplace = ScreenshotCommerceOrderEvidenceExtractor.extract(
            rawText = """
                龙太姜食官方旗舰店
                【龙大姜食】轻卤肥肠猪大肠
                实付款 | 97.90
                订单编号 6949348199250138872
            """.trimIndent(),
            capturedAt = CAPTURE_213
        )

        assertTrue(jd?.fields.orEmpty().any { it is ScreenshotFieldContribution.Platform })
        assertTrue(jd?.fields.orEmpty().any { it is ScreenshotFieldContribution.ProductHint })
        assertTrue(jd?.fields.orEmpty().none { it is ScreenshotFieldContribution.Merchant })
        assertTrue(jd?.fields.orEmpty().none { it is ScreenshotFieldContribution.SettlementAmount })
        assertTrue(marketplace?.fields.orEmpty().any { it is ScreenshotFieldContribution.Merchant })
        assertTrue(marketplace?.fields.orEmpty().any { it is ScreenshotFieldContribution.SettlementAmount })
    }

    @Test
    fun `evidence 214 merges same coordinate comma decimal`() {
        val result = decide(ScreenshotFindN5OrderFixtures.fulaiweiCommaDecimal214Candidates(), CAPTURE_214)

        assertEquals(32.93, result.facts?.settlementAmount ?: 0.0, 0.001)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `evidence 226 keeps direct full amount and never degrades to missing`() {
        val result = decide(ScreenshotFindN5OrderFixtures.fulaiweiTruncated226Candidates(), CAPTURE_226)

        assertEquals(32.93, result.facts?.settlementAmount ?: 0.0, 0.001)
        assertNotEquals(ScreenshotDecisionReason.EXTRACTION_DEFECT, result.reasonCode)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `order number participates in dedup but never gates capture`() {
        val first = history(
            evidenceId = 213L,
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates(),
            capturedAt = CAPTURE_213
        )

        val result = decide(
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates(),
            capturedAt = CAPTURE_225,
            history = listOf(first)
        )

        assertNotNull(result.facts?.orderId)
        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, result.eventDecisions.single().ledgerAction)
        assertEquals(213L, result.eventDecisions.single().matchedEvidenceId)
    }

    @Test
    fun `same order survives merchant OCR drift and deleted ledger by structural anchors`() {
        val first = history(
            evidenceId = 219L,
            candidates = ScreenshotFindN5OrderFixtures.supermarket219Candidates(),
            capturedAt = CAPTURE_219,
            linkedExpenseId = null
        )

        val result = decide(
            candidates = ScreenshotFindN5OrderFixtures.supermarket220Candidates(),
            capturedAt = CAPTURE_220,
            history = listOf(first)
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, result.eventDecisions.single().ledgerAction)
        assertEquals(219L, result.eventDecisions.single().matchedEvidenceId)
    }

    @Test
    fun `different order numbers remain distinct even when other facts match`() {
        val previous = history(
            evidenceId = 225L,
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates(),
            capturedAt = CAPTURE_225
        )
        val different = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates().map { candidate ->
            candidate.copy(
                text = candidate.text.replace("30221107 05364624 93", "99999999 99999999 99"),
                spatialText = candidate.spatialText.replace("30221107 05364624 93", "99999999 99999999 99")
            )
        }

        val result = decide(different, CAPTURE_225 + 60_000L, listOf(previous))

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `delivery and completion text never changes order identity`() {
        val withStatus = decide(ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates(), CAPTURE_213)
        val withoutStatus = decide(
            ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates().map { candidate ->
                candidate.copy(
                    text = candidate.text.replace("尊敬的黑金会员,骑手正在为您送货\n", ""),
                    spatialText = candidate.spatialText.replace("尊敬的黑金会员,骑手正在为您送货\n", "")
                )
            },
            CAPTURE_213
        )

        assertEquals(withStatus.facts, withoutStatus.facts)
        assertEquals(withStatus.eventDecisions.map { it.ledgerAction }, withoutStatus.eventDecisions.map { it.ledgerAction })
    }

    private fun decide(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long,
        history: List<HistoricalOrderFacts> = emptyList()
    ): ScreenshotOrderDecisionResult = ScreenshotOrderDecisionCore.decide(
        ScreenshotOrderDecisionInput(
            capturedAt = capturedAt,
            candidates = candidates,
            historicalOrders = history
        )
    )

    private fun alipayPaymentSuccessCandidate(
        chargedAmount: String = "4.80",
        originalAmount: String = "5.00",
        discountAmount: String? = "0.20",
        includeRewards: Boolean = true
    ): OcrTextCandidate {
        val text = buildList {
            discountAmount?.let { add("百次立减") }
            add("中国共产党南枫市委员会组织部")
            add("交易方式")
            if (includeRewards) add("账单贴纸+1 学分+50")
            add("支付成功")
            add("¥$chargedAmount")
            add("淘宝闪购")
            add("广告")
            add("Y$originalAmount")
            discountAmount?.let { add("-¥$it") }
        }.joinToString("\n")
        val spatialText = buildList {
            add("支付成功")
            add("¥$chargedAmount")
            add("中国共产党南枫市委员会组织部 | Y$originalAmount")
            discountAmount?.let { add("百次立减 | -¥$it") }
            add("交易方式 | 北京银行信用购")
            if (includeRewards) add("账单贴纸+1 | 学分+50")
            add("广告")
            add("淘宝 | 淘宝闪购")
        }.joinToString("\n")
        return OcrTextCandidate(
            text = text,
            spatialText = spatialText,
            lines = buildList {
                add(OcrLineBox("支付成功", 438, 186, 690, 241))
                add(OcrLineBox("¥$chargedAmount", 415, 319, 717, 414))
                add(OcrLineBox("中国共产党南枫市委员会组织部", 71, 520, 650, 556))
                add(OcrLineBox("Y$originalAmount", 966, 523, 1073, 553))
                discountAmount?.let {
                    add(OcrLineBox("百次立减", 69, 594, 218, 630))
                    add(OcrLineBox("-¥$it", 944, 597, 1073, 627))
                }
                add(OcrLineBox("交易方式", 68, 668, 217, 704))
                add(OcrLineBox("北京银行信用购", 790, 667, 1070, 704))
                if (includeRewards) {
                    add(OcrLineBox("账单贴纸+1", 159, 793, 390, 842))
                    add(OcrLineBox("学分+50", 470, 793, 620, 842))
                }
                add(OcrLineBox("广告", 995, 1472, 1065, 1495))
                add(OcrLineBox("淘宝闪购", 221, 2083, 385, 2122))
            }
        )
    }

    private fun history(
        evidenceId: Long,
        candidates: List<OcrTextCandidate>,
        capturedAt: Long,
        linkedExpenseId: Long? = evidenceId + 10_000L
    ): HistoricalOrderFacts {
        val analysis = ScreenshotAnalysisEngine.analyze(candidates, capturedAt)
        return HistoricalOrderFacts(
            evidenceId = evidenceId,
            linkedExpenseId = linkedExpenseId,
            capturedAt = capturedAt,
            rawText = analysis.rawText,
            parsedAmount = analysis.event?.amount,
            parsedMerchant = analysis.event?.merchant,
            analysisSummary = ""
        )
    }

    private companion object {
        const val CAPTURE_213 = 1_784_001_338_397L
        const val CAPTURE_214 = 1_784_001_748_263L
        const val CAPTURE_219 = 1_784_003_985_429L
        const val CAPTURE_220 = 1_784_004_013_352L
        const val CAPTURE_225 = 1_784_005_370_935L
        const val CAPTURE_226 = 1_784_005_749_152L
    }
}
