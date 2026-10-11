package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTextExpenseParserTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val importedAt = LocalDateTime.of(2026, 7, 8, 12, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun darkLedgerBackslashCurrencyGlyphKeepsRepeatedMerchantRowAmount() {
        val detail = "11/16 17:17 | 老醋三样、炭烤鸡皮、尖椒包香肠"
        val amount = "-\\10.50"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 465, 12_786, 1_155, 12_824),
                        OcrLineBox(amount, 1_742, 12_762, 1_880, 12_791)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 11_284,
                        segmentBottom = 13_884,
                        sourceImageWidth = 2_248,
                        sourceImageHeight = 17_309
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(10.5), result.events.map { it.amount })
    }

    @Test
    fun spatialLedgerKeepsCommaThousandsAmountBoundToNearbyDetailRow() {
        val detail = "05/06 10:46| iPhone17256G"
        val amount = "-Y6,599.00"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 494, 8_457, 902, 8_489),
                        OcrLineBox(amount, 1_673, 8_430, 1_880, 8_463)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 6_448,
                        segmentBottom = 9_048,
                        sourceImageWidth = 2_248,
                        sourceImageHeight = 12_519
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(6_599.0), result.events.map { it.amount })
        assertEquals("iPhone17256G", result.events.single().merchant)
    }

    @Test
    fun spatialLedgerKeepsReadableLatinMerchantInsteadOfDiscardingTheOrder() {
        val detail = "07/08 22:15 | 自动记账 | Pockyt Shop"
        val amount = "-Y681.39"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 494, 8457, 1092, 8489),
                        OcrLineBox(amount, 1673, 8430, 1880, 8463)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 6448,
                        segmentBottom = 9048,
                        sourceImageWidth = 2248,
                        sourceImageHeight = 12519
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(681.39), result.events.map { it.amount })
        assertEquals("Pockyt Shop", result.events.single().merchant)
    }

    @Test
    fun spatialLedgerTrimsLeadingOcrCurrencySlashFromLatinMerchant() {
        val detail = "06/02 08:33 | 自动记账 | \\giffgaff"
        val amount = "-Y107.69"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 200, 11720, 514, 11757),
                        OcrLineBox(amount, 1673, 11693, 1880, 11726)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.LATIN,
                        segmentTop = 10446,
                        segmentBottom = 12726,
                        sourceImageWidth = 2248,
                        sourceImageHeight = 17309
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(107.69), result.events.map { it.amount })
        assertEquals("giffgaff", result.events.single().merchant)
    }

    @Test
    fun compactLedgerAcceptsOcrLineWithoutWhitespaceBetweenDateAndTime() {
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "正餐\n06/2811:24 1神券包 -Y12.00\n正餐\n06/28 11:14 虎邦辣椒酱 -Y51.21",
                    spatialText = "正餐\n06/2811:24 1神券包 -Y12.00\n正餐\n06/28 11:14 虎邦辣椒酱 -Y51.21",
                    lines = emptyList(),
                    origin = OcrRecognitionEvidence(recognizerKind = OcrRecognizerKind.CHINESE)
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        val event = result.events.single { it.amount == 12.0 && it.merchant == "神券包" }
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals("早中晚餐", event.l2Category)
    }

    @Test
    fun spatialLedgerAcceptsOcrLineWithoutWhitespaceBetweenDateAndTime() {
        val detail = "01/2912:43|火箭-经济型网约车服务"
        val amount = "-Y51.45"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 478, 4_395, 1_019, 4_431),
                        OcrLineBox(amount, 1_673, 4_368, 1_880, 4_401)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 3_224,
                        segmentBottom = 5_824,
                        sourceImageWidth = 2_248,
                        sourceImageHeight = 16_953
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(51.45), result.events.map { it.amount })
        assertEquals("火箭-经济型网约车服务", result.events.single().merchant)
        assertEquals(
            LocalDateTime.of(2026, 1, 29, 12, 43).atZone(zone).toInstant().toEpochMilli(),
            result.events.single().timestamp
        )
    }

    @Test
    fun compactTimestampDoesNotSwapDayAndHourWhenWhitespaceIsMissing() {
        val detail = "07/0818:18|麻辣鸭小腿,手撕斯鸡脖,西梅果脯"
        val amount = "-Y27.36"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "$detail\n$amount",
                    spatialText = "$detail\n$amount",
                    lines = listOf(
                        OcrLineBox(detail, 478, 1_572, 1_480, 1_608),
                        OcrLineBox(amount, 1_673, 1_545, 1_880, 1_578)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 0,
                        segmentBottom = 2_600,
                        sourceImageWidth = 2_248,
                        sourceImageHeight = 17_309
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(listOf(27.36), result.events.map { it.amount })
        assertEquals(
            LocalDateTime.of(2026, 7, 8, 18, 18).atZone(zone).toInstant().toEpochMilli(),
            result.events.single().timestamp
        )
    }

    @Test
    fun spatialLedgerRejectsAllCapsLatinOcrFragmentsAsMerchantNames() {
        val firstDetail = "02/09 11:59|NEUYBH"
        val firstAmount = "-Y298.00"
        val secondDetail = "03/18 13:14|BIMLL"
        val secondAmount = "-Y387.99"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = listOf(firstDetail, firstAmount, secondDetail, secondAmount).joinToString("\n"),
                    spatialText = listOf(firstDetail, firstAmount, secondDetail, secondAmount).joinToString("\n"),
                    lines = listOf(
                        OcrLineBox(firstDetail, 478, 8_934, 943, 8_969),
                        OcrLineBox(firstAmount, 1_673, 8_907, 1_880, 8_940),
                        OcrLineBox(secondDetail, 478, 6_371, 767, 6_405),
                        OcrLineBox(secondAmount, 1_673, 6_344, 1_880, 6_377)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.LATIN,
                        segmentTop = 4_836,
                        segmentBottom = 9_048,
                        sourceImageWidth = 2_248,
                        sourceImageHeight = 16_953
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertTrue(result.events.isEmpty())
    }

    @Test
    fun spatialLedgerKeepsCategoryAsPrefilledReviewCandidateWhenSourceHasNoMerchantDetail() {
        val category = "购物"
        val detail = "11/01 20:56"
        val amount = "-Y5.00"
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = listOf(category, detail, amount).joinToString("\n"),
                    spatialText = listOf(category, detail, amount).joinToString("\n"),
                    lines = listOf(
                        OcrLineBox(category, 200, 1_000, 274, 1_036),
                        OcrLineBox(detail, 186, 1_057, 430, 1_091),
                        OcrLineBox(amount, 1_673, 1_030, 1_880, 1_063)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        segmentTop = 1_591,
                        segmentBottom = 4_191,
                        sourceImageWidth = 1_140,
                        sourceImageHeight = 2_585
                    )
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertTrue(result.events.isEmpty())
        val decision = result.candidateDecisions.single()
        assertEquals(ImageCandidateDecisionStatus.UNRESOLVED, decision.status)
        assertEquals(5.0, decision.candidates.single().event.amount, 0.001)
        assertEquals("购物", decision.candidates.single().event.merchant)
    }

    @Test
    fun paymentSuccessRidePageUsesRideServiceInsteadOfMileageBadgeAsMerchant() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                里程+1
                支付成功
                风韵-特快车1李师傅·苏EBT6755
                10:26上车
                12.93元态调价259元
                全程1公里,5分钟实时单
                10:30下车
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(12.93, event!!.amount, 0.001)
        assertEquals("风韵-特快车", event.merchant)
    }

    @Test
    fun parsesPaymentScreenshotTextIntoExpense() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                微信支付
                支付成功
                商户 美团外卖
                金额 ¥42.80
                时间 2026-07-08 20:49
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(42.80, event!!.amount, 0.001)
        assertEquals("美团外卖", event.merchant)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals(EventType.EXPENSE, event.eventType)
        assertEquals(SourceType.IMAGE, event.sourceType)
        assertEquals(
            LocalDateTime.of(2026, 7, 8, 20, 49).atZone(zone).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun paymentImageKeepsFullOcrAndCreatesOnlyDirectServiceRemark() {
        val rawText = """
            支付宝
            支付成功
            商户 苏州供电公司
            支付金额 ¥18.50
            水电缴费
            账单详情
        """.trimIndent()

        val event = ImageTextExpenseParser.parseRecognizedText(
            text = rawText,
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(rawText, event!!.rawText)
        assertEquals("水电缴费", event.ledgerNote)
    }

    @Test
    fun parsesMembershipScreenshotWithOnlyTime() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                Apple
                ChatGPT Plus
                订阅
                ¥148.00
                20:49
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(148.00, event!!.amount, 0.001)
        assertEquals("ChatGPT Plus", event.merchant)
        assertEquals(L1Category.MEMBERSHIP, event.l1Category)
        assertEquals("ChatGPT", event.l2Category)
        assertEquals(
            LocalDateTime.of(2026, 7, 8, 20, 49).atZone(zone).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun rejectsImageTextWithoutExpenseAmount() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = "付款成功\n商户 美团外卖\n时间 20:49",
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun parsesAmountWithRmbPrefixOnNextLine() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                支付宝
                交易成功
                收款方
                京东
                支付金额
                RMB 2,188.00
                付款时间 2026年7月8日 20:49
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(2188.00, event!!.amount, 0.001)
        assertEquals("京东", event.merchant)
    }

    @Test
    fun parsesAmountWhenYIsRecognizedAsCurrencySymbol() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                支付成功
                Y11,317.12
                商户 虎小男+
                付款时间 2026-03-04 19:26
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(11317.12, event!!.amount, 0.001)
        assertEquals("虎小男+", event.merchant)
    }

    @Test
    fun bankTransactionDetailUsesDebitAmountRatherThanPostTransactionBalance() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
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
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(628.0, event!!.amount, 0.001)
        assertEquals("程支付-去哪儿网", event.merchant)
        assertEquals(
            LocalDateTime.of(2026, 8, 31, 17, 34, 37).atZone(zone).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun rejectsSettingsScreenshotTextEvenWhenItContainsCounts() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                设置
                记录来源
                0 条记录
                来源 9 项
                数据导入导出
                图片已识别文字，但没找到消费金额
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun rejectsOwnAppImportReportEvenWhenOcrContainsAccidentalAmounts() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                设置
                数据导入导出
                批量图片导入完成：识别成功 6 张，失败 5 张，导入/更新 6 条
                识别文字：
                13.193.
                Y21402.15
                导入表格文件
                导入图片
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun rejectsGibberishTextWithAccidentalCurrencyAmount() {
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                13.193.
                I5a。 w员
                I5555555月回
                0F6 只@金@gD
                Y21402.15
                tI8t14 )410010tt
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun doesNotTreatCompactLatin1118AsNovemberEleventhDayTotal() {
        val totals = ImageTextExpenseParser.recognizedLedgerDayTotalsForDiagnostics(
            candidates = listOf(
                OcrTextCandidate(
                    text = "11月18日 支出: ¥46.28",
                    spatialText = "11月18日 支出: ¥46.28",
                    lines = emptyList(),
                    origin = OcrRecognitionEvidence(recognizerKind = OcrRecognizerKind.CHINESE)
                ),
                OcrTextCandidate(
                    text = "11月\n1118 B | t: Y46.28",
                    spatialText = "11月\n1118 B | t: Y46.28",
                    lines = emptyList(),
                    origin = OcrRecognitionEvidence(recognizerKind = OcrRecognizerKind.LATIN)
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(4628L, totals[java.time.LocalDate.of(2025, 11, 18)])
        assertFalse(totals.containsKey(java.time.LocalDate.of(2025, 11, 11)))
    }

}
