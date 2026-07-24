package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotGaodeRideOrderTest {
    @Test
    fun `gaode ride structures require corroborated platform evidence without visible brand text`() {
        val cases = listOf(
            listOf("费用说明", "实时单", "呼叫返程", "再来一单"),
            listOf("支付成功", "实时单", "全程12.5公里", "某师傅·苏A12345")
        )

        cases.forEach { labels ->
            val decision = ScreenshotPlatformEvidenceClassifier.classify(
                labels.map { label -> line(label, PlatformEvidenceArea.ORDER_DETAIL) }
            )

            assertEquals(labels.joinToString(), ScreenshotPlatform.GAODE, decision.platform)
            assertEquals(labels.joinToString(), PlatformDecisionTier.IMPORTANT_COMBINATION, decision.tier)
        }
    }

    @Test
    fun `gaode brand alone cannot decide the platform`() {
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            listOf(line("高德打车", PlatformEvidenceArea.ORDER_HEADER))
        )

        assertEquals(ScreenshotPlatform.OTHER, decision.platform)
        assertEquals(PlatformDecisionTier.OTHER, decision.tier)
    }

    @Test
    fun `no single ride clue can decide that a screenshot is a completed order`() {
        val isolatedClues = listOf(
            "高德打车",
            "支付成功",
            "风韵-经济型 | 陈师傅·苏ED86050",
            "9.44元",
            "全程2.8公里，7分钟",
            "实时单",
            "呼叫返程"
        )

        isolatedClues.forEach { clue ->
            assertTrue(
                clue,
                !ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(clue)
            )
        }
    }

    @Test
    fun `gaode paid ride variants enter the same fast transaction path`() {
        val variants = listOf(
            gaodeRideText(),
            """
                支付成功
                风韵-特快车1李师傅·苏A12345
                12.93元动态调价2.59元
                全程1公里，5分钟实时单
            """.trimIndent(),
            """
                高德打车
                行程已完成
                服务商：曹操出行 舒适型
                车费合计 ¥36.80
                上车时间 09:12
                下车时间 09:47
                行程详情
            """.trimIndent(),
            """
                高德打车
                订单已完成
                T3出行·优享 | 陈师傅·苏A12345
                实付 28.60元
                预约单
                10:20上车
                10:55下车
                费用明细
                再叫一辆
            """.trimIndent(),
            """
                高德打车
                支付完成
                实际支付：18.20元
                行程信息
                18:02出发
                18:19到达
            """.trimIndent()
        )

        variants.forEach { rawText ->
            val analysis = ScreenshotAnalysisEngine.analyze(
                candidates = listOf(candidate(rawText)),
                capturedAt = CAPTURED_AT
            )
            assertTrue(rawText, analysis.decision != ScreenshotAnalysisDecision.IRRELEVANT)
        }
    }

    @Test
    fun `gaode variants resolve their own carrier and paid total`() {
        val cases = listOf(
            Triple(
                """
                    支付成功
                    风韵-特快车1李师傅·苏A12345
                    12.93元动态调价2.59元
                    全程1公里，5分钟实时单
                """.trimIndent(),
                "风韵-特快车",
                12.93
            ),
            Triple(
                """
                    高德打车
                    行程已完成
                    服务商：曹操出行 舒适型
                    车费合计 ¥36.80
                    上车时间 09:12
                    下车时间 09:47
                    行程详情
                """.trimIndent(),
                "曹操出行 舒适型",
                36.80
            ),
            Triple(
                """
                    高德打车
                    订单已完成
                    T3出行·优享 | 陈师傅·苏A12345
                    实付 28.60元
                    预约单
                    10:20上车
                    10:55下车
                    费用明细
                    再叫一辆
                """.trimIndent(),
                "T3出行·优享",
                28.60
            ),
            Triple(
                """
                    高德打车
                    支付完成
                    实际支付：18.20元
                    行程信息
                    18:02出发
                    18:19到达
                """.trimIndent(),
                "高德打车",
                18.20
            )
        )

        cases.forEach { (rawText, merchant, amount) ->
            val event = decide(rawText, CAPTURED_AT).eventDecisions.single().event
            assertEquals(rawText, merchant, event.merchant)
            assertEquals(rawText, amount, event.amount, 0.001)
            assertEquals(rawText, ScreenshotPlatform.GAODE, decide(rawText, CAPTURED_AT).facts?.platform)
        }
    }

    @Test
    fun `ride primary amount beside the carrier survives a damaged discount label`() {
        val rawText = """
            里程+3 |支付成功
            厉害极了!本单节省1.16元
            冲5折大奖
            风韵-经济型|陈师傅·苏ED86050
            9.44元E惠116元1
            14:46上车
            全程2.8公里,7分钟实时单
            14:52下车
            每日先领取任务后打车
            第二单半价
            活动时间:2026年7月18日-2026年7月31日
            呼叫返程
            再来一单
            费用说明
        """.trimIndent()

        val analysis = ScreenshotAnalysisEngine.analyze(
            candidates = listOf(candidate(rawText)),
            capturedAt = CAPTURED_AT
        )
        val event = analysis.orderDecision.eventDecisions.single().event

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, analysis.decision)
        assertEquals("风韵-经济型", event.merchant)
        assertEquals(9.44, event.amount, 0.001)
        assertEquals(L1Category.TRANSPORT, event.l1Category)
    }

    @Test
    fun `gaode ride resolves carrier paid total dropoff time and transport category`() {
        val result = decide(gaodeRideText(), CAPTURED_AT)
        val event = result.eventDecisions.single().event

        assertEquals(ScreenshotDecisionReason.READY, result.reasonCode)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.overallAction)
        assertEquals(ScreenshotPlatform.GAODE, result.facts?.platform)
        assertEquals("示例出行-经济型", event.merchant)
        assertEquals(9.49, event.amount, 0.001)
        assertEquals(SourceType.IMAGE, event.sourceType)
        assertEquals(L1Category.TRANSPORT, event.l1Category)
        assertEquals("打车公交", event.l2Category)
        assertEquals(
            LocalDateTime.of(2026, 7, 24, 13, 50)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun `gaode promo and discount amounts never replace the paid total`() {
        val event = decide(
            gaodeRideText(
                prefix = "包车游最高立减200元\n冲5折大奖\n",
                amountLine = "9.49元 优惠0.91元"
            ),
            CAPTURED_AT
        ).eventDecisions.single().event

        assertEquals(9.49, event.amount, 0.001)
    }

    @Test
    fun `same gaode ride recapture is duplicate but another ride time is distinct`() {
        val previousText = gaodeRideText()
        val previous = HistoricalOrderFacts(
            evidenceId = 301L,
            linkedExpenseId = 13_901L,
            capturedAt = CAPTURED_AT,
            rawText = previousText,
            parsedAmount = 9.49,
            parsedMerchant = "示例出行-经济型",
            analysisSummary = ""
        )

        val duplicate = decide(previousText, CAPTURED_AT + 10 * 60_000L, listOf(previous))
        val distinct = decide(
            gaodeRideText(startTime = "14:10", endTime = "14:14"),
            CAPTURED_AT + 30 * 60_000L,
            listOf(previous)
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, duplicate.eventDecisions.single().ledgerAction)
        assertEquals(301L, duplicate.eventDecisions.single().matchedEvidenceId)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, distinct.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `didi ride and gaode promotion are not treated as gaode orders`() {
        val didi = """
            滴滴出行
            支付成功
            快车 | 某师傅·苏A12345
            实付 23.50元
            全程8.2公里
            19:20上车
            19:45下车
        """.trimIndent()
        val promotion = """
            高德打车
            打车优惠
            最高立减200元
            领取出行券
        """.trimIndent()

        val didiPlatform = ScreenshotPlatformEvidenceClassifier.classify(
            didi.lineSequence().map { line -> line(line, PlatformEvidenceArea.ORDER_DETAIL) }.toList()
        )

        assertEquals(ScreenshotPlatform.DIDI, didiPlatform.platform)
        assertTrue(!ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(didi))
        assertTrue(!ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(promotion))
    }

    private fun decide(
        rawText: String,
        capturedAt: Long,
        history: List<HistoricalOrderFacts> = emptyList()
    ): ScreenshotOrderDecisionResult = ScreenshotOrderDecisionCore.decide(
        ScreenshotOrderDecisionInput(
            capturedAt = capturedAt,
            candidates = listOf(candidate(rawText)),
            historicalOrders = history
        )
    )

    private fun candidate(rawText: String) = OcrTextCandidate(rawText, rawText, emptyList())

    private fun gaodeRideText(
        prefix: String = "",
        amountLine: String = "9.49元优惠0.91元",
        startTime: String = "13:46",
        endTime: String = "13:50"
    ) = """
        $prefix
        支付成功
        示例出行-经济型 | 某师傅·苏A12345
        $amountLine
        全程1.4公里，4分钟 实时单
        $startTime 上车
        $endTime 下车
        费用说明
        呼叫返程
        再来一单
    """.trimIndent()

    private fun line(text: String, area: PlatformEvidenceArea) = PlatformEvidenceLine(text, area)

    private companion object {
        val CAPTURED_AT: Long = LocalDateTime.of(2026, 7, 24, 14, 40)
            .atZone(ZoneId.of("Asia/Shanghai"))
            .toInstant()
            .toEpochMilli()
    }
}
