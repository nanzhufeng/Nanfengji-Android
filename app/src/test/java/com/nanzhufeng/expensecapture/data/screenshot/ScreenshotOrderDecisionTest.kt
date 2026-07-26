package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.L1Category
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
    fun `same merchant and amount without order or structural anchors remains distinct`() {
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

        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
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
            福来魏·凉皮大王肉夹馍(泰元商业街店)>
            共7件
            合计¥32.93
        """.trimIndent()
        val previous = HistoricalOrderFacts(
            evidenceId = 227L,
            linkedExpenseId = 13_229L,
            capturedAt = CAPTURE_225,
            rawText = previousRaw,
            parsedAmount = 32.93,
            parsedMerchant = "福来魏·凉皮大王肉夹馍(泰元商业街店)",
            analysisSummary = ""
        )
        val worse = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates().map { candidate ->
            candidate.copy(
                text = candidate.text.replace("凉皮大王肉夹馍(泰元商业街衔店)", "凉皮大王肉史慎(奉元商业街店)"),
                spatialText = candidate.spatialText.replace("凉皮大王肉夹馍(泰元商业街衔店)", "凉皮大王肉史慎(奉元商业街店)")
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
        assertEquals(27.25, result.eventDecisions.single().event.amount, 0.001)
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
    }

    @Test
    fun `replayed multi event ledger screenshot deduplicates every event`() {
        val rawText = """
            07/13 13:15 | 测试奶茶店 | - 18.00
            07/13 14:20 | 测试生活超市 | - 25.00
        """.trimIndent()
        val candidates = listOf(OcrTextCandidate(rawText, rawText, emptyList()))
        val firstAnalysis = ScreenshotAnalysisEngine.analyze(candidates, CAPTURE_213)
        assertEquals(2, firstAnalysis.orderDecision.eventDecisions.size)
        val historical = HistoricalOrderFacts(
            evidenceId = 300L,
            linkedExpenseId = null,
            capturedAt = CAPTURE_213,
            rawText = firstAnalysis.rawText,
            parsedAmount = null,
            parsedMerchant = null,
            analysisSummary = ScreenshotAnalysisSummaryCodec.encode(firstAnalysis, CAPTURE_213)
        )

        val replay = decide(candidates, CAPTURE_213 + 5 * 60_000L, listOf(historical))

        assertEquals(2, replay.eventDecisions.size)
        assertTrue(replay.eventDecisions.all { it.ledgerAction == ScreenshotLedgerAction.DUPLICATE_ORDER })
        assertTrue(replay.eventDecisions.all { it.matchedEvidenceId == 300L })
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
    fun `commerce orders contribute fields without delivery or completion status`() {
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

        assertTrue(jd?.fields.orEmpty().any { it is ScreenshotFieldContribution.Merchant })
        assertTrue(jd?.fields.orEmpty().any { it is ScreenshotFieldContribution.SettlementAmount })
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
