package com.nanzhufeng.expensecapture.data.importexport

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageImportInstrumentedTest {
    @After
    fun removeDirectlyGeneratedCacheImages() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        listOf("ocr-payment-test.png", "ocr-low-contrast-payment-test.png", "ocr-long-payment-test.png")
            .forEach { File(cache, it).delete() }
    }

    private data class ParsedImageAsset(
        val result: com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult,
        val candidateStats: String
    )

    @Test
    fun generatedPaymentImageRecognizesIntoExpense() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageFile = File(context.cacheDir, "ocr-payment-test.png")
        createPaymentTestImage(imageFile)

        val recognizedText = ImageTextRecognizer.recognizeFromUri(context, Uri.fromFile(imageFile))
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 8, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = recognizedText,
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull("OCR text was: $recognizedText", event)
        assertEquals(42.80, event!!.amount, 0.001)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals(EventType.EXPENSE, event.eventType)
        assertEquals(SourceType.IMAGE, event.sourceType)
    }

    @Test
    fun lowContrastSmallPaymentImageRecognizesIntoExpense() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageFile = File(context.cacheDir, "ocr-low-contrast-payment-test.png")
        createLowContrastSmallPaymentImage(imageFile)

        val recognizedText = ImageTextRecognizer.recognizeFromUri(context, Uri.fromFile(imageFile))
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 8, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = recognizedText,
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull("OCR text was: $recognizedText", event)
        assertEquals(9587.00, event!!.amount, 0.001)
        assertEquals(SourceType.IMAGE, event.sourceType)
    }

    @Test
    fun longPaymentScreenshotRecognizesAmountsAcrossTiles() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageFile = File(context.cacheDir, "ocr-long-payment-test.png")
        createLongPaymentScreenshot(imageFile)

        val recognizedText = ImageTextRecognizer.recognizeFromUri(context, Uri.fromFile(imageFile))

        assert(recognizedText.contains("Y9,587") || recognizedText.contains("9587")) {
            "OCR text was: $recognizedText"
        }
        assert(recognizedText.contains("Y11,317.12") || recognizedText.contains("11317.12")) {
            "OCR text was: $recognizedText"
        }
        assert(recognizedText.contains("42.80")) {
            "OCR text was: $recognizedText"
        }
    }

    @Test
    fun ownAppImportReportTextDoesNotBecomeExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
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
    fun gibberishTextWithAccidentalCurrencyAmountDoesNotBecomeExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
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
    fun parseCandidatesUsesValidReceiptInsteadOfMergedNoise() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y21402.15
                    19:28
                    入
                    ¥21,402.15
                    96条记账
                """.trimIndent(),
                """
                    微信支付
                    支付成功
                    商户 美团外卖
                    金额 42.80元
                    时间 2026-07-08 20:49
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(result.event)
        assertEquals(42.80, result.event!!.amount, 0.001)
        assertEquals("美团外卖", result.event.merchant)
        assert(!result.event.rawText.contains("Y21402.15"))
    }

    @Test
    fun parseCandidatesExplainsAmountWithoutExpenseContext() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y21402.15
                    :
                    Y21402:15
                    19:28
                    入
                    ¥21,402.15
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals("识别到金额，但缺少可确认的单条消费明细，未导入", result.message)
        assert(!result.recognizedTextPreview.contains("Y21402:15"))
    }

    @Test
    fun repeatedAmountAcrossOcrCandidatesDoesNotBecomeExpenseWithoutMerchant() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y53,215.00
                    入
                    一
                    DE
                """.trimIndent(),
                """
                    ¥53,215.00
                    rerlot
                    @白0
                """.trimIndent(),
                """
                    53215.00
                    !
                    EE
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun ledgerDetailAmountListParsesEachNegativeAmountInsteadOfSummary() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y26,231.34
                    01/31 15:29 | 交通 | 上海地铁
                    01/31 14:58 | 正餐 | 兰州拉面
                    01/31 14:55 | 家居 | 清洁剂
                    01/31 12:02 | 购物 | 抽纸
                    -¥14.00
                    -Y92.54
                    -Y35.00
                    -Y40.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(4, result.events.size)
        assertEquals(listOf(14.00, 92.54, 35.00, 40.00), result.events.map { it.amount })
        assert(result.events.none { it.amount == 26231.34 })
        assertEquals("上海地铁", result.events.first().merchant)
        assertEquals(L1Category.TRANSPORT, result.events.first().l1Category)
        assertEquals(
            LocalDateTime.of(2026, 1, 31, 15, 29).atZone(zone).toInstant().toEpochMilli(),
            result.events.first().timestamp
        )
    }

    @Test
    fun ledgerDetailParsingSuppressesDamagedLatinMerchantNames() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    03/08 17:59 | ERREN O | -¥139.57
                    03/08 17:38 | BtItiV EU | -Y101.62
                    03/08 14:36 | ${'$'}EARS | -Y191.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(0, result.events.size)
        assertNull(result.event)
    }

    @Test
    fun ledgerDetailParsingKeepsReadableChineseMerchantAndPrioritizesMerchantCategory() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11/17 10:53|滴滴打车服务 | 正餐 | -Y19.61
                    11/17 21:47|XUMA25F/W卫衣 | 交通 | -¥299.00
                    11/17 21:53|针织衫羊毛混纺外套 | 缴费 | -¥1,012.34
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(3, result.events.size)
        val eventsByMerchant = result.events.associateBy { it.merchant }
        assertEquals(L1Category.TRANSPORT, eventsByMerchant.getValue("滴滴打车服务").l1Category)
        assertEquals(L1Category.SHOPPING, eventsByMerchant.getValue("XUMA25F/W卫衣").l1Category)
        assertEquals(L1Category.SHOPPING, eventsByMerchant.getValue("针织衫羊毛混纺外套").l1Category)
    }

    @Test
    fun ledgerDetailParsingMergesReadableRowsFromBetterOcrCandidate() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    04/08 13:57 | B | -¥28.88
                    04/08 13:57 | tF | -¥7.90
                    04/08 13:57 | % | -¥13.12
                """.trimIndent(),
                """
                    04/08 13:57 | 1公牛插座 | 家居 | -¥28.88
                    04/08 13:57 | 妙馨思播排贴片 | 家居 | -¥7.90
                    04/08 13:57 | 国际电工插排 | 家居 | -¥13.12
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(3, result.events.size)
        assertEquals(setOf("公牛插座", "妙馨思播排贴片", "国际电工插排"), result.events.map { it.merchant }.toSet())
        assertEquals(listOf("日用百货", "日用百货", "日用百货"), result.events.map { it.l2Category })
        assert(result.events.none { it.merchant == "图片识别消费" })
    }

    @Test
    fun ledgerDetailParsingRejectsNumericOnlyMerchant() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    12/19 11:07 | 485 | -Y20.97
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun ledgerDetailParsingKeepsHistoricalProcessingRowsWithAmount() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11/17 11:16 | 自动记 | 缴费机构处理中 | -Y99.07
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(1, result.events.size)
        assertEquals(99.07, result.events.single().amount, 0.001)
        assertEquals("缴费机构", result.events.single().merchant)
        assert(result.events.single().l2Category != "其他消费")
    }

    @Test
    fun ledgerDetailParsingNormalizesKnownLatinOcrMerchants() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    05/11 09:00 | APPstoreRLGk | -Y1.88
                    05/09 09:23 | ultramobilepaygošEiİ | -Y43.97
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.merchant}:${it.amount}" },
            2,
            result.events.size
        )
        assertEquals(listOf("App Store", "Ultra Mobile PayGo"), result.events.map { it.merchant })
        assertEquals(listOf("其他会员", "手机话费"), result.events.map { it.l2Category })
    }

    @Test
    fun ledgerDetailParsingCleansChineseOcrMerchantNoise() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    02/28 09:20 | 周｜月｜年 | -Y26.59
                    02/28 09:20 | 网约车服务 | -Y39.87
                    02/23 12:00 | 43,121.00 | -Y50.00
                    02/08 12:00 | 长58.90 | -Y67.36
                    04/30 16:17 | 周｜月｜年 | -Y32.80
                    12/25 21:57 | 自动记则一 数费机构 | -Y50.00
                    12/11 17:09 | 惠鑫万家购物 中心 | -Y31.88
                    12/21 17:54 | 一惠鑫万家购物中心 | -Y37.50
                    12/18 20:42 | 酒滴快车服务 | -Y21.91
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )
        val eventsByAmount = result.events.associateBy { it.amount }

        assertEquals(
            result.events.joinToString { "${it.amount}:${it.merchant}" },
            5,
            result.events.size
        )
        assertFalse(result.events.any { it.merchant.contains("周") || it.merchant.contains("月") || it.merchant.contains("年") })
        assertEquals("网约车服务", eventsByAmount.getValue(39.87).merchant)
        assertEquals("缴费机构", eventsByAmount.getValue(50.00).merchant)
        assertEquals("惠鑫万家购物中心", eventsByAmount.getValue(31.88).merchant)
        assertEquals("惠鑫万家购物中心", eventsByAmount.getValue(37.50).merchant)
        assertEquals("滴滴快车服务", eventsByAmount.getValue(21.91).merchant)
    }

    @Test
    fun looseLedgerRowsUseDominantMonthWhenDayHeaderDropsLeadingDigit() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11月
                    1月30日 | 支出: ¥454.00 | 收入: ¥0.00
                    公益
                    香港大火香港红十字会捐款
                    01:50
                    -¥454.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(1, result.events.size)
        val date = Instant.ofEpochMilli(result.events.single().timestamp).atZone(zone).toLocalDate()
        assertEquals(2025, date.year)
        assertEquals(11, date.monthValue)
        assertEquals(30, date.dayOfMonth)
    }

    @Test
    fun compactLedgerRowsUseDominantMonthWhenSlashDateDropsLeadingDigit() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11月
                    1/30 01:50 | 香港大火香港红十字会捐款 | -¥454.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(1, result.events.size)
        val date = Instant.ofEpochMilli(result.events.single().timestamp).atZone(zone).toLocalDate()
        assertEquals(2025, date.year)
        assertEquals(11, date.monthValue)
        assertEquals(30, date.dayOfMonth)
    }

    @Test
    fun compactLedgerRowsNormalizeOcrLetterOToDigitZeroBeforeDisplay() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    1月
                    2026 · 150条记账
                    O1/31 15:29 | 自动记账 | 苏州长申商贸有限公司 | 购物 | -Y14.00
                    O1/31 14:55 | 自动记账 | 台铃电动车 | 交通 | -Y35.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.amount}:${it.merchant}:${it.rawText}" },
            2,
            result.events.size
        )
        assertEquals(listOf("苏州长申商贸有限公司", "台铃电动车"), result.events.map { it.merchant })
        result.events.forEach { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            assertEquals(2026, dateTime.year)
            assertEquals(1, dateTime.monthValue)
            assertEquals(31, dateTime.dayOfMonth)
            assertFalse("merchant should not expose OCR letter O: ${event.merchant}", event.merchant.contains("O1/31"))
            assertFalse("rawText should not expose OCR letter O: ${event.rawText}", event.rawText.contains("O1/31"))
        }
    }

    @Test
    fun ledgerNumericOcrStandardizationKeepsNormalDigitZeroInOutput() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    5月
                    2O26 · 54条记账
                    O5/2O 14:41 | 火车票 | -Y195.OO
                    05/2O 13:12 | 双枪碳化抑菌筷 | -Y35.77
                    O5/20 12:22 | 红烧基围虾,米饭 | 正餐 | -Y28.OO
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        val parsedSummary = result.events.toDebugSummary(zone)
        assertEquals(parsedSummary, 3, result.events.size)
        assertEquals(listOf(28.00, 35.77, 195.00), result.events.map { it.amount }.sorted())
        result.events.forEach { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            assertEquals(2026, dateTime.year)
            assertEquals(5, dateTime.monthValue)
            assertEquals(20, dateTime.dayOfMonth)
            assertFalse("merchant should not expose OCR O date: ${event.merchant}", event.merchant.contains("O5"))
            assertFalse("rawText should not expose OCR O date: ${event.rawText}", event.rawText.contains("O5"))
            assertFalse("rawText should not expose OCR O cents: ${event.rawText}", event.rawText.contains(".OO"))
        }
    }

    @Test
    fun imageLedgerClassifiesRideHailingServiceAsTransport() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                "02/28 12:56 | 缃戠害杞︽湇鍔? | -Y34.27"
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(1, result.events.size)
        assertEquals(L1Category.TRANSPORT, result.events.single().l1Category)
        assertEquals("打车公交", result.events.single().l2Category)
    }

    @Test
    fun looseLedgerAmountOnlyCategoryNoiseDoesNotBecomeRemark() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11鏈?3鏃?
                    澶?
                    -Y35.00
                    瀛搁
                    -Y24.56
                    璐墿
                    -Y539.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.amount}:${it.merchant}" },
            0,
            result.events.size
        )
    }

    @Test
    fun spatialLedgerOcrLinesParseRowsWhenColumnsAreSplit() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(
            listOf(
                OcrLineBox("05/11 09:00", 18, 12, 150, 42),
                OcrLineBox("App Store", 190, 11, 330, 43),
                OcrLineBox("-Y1.88", 760, 10, 850, 44),
                OcrLineBox("05/09 09:23", 18, 70, 150, 100),
                OcrLineBox("Ultra Mobile PayGo", 190, 68, 450, 102),
                OcrLineBox("-Y43.97", 740, 69, 850, 103)
            )
        )
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(spatialText),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.merchant}:${it.amount}" },
            2,
            result.events.size
        )
        assertEquals(listOf("App Store", "Ultra Mobile PayGo"), result.events.map { it.merchant })
        assertEquals(listOf(1.88, 43.97), result.events.map { it.amount })
    }

    @Test
    fun looseLedgerBlockParsesRowsWhenOcrSplitsDateMerchantCategoryAndAmount() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11月
                    2025 · 13条流水
                    17日 周一
                    滴滴出租车服务
                    交通
                    -Y20.97
                    电波条纹毛衣
                    缴费
                    -Y329.00
                    针织衫羊毛混纺外套
                    缴费
                    -¥1,012.34
                    16日 周日
                    鸭喜香轻柠茶,红柚果粒,白柚果粒
                    -Y43.80
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(4, result.events.size)
        assertEquals(
            listOf("滴滴出租车服务", "电波条纹毛衣", "针织衫羊毛混纺外套", "鸭喜香轻柠茶,红柚果粒,白柚果粒"),
            result.events.map { it.merchant }
        )
        assertEquals(listOf(20.97, 329.00, 1012.34, 43.80), result.events.map { it.amount })
        assertEquals(
            LocalDateTime.of(2025, 11, 17, 12, 0).atZone(zone).toInstant().toEpochMilli(),
            result.events.first().timestamp
        )
    }

    @Test
    fun looseLedgerBlockKeepsDifferentMerchantsWithSameDateAndAmount() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    4月
                    2026 · 68条流水
                    8日 周三
                    妙馨思播排贴片
                    家居家电
                    -¥7.90
                    国际电工插排
                    家居家电
                    -¥7.90
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(2, result.events.size)
        assertEquals(setOf("妙馨思播排贴片", "国际电工插排"), result.events.map { it.merchant }.toSet())
        assertEquals(listOf(7.90, 7.90), result.events.map { it.amount })
    }

    @Test
    fun imageLedgerImportNormalizesFutureYearsAndKeepsRowsSeparated() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    2054 · 7条流水
                    12月
                    23日 周三
                    21:17
                    白卤肥肠,农家小酥肉
                    服饰
                    -Y859.00
                    20:55
                    双门襟防风鹅绒服
                    -Y17.40
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.merchant}:${it.amount}" },
            2,
            result.events.size
        )
        assertEquals("白卤肥肠,农家小酥肉", result.events[0].merchant)
        assertEquals("双门襟防风鹅绒服", result.events[1].merchant)
        assertEquals(
            LocalDateTime.of(2025, 12, 23, 21, 17).atZone(zone).toInstant().toEpochMilli(),
            result.events[0].timestamp
        )
        assertEquals(
            LocalDateTime.of(2025, 12, 23, 20, 55).atZone(zone).toInstant().toEpochMilli(),
            result.events[1].timestamp
        )
        result.events.forEach { event ->
            assert(!event.rawText.contains("12/23"))
            assert(!event.rawText.contains("12月"))
            assert(!event.rawText.contains("21:17"))
            assert(!event.rawText.contains("20:55"))
            assert(!event.rawText.contains("Y859.00"))
            assert(!event.rawText.contains("Y17.40"))
        }
        assert(!result.events[0].rawText.contains("双门襟防风鹅绒服"))
        assert(!result.events[1].rawText.contains("白卤肥肠"))
        assertEquals(L1Category.FOOD, result.events[0].l1Category)
        assertEquals("正餐", result.events[0].l2Category)
        assertEquals(L1Category.SHOPPING, result.events[1].l1Category)
        assertEquals("衣物鞋包", result.events[1].l2Category)
    }

    @Test
    fun spatialLedgerCandidateBindsRightAmountsToNearbyDetails() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val candidate = OcrTextCandidate(
            text = "",
            spatialText = "",
            lines = listOf(
                OcrLineBox("12月3日", 40, 10, 150, 42),
                OcrLineBox("购物", 80, 76, 150, 108),
                OcrLineBox("12/03 18:37 自动记账 | 男士保暖裤", 180, 78, 650, 110),
                OcrLineBox("-Y102.52", 760, 77, 880, 110),
                OcrLineBox("学习", 80, 142, 150, 174),
                OcrLineBox("12/03 18:37 自动记账 | 《动物农场》", 180, 144, 650, 176),
                OcrLineBox("-Y16.72", 770, 143, 880, 176)
            )
        )

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(candidate),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(2, result.events.size)
        val warmPants = result.events.first { it.merchant == "男士保暖裤" }
        assertEquals(102.52, warmPants.amount, 0.01)
        assertEquals(L1Category.SHOPPING, warmPants.l1Category)
        val animalFarm = result.events.first { it.merchant == "《动物农场》" }
        assertEquals(16.72, animalFarm.amount, 0.01)
        assertEquals(L1Category.LEARNING, animalFarm.l1Category)
        result.events.forEach { event ->
            assertFalse(event.rawText.contains("12/03"))
            assertFalse(event.rawText.contains("Y"))
            assertFalse(event.rawText.contains("购物"))
            assertFalse(event.rawText.contains("学习"))
        }
    }

    @Test
    fun spatialLedgerCandidateKeepsAmountFirstChineseMerchantWithPunctuation() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val candidate = OcrTextCandidate(
            text = "",
            spatialText = "",
            lines = listOf(
                OcrLineBox("12月4日", 40, 10, 150, 42),
                OcrLineBox("公益", 80, 76, 150, 108),
                OcrLineBox("-Y300.00", 760, 76, 880, 108),
                OcrLineBox("12/04 08:26|韩红爱心「月捐人」计划,帮帮公益", 180, 78, 720, 110),
                OcrLineBox("购物", 80, 142, 150, 174),
                OcrLineBox("-Y80.64", 760, 142, 880, 174),
                OcrLineBox("12/06 19:49|自动记账|惠鑫万家购物中心", 180, 144, 720, 176)
            )
        )

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(candidate),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 2, result.events.size)
        assertEquals("惠鑫万家购物中心", result.events[0].merchant)
        assertEquals(80.64, result.events[0].amount, 0.01)
        assertEquals("韩红爱心「月捐人」计划,帮帮公益", result.events[1].merchant)
        assertEquals(300.00, result.events[1].amount, 0.01)
    }

    @Test
    fun realDecemberLongScreenshotParsesIndependentRowsInOriginalMonth() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val parsed = parseImageAsset("Screenshot_2026-05-20-19-31-23-31.jpg", zone)
        val result = parsed.result

        val parsedSummary = result.events.joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }
        assertEquals(
            "Expected every visible December row from the lower source screenshot:\n${parsed.candidateStats}\n$parsedSummary",
            44,
            result.events.size
        )
        assertEquals(
            "Expected visible December total from lower source screenshot:\n${parsed.candidateStats}\n$parsedSummary",
            3620.49,
            result.events.sumOf { it.amount },
            0.01
        )
        assertCleanDecemberLedgerRows(result, zone)
    }

    @Test
    fun realDecemberSplitScreenshotsAddUpToOriginalMonthTotal() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val upper = parseImageAsset("IMG_20260520_193031.jpg", zone)
        val lower = parseImageAsset("Screenshot_2026-05-20-19-31-23-31.jpg", zone)
        val events = (upper.result.events + lower.result.events).distinctBy {
            listOf(
                it.timestamp / 60_000L,
                "%.2f".format(it.amount),
                it.normalizedMerchant
            ).joinToString(":")
        }
        val parsedSummary = events.joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }

        assertEquals(
            "Expected every December row across the two source screenshots:\nupper:\n${upper.candidateStats}\nlower:\n${lower.candidateStats}\n$parsedSummary",
            96,
            events.size
        )
        assertEquals(
            "Expected December total across the two source screenshots:\nupper:\n${upper.candidateStats}\nlower:\n${lower.candidateStats}\n$parsedSummary",
            21402.15,
            events.sumOf { it.amount },
            0.01
        )
        assert(events.all {
            val date = Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
            date.year == 2025 && date.monthValue == 12
        }) {
            "Expected only 2025-12 dates, got $parsedSummary"
        }
    }

    @Test
    fun realDecemberCameraSampleParsesIndependentRowsInOriginalMonth() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val parsed = parseImageAsset("IMG_20260520_193031.jpg", zone)
        val result = parsed.result
        val parsedSummary = result.events.joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }

        assertEquals(
            "Expected every visible December row from the upper source screenshot:\n${parsed.candidateStats}\n$parsedSummary",
            52,
            result.events.size
        )
        assertEquals(
            "Expected visible December total from upper source screenshot:\n${parsed.candidateStats}\n$parsedSummary",
            17781.66,
            result.events.sumOf { it.amount },
            0.01
        )
        assert(result.events.size >= 8) {
            "Expected independent rows from camera sample, got ${result.events.size}. Preview was: ${result.recognizedTextPreview}"
        }
        assertCleanDecemberLedgerRows(result, zone)
    }

    @Test
    fun realNovemberLongScreenshotParsesVisibleRowsOnly() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val parsed = parseImageAsset("Screenshot_2026-05-20-19-26-41-63.jpg", zone)
        val result = parsed.result
        val parsedSummary = result.events.joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }

        assertTrue(
            "Expected most visible November rows from the partial source screenshot:\n${parsed.candidateStats}\n$parsedSummary",
            result.events.size >= 75
        )
        assertTrue(
            "Partial source screenshot must not be treated as the complete monthly total:\n${parsed.candidateStats}\n$parsedSummary",
            result.events.sumOf { it.amount } < 8263.66
        )
        assert(result.events.all {
            val date = Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
            date.year == 2025 && date.monthValue == 11
        }) {
            "Expected only 2025-11 dates, got $parsedSummary"
        }
        assert(result.events.none { it.merchant == "图片识别消费" }) {
            "Should keep original row details, got ${result.events.map { it.merchant }}"
        }
        assertFalse(
            "Pure category OCR noise must not become remarks:\n$parsedSummary",
            result.events.any { event ->
                event.merchant.contains("瀛搁") ||
                    event.merchant.contains("姝ｉ兘") ||
                    event.merchant.contains("瑕侀")
            }
        )
    }

    @Test
    fun realNovemberLongScreenshotOcrProducesReadableTileLines() = runBlocking {
        val candidates = recognizeImageAsset("Screenshot_2026-05-20-19-26-41-63.jpg")
        val recognizedLineCount = candidates.sumOf { candidate ->
            candidate.lines.count { line ->
                line.text.any { it in '\u4E00'..'\u9FFF' } ||
                    Regex("""\d{1,2}/\d{1,2}""").containsMatchIn(line.text) ||
                    Regex("""[-–—]?\s*[¥￥Y]\s*\d""").containsMatchIn(line.text)
            }
        }
        val preview = candidates.flatMap { it.lines }.take(40).joinToString("\n") { it.text }

        assertTrue(
            "Expected long screenshot OCR to produce readable tile lines, got $recognizedLineCount\n$preview",
            recognizedLineCount >= 80
        )
    }

    @Test
    fun actualMonthScreenshotsParseVisibleRowsWithCleanMonthsAndRemarks() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val samples = listOf(
            Triple("actual_2026_01_top.png", 1, 12),
            Triple("actual_2026_01_mid.png", 1, 12),
            Triple("actual_2026_02_visible.png", 2, 8),
            Triple("actual_2026_03_visible.png", 3, 9),
            Triple("actual_2026_04_visible.png", 4, 8),
            Triple("actual_2026_05_visible.png", 5, 4)
        )

        samples.forEach { (assetName, expectedMonth, minimumRows) ->
            val parsed = parseImageAsset(assetName, zone)
            val summary = parsed.result.events.joinToString("\n") { event ->
                val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
                "$dateTime ${event.amount} ${event.merchant}"
            }

            assertTrue(
                "Expected enough visible rows from $assetName:\n${parsed.candidateStats}\n$summary",
                parsed.result.events.size >= minimumRows
            )
            assertTrue(
                "Expected $assetName to stay in 2026-$expectedMonth:\n${parsed.candidateStats}\n$summary",
                parsed.result.events.all { event ->
                    val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
                    date.year == 2026 && date.monthValue == expectedMonth
                }
            )
            assertFalse(
                "Remarks from $assetName should not be navigation or generic OCR noise:\n$summary",
                parsed.result.events.any { event ->
                    event.merchant == "图片识别消费" ||
                        event.merchant.contains("鍛") ||
                        event.merchant.contains("鏈") ||
                        event.merchant.contains("骞") ||
                        event.merchant.contains("鏉¤璐")
                }
            )
        }
    }

    @Test
    fun actualMonthScreenshotsKeepExactVisibleDayAmounts() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")

        val january = parseImageAsset("actual_2026_01_top.png", zone)
        val januaryAmounts = january.result.events.amountsByDate(zone)
        assertEquals(
            "January visible rows should keep the exact 01/31 day total:\n${january.candidateStats}\n${january.result.events.toDebugSummary(zone)}",
            listOf(14.00, 35.00, 35.00, 35.76, 40.00, 92.54),
            januaryAmounts.getValue("2026-01-31").sorted()
        )
        assertEquals(
            "January visible rows should keep the exact 01/30 day total:\n${january.candidateStats}\n${january.result.events.toDebugSummary(zone)}",
            listOf(7.00, 19.00, 20.00, 26.00, 30.00, 35.60, 640.00),
            januaryAmounts.getValue("2026-01-30").sorted()
        )

        val januaryMid = parseImageAsset("actual_2026_01_mid.png", zone)
        val januaryMidAmounts = januaryMid.result.events.amountsByDate(zone)
        assertEquals(
            "January mid screenshot should keep the exact 01/17 day total:\n${januaryMid.candidateStats}\n${januaryMid.result.events.toDebugSummary(zone)}",
            listOf(7.00, 15.00, 22.00, 32.90, 75.00),
            januaryMidAmounts.getValue("2026-01-17").sorted()
        )
        assertEquals(
            "January mid screenshot should keep the exact 01/16 visible day total:\n${januaryMid.candidateStats}\n${januaryMid.result.events.toDebugSummary(zone)}",
            listOf(15.00, 20.31, 73.30, 252.00, 258.62, 593.00, 627.00),
            januaryMidAmounts.getValue("2026-01-16").sorted()
        )

        val may = parseImageAsset("actual_2026_05_visible.png", zone)
        val mayAmounts = may.result.events.amountsByDate(zone)
        assertEquals(
            "May visible rows should keep the exact 05/20 day total:\n${may.candidateStats}\n${may.result.events.toDebugSummary(zone)}",
            listOf(21.50, 28.00, 35.77, 195.00),
            mayAmounts.getValue("2026-05-20").sorted()
        )
        assertEquals(
            "May visible rows should keep the exact 05/18 day total:\n${may.candidateStats}\n${may.result.events.toDebugSummary(zone)}",
            listOf(43.80),
            mayAmounts.getValue("2026-05-18")
        )
        assertEquals(
            "May visible rows should keep the exact 05/17 day total:\n${may.candidateStats}\n${may.result.events.toDebugSummary(zone)}",
            listOf(177.00),
            mayAmounts.getValue("2026-05-17")
        )
        val maySummary = may.result.events.toCategoryDebugSummary(zone)
        val trainTicket = may.result.events.firstOrNull { it.amount == 195.00 && it.merchant.contains("火车") }
            ?: error("Missing May train ticket:\n$maySummary")
        val chopsticks = may.result.events.firstOrNull { it.amount == 35.77 }
            ?: error("Missing May chopsticks row:\n$maySummary")
        val meal = may.result.events.firstOrNull { it.amount == 28.00 }
            ?: error("Missing May meal row:\n$maySummary")
        val trainSeat = may.result.events.firstOrNull { it.amount == 177.00 }
            ?: error("Missing May train seat row:\n$maySummary")
        assertEquals(maySummary, L1Category.TRANSPORT, trainTicket.l1Category)
        assertEquals(maySummary, "地铁高铁", trainTicket.l2Category)
        assertEquals(maySummary, L1Category.SHOPPING, chopsticks.l1Category)
        assertEquals(maySummary, "日用百货", chopsticks.l2Category)
        assertEquals(maySummary, "双枪碳化抑菌筷", chopsticks.merchant)
        assertEquals(maySummary, "双枪碳化抑菌筷", chopsticks.rawText)
        assertEquals(maySummary, L1Category.FOOD, meal.l1Category)
        assertEquals(maySummary, "正餐", meal.l2Category)
        assertEquals(maySummary, L1Category.TRANSPORT, trainSeat.l1Category)
        assertEquals(maySummary, "地铁高铁", trainSeat.l2Category)

        val february = parseImageAsset("actual_2026_02_visible.png", zone)
        val februaryAmounts = february.result.events.amountsByDate(zone)
        assertEquals(
            "February visible rows should keep the exact 02/28 day total:\n${february.candidateStats}\n${february.result.events.toDebugSummary(zone)}",
            listOf(0.01, 26.59, 34.27, 34.44, 39.87, 40.00),
            februaryAmounts.getValue("2026-02-28").sorted()
        )

        val march = parseImageAsset("actual_2026_03_visible.png", zone)
        val marchAmounts = march.result.events.amountsByDate(zone)
        mapOf(
            "2026-03-31" to listOf(60.00),
            "2026-03-30" to listOf(53.00),
            "2026-03-28" to listOf(68.00, 2520.00),
            "2026-03-27" to listOf(4.90, 14.00, 46.50),
            "2026-03-26" to listOf(27.00),
            "2026-03-25" to listOf(10.00, 2497.30)
        ).forEach { (date, amounts) ->
            assertEquals(
                "March visible rows should keep the exact $date day total:\n${march.candidateStats}\n${march.result.events.toDebugSummary(zone)}",
                amounts.sorted(),
                marchAmounts.getValue(date).sorted()
            )
        }

        val april = parseImageAsset("actual_2026_04_visible.png", zone)
        val aprilAmounts = april.result.events.amountsByDate(zone)
        mapOf(
            "2026-04-30" to listOf(13.50, 22.48, 32.80),
            "2026-04-29" to listOf(27.00, 82.34),
            "2026-04-28" to listOf(28.87, 49.60),
            "2026-04-27" to listOf(31.78),
            "2026-04-26" to listOf(43.70),
            "2026-04-25" to listOf(41.30)
        ).forEach { (date, amounts) ->
            assertEquals(
                "April visible rows should keep the exact $date day total:\n${april.candidateStats}\n${april.result.events.toDebugSummary(zone)}",
                amounts.sorted(),
                aprilAmounts.getValue(date).sorted()
            )
        }

        (january.result.events + januaryMid.result.events + may.result.events + february.result.events + march.result.events + april.result.events).forEach { event ->
            assertFalse("merchant should not keep category hint: ${event.merchant}", event.merchant.hasCategoryHintNoise())
            assertFalse("rawText should not keep category hint: ${event.rawText}", event.rawText.hasCategoryHintNoise())
        }
    }

    @Test
    fun textCandidateCollectionKeepsSuccessfulPassWhenAnotherPassFails() = runBlocking {
        val result = ImageTextRecognizer.collectTextCandidatesSafely(
            inputs = listOf("original", "enhanced"),
            firstRecognizer = { input ->
                if (input == "original") error("Conversion failed")
                listOf("App Store ¥1.88")
            },
            secondRecognizer = { input ->
                if (input == "enhanced") listOf("Ultra Mobile PayGo ¥43.97") else emptyList()
            }
        )

        assertEquals(listOf("App Store ¥1.88", "Ultra Mobile PayGo ¥43.97"), result)
    }

    @Test
    fun ledgerDetailParsingClassifiesMealItemNamesAsFood() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    11/16 17:17 | 老醋三样、炭烤鸡皮、尖椒包香肠 | 正餐 | -Y18.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(1, result.events.size)
        assertEquals(L1Category.FOOD, result.events.first().l1Category)
        assertEquals("正餐", result.events.first().l2Category)
    }

    @Test
    fun ledgerHistorySummaryWithAmountTimeAndCountDoesNotBecomeExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y21,402.15
                    :
                    Y21,402:15
                    |5@只@妇
                    19:28
                    个
                    ¥21,402.15
                    96条记账
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun ledgerHistoryOcrTextDoesNotImportWhenMerchantIsDamaged() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    Y21,402.15
                    :
                    Y21,402:15
                    |5@只@妇
                    19:28
                    个
                    ¥21,402.15
                    96条记账
                    12月1日
                    日用
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun ledgerHistorySplitAcrossOcrCandidatesDoesNotImportWithoutMerchant() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                "Y16,548.00",
                "19:28\n个\n¥16,548.00\n96条记账",
                "12月1日\n日用"
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun realReceiptLikeOcrTextWithSpacedAmountParsesIntoExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                微信支付
                支付详情
                - ¥ 42 . 80
                当前状态 支付成功
                收款方
                美团外卖
                支付时间 2026年7月8日 20:49
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNotNull(event)
        assertEquals(42.80, event!!.amount, 0.001)
        assertEquals("美团外卖", event.merchant)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals(SourceType.IMAGE, event.sourceType)
        assertEquals(
            LocalDateTime.of(2026, 7, 8, 20, 49).atZone(zone).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun receiptTextWithRmbPrefixOnNextLineParsesIntoExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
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
        assertEquals(SourceType.IMAGE, event.sourceType)
    }

    @Test
    fun ledgerSummaryWithYRecognizedCurrencyDoesNotBecomeExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                19:36
                Y11,317.12
                3月4日
                购物
                (
                03/04 19:26虎小男+
                购物
                正常
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun compactLedgerRowWithoutReadableMerchantDoesNotImport() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    12/19 10:41 | -Y12,000.00
                    12/17 21:28 | -Y923.00
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(result.event)
        assertEquals(0, result.events.size)
    }

    @Test
    fun ledgerDayTotalDropsDuplicateCandidateRows() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("12月19日 | 支出: ¥12,097.07 |收入: ¥0.00", 40, 10, 760, 42),
            OcrLineBox("交通", 80, 76, 150, 108),
            OcrLineBox("12/19 20:45|滴滴出行服务", 180, 78, 650, 110),
            OcrLineBox("-Y21.30", 760, 77, 880, 110),
            OcrLineBox("购物", 80, 142, 150, 174),
            OcrLineBox("12/19 20:43|自动记账|惠鑫万家购物中心", 180, 144, 720, 176),
            OcrLineBox("-Y54.80", 760, 143, 880, 176),
            OcrLineBox("交通", 80, 208, 150, 240),
            OcrLineBox("12/19 11:07|滴滴出租车服务", 180, 210, 650, 242),
            OcrLineBox("-Y20.97", 760, 209, 880, 242),
            OcrLineBox("交通", 80, 274, 150, 306),
            OcrLineBox("12/19 11:07|滴滴出租车服务", 180, 276, 650, 308),
            OcrLineBox("-Y54.80", 760, 275, 880, 308),
            OcrLineBox("住房", 80, 340, 150, 372),
            OcrLineBox("12/19 10:41|苏州房东", 180, 342, 650, 374),
            OcrLineBox("-Y12,000.00", 720, 341, 880, 374)
        )
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(
                OcrTextCandidate(
                    text = "",
                    spatialText = "",
                    lines = lines
                ),
                OcrTextCandidate(
                    text = "12月19日 | 支出: ¥12,09707 |收入: ¥0.00",
                    spatialText = "",
                    lines = emptyList()
                ),
                OcrTextCandidate(
                    text = "12月19日 支出 ¥12,09707 收入 ¥0.00",
                    spatialText = "",
                    lines = emptyList()
                )
            ),
            importedAt = importedAt,
            zoneId = zone
        )
        val parsedSummary = result.events.joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }

        assertEquals(parsedSummary, 4, result.events.size)
        assertEquals(parsedSummary, 12097.07, result.events.sumOf { it.amount }, 0.01)
        assertEquals(
            listOf(21.30, 54.80, 20.97, 12000.00),
            result.events
                .sortedByDescending { it.timestamp }
            .map { it.amount }
        )
    }

    @Test
    fun spatialLedgerKeepsAutomaticRowsWithOnlyCommunicationOrOtherCategory() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("1月18日 | 支出: ¥339.37 |收入: ¥0.00", 20, 10, 860, 42),
            OcrLineBox("通讯", 170, 54, 250, 74),
            OcrLineBox("01/18 01:10|自动记账", 170, 82, 620, 112),
            OcrLineBox("-Y96.00", 760, 81, 880, 113),
            OcrLineBox("其他", 170, 126, 250, 146),
            OcrLineBox("01/18 00:50|自动记账", 170, 154, 620, 184),
            OcrLineBox("-Y7.00", 760, 153, 880, 185),
            OcrLineBox("缴费", 170, 198, 250, 218),
            OcrLineBox("01/18 00:40", 170, 226, 620, 256),
            OcrLineBox("-Y236.37", 760, 225, 880, 257)
        )

        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(lines)
        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(OcrTextCandidate(text = spatialText, spatialText = spatialText, lines = lines)),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 3, result.events.size)
        assertEquals(listOf(96.0, 7.0, 236.37), result.events.map { it.amount })
        assertEquals(listOf("通信缴费", "其他消费", "缴费机构"), result.events.map { it.merchant })
    }

    @Test
    fun spatialLedgerKeepsCategoryOnlyHomeAndTransportRows() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("1月24日 | 支出: ¥82.87 |收入: ¥0.00", 20, 10, 860, 42),
            OcrLineBox("家居", 170, 54, 250, 74),
            OcrLineBox("01/24 21:11", 170, 82, 620, 112),
            OcrLineBox("-Y35.72", 760, 81, 880, 113),
            OcrLineBox("交通", 170, 126, 250, 146),
            OcrLineBox("01/24 11:15", 170, 154, 620, 184),
            OcrLineBox("-Y47.15", 760, 153, 880, 185)
        )
        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(lines)

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(OcrTextCandidate(text = spatialText, spatialText = spatialText, lines = lines)),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 2, result.events.size)
        assertEquals(listOf(35.72, 47.15), result.events.map { it.amount })
        assertEquals(listOf("家居用品", "出租车行程"), result.events.map { it.merchant })
    }

    @Test
    fun spatialLedgerKeepsExplicitZeroAmountDetailRow() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("4月6日 | 支出: ¥0.00 |收入: ¥0.00", 20, 10, 860, 42),
            OcrLineBox("家居", 170, 54, 250, 74),
            OcrLineBox("04/06 12:14|墙角条保护条", 170, 82, 620, 112),
            OcrLineBox("-Y0.00", 760, 81, 880, 113)
        )
        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(lines)

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(OcrTextCandidate(text = spatialText, spatialText = spatialText, lines = lines)),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 1, result.events.size)
        assertEquals(0.0, result.events.single().amount, 0.001)
        assertEquals("墙角条保护条", result.events.single().merchant)
    }

    @Test
    fun spatialLedgerKeepsZeroAndPaidRowsFromSameMinute() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("4月6日 | 支出: ¥17.53 |收入: ¥0.00", 20, 10, 860, 42),
            OcrLineBox("家居", 170, 54, 250, 74),
            OcrLineBox("04/06 12:14|自粘阴角线", 170, 82, 620, 112),
            OcrLineBox("-Y0.00", 760, 81, 880, 113),
            OcrLineBox("家居", 170, 126, 250, 146),
            OcrLineBox("04/06 12:14|墙角条保护条", 170, 154, 620, 184),
            OcrLineBox("-Y17.53", 760, 153, 880, 185)
        )
        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(lines)

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(OcrTextCandidate(text = spatialText, spatialText = spatialText, lines = lines)),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 2, result.events.size)
        assertEquals(
            mapOf("自粘阴角线" to 0.0, "墙角条保护条" to 17.53),
            result.events.associate { it.merchant to it.amount }
        )
    }

    @Test
    fun spatialLedgerKeepsDifferentMerchantsWithSameMinuteAndAmount() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lines = listOf(
            OcrLineBox("5月10日 | 支出: ¥3.76 |收入: ¥0.00", 20, 10, 860, 42),
            OcrLineBox("正餐", 170, 54, 250, 74),
            OcrLineBox("05/10 12:47|烤肠", 170, 82, 620, 112),
            OcrLineBox("-Y1.88", 760, 81, 880, 113),
            OcrLineBox("正餐", 170, 126, 250, 146),
            OcrLineBox("05/10 12:47|卤蛋", 170, 154, 620, 184),
            OcrLineBox("-Y1.88", 760, 153, 880, 185)
        )
        val spatialText = ImageTextRecognizer.mergeSpatialTextLinesForLedger(lines)

        val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
            candidates = listOf(OcrTextCandidate(text = spatialText, spatialText = spatialText, lines = lines)),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(result.events.joinToString { "${it.amount}:${it.merchant}" }, 2, result.events.size)
        assertEquals(setOf("烤肠", "卤蛋"), result.events.map { it.merchant }.toSet())
    }

    @Test
    fun nearbyRepeatedAmountDoesNotBleedIntoNextRowWithSameMerchantMinute() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val result = ImageTextExpenseParser.parseRecognizedTextCandidates(
            texts = listOf(
                """
                    12/26 19:12|酱牛肉|-Y89.90
                    12/26 19:07|轻卤肥肠猪大肠|-Y97.90
                    12/26 19:07|轻卤肥肠猪大肠|-Y89.90
                """.trimIndent()
            ),
            importedAt = importedAt,
            zoneId = zone
        )

        assertEquals(
            result.events.joinToString { "${it.amount}:${it.merchant}" },
            listOf(89.90, 97.90),
            result.events.map { it.amount }
        )
    }

    @Test
    fun amountOnlyTextWithNoiseDoesNotBecomeExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val event = ImageTextExpenseParser.parseRecognizedText(
            text = """
                Y9,587
                :。
                DE
            """.trimIndent(),
            importedAt = importedAt,
            zoneId = zone
        )

        assertNull(event)
    }

    @Test
    fun settingsScreenTextDoesNotCreateExpense() {
        val zone = ZoneId.of("Asia/Shanghai")
        val importedAt = LocalDateTime.of(2026, 7, 9, 12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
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
    fun combinesBatchImageImportReportsWithFailurePreview() {
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 1,
                    message = "第 1 张识别出 1 条，待确认导入",
                    recognizedTextPreview = "金额 42.80",
                    pendingImageEvents = listOf(
                        ParsedExpenseEvent(
                            amount = 42.80,
                            merchant = "美团外卖",
                            normalizedMerchant = "美团外卖",
                            rawText = "金额 42.80",
                            l1Category = L1Category.FOOD,
                            l2Category = "外卖聚餐",
                            region = Region.CN,
                            timestamp = 1_000L,
                            sourceType = SourceType.IMAGE,
                            eventType = EventType.EXPENSE,
                            confidence = 0.68
                        )
                    ),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 2,
                            recognizedLineCount = 5,
                            parsedCount = 1,
                            message = "识别出 1 条",
                            recognizedTextPreview = "金额 42.80",
                            parsedPreview = "美团外卖 ¥42.80"
                        )
                    )
                ),
                ImportReport(
                    changedCount = 0,
                    parsedCount = 0,
                    message = "图片已识别文字，但没找到消费金额",
                    recognizedTextPreview = "rerlot\n@白0",
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 2,
                            candidateCount = 1,
                            recognizedLineCount = 2,
                            parsedCount = 0,
                            message = "图片已识别文字，但没找到消费金额",
                            recognizedTextPreview = "rerlot\n@白0",
                            parsedPreview = ""
                        )
                    )
                )
            )
        )

        assertEquals(0, report.changedCount)
        assertEquals(1, report.parsedCount)
        assertEquals(1, report.failedCount)
        assertEquals("批量图片解析完成：识别成功 1 张，失败 1 张，待确认 1 条", report.message)
        assertEquals("rerlot\n@白0", report.recognizedTextPreview)
        assertEquals(1, report.pendingImageEvents.size)
        assertEquals(2, report.imageDiagnostics.size)
        assertEquals("美团外卖 ¥42.80", report.imageDiagnostics.first().parsedPreview)
    }

    @Test
    fun combineImageReportsDedupesOverlappingRowsAcrossImages() {
        val noisy = parsedImageEvent(
            isoDateTime = "2026-05-20T13:12",
            amount = 35.77,
            merchant = "1 双枪碳化抑菌筷",
            rawText = "1 双枪碳化抑菌筷",
            confidence = 0.68
        )
        val clean = parsedImageEvent(
            isoDateTime = "2026-05-20T13:12",
            amount = 35.77,
            merchant = "双枪碳化抑菌筷",
            rawText = "双枪碳化抑菌筷",
            confidence = 0.90
        )

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(changedCount = 0, parsedCount = 1, pendingImageEvents = listOf(noisy)),
                ImportReport(changedCount = 0, parsedCount = 1, pendingImageEvents = listOf(clean))
            )
        )

        assertEquals(1, report.parsedCount)
        assertEquals(listOf(clean), report.pendingImageEvents)
        assertEquals("批量图片解析完成：识别成功 2 张，失败 0 张，待确认 1 条", report.message)
    }

    @Test
    fun combineImageReportsDropsPrefixedAmountWhenMerchantHasOcrPrefix() {
        val correct = parsedImageEvent(
            isoDateTime = "2025-11-17T22:11",
            amount = 329.0,
            merchant = "电波条纹毛衣",
            rawText = "电波条纹毛衣",
            confidence = 0.72
        )
        val prefixed = parsedImageEvent(
            isoDateTime = "2025-11-17T22:11",
            amount = 4329.0,
            merchant = "三电波条纹毛衣",
            rawText = "三电波条纹毛衣",
            confidence = 0.72
        )

        val report = ImportReport.combineImageReports(
            listOf(ImportReport(changedCount = 0, parsedCount = 2, pendingImageEvents = listOf(correct, prefixed)))
        )

        assertEquals(listOf(correct), report.pendingImageEvents)
    }

    @Test
    fun combineImageReportsBlocksMonthlyMismatchWithoutDeletingCandidates() {
        val first = parsedImageEvent("2026-05-20T12:00", 10.00, "午餐", "午餐")
        val second = parsedImageEvent("2026-05-20T13:00", 20.00, "咖啡", "咖啡", confidence = 0.42)

        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 2,
                    pendingImageEvents = listOf(first, second),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 2,
                            recognizedLineCount = 4,
                            parsedCount = 2,
                            message = "识别出 2 条",
                            recognizedTextPreview = "5月\\n¥10.00\\n1条记账",
                            parsedPreview = "午餐 ¥10.00",
                            recognizedLedgerMonth = 5,
                            recognizedLedgerTotal = 10.00,
                            recognizedLedgerCount = 1
                        )
                    )
                )
            )
        )

        assertEquals(2, report.pendingImageEvents.size)
        assertTrue(report.pendingImageEvents.containsAll(listOf(first, second)))
        assertFalse(report.canConfirmImageImport)
        assertTrue(report.imageReconciliationBlockingReason.isNotBlank())
    }

    @Test
    fun imageImportReportBuildsMonthlyAndDailyReconciliationSummary() {
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 3,
                    pendingImageEvents = listOf(
                        parsedImageEvent("2026-05-20T14:41", 195.00, "火车票", "火车票"),
                        parsedImageEvent("2026-05-20T12:22", 28.00, "红烧基围虾,米饭", "红烧基围虾,米饭 正餐"),
                        parsedImageEvent("2026-05-18T10:38", 43.80, "奥尔良翅根", "奥尔良翅根")
                    )
                )
            )
        )

        assertTrue(report.imageReconciliationSummary.contains("2026-05：3 条，¥266.80"))
        assertTrue(report.imageReconciliationSummary.contains("05-20：2 条，¥223.00"))
        assertTrue(report.imageReconciliationSummary.contains("05-18：1 条，¥43.80"))
        assertTrue(report.imageReconciliationSummary.contains("疑似备注污染 1 条"))
    }

    @Test
    fun imageImportReportComparesRecognizedLedgerTotalWithParsedTotal() {
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 3,
                    pendingImageEvents = listOf(
                        parsedImageEvent("2026-05-20T14:41", 195.00, "火车票", "火车票"),
                        parsedImageEvent("2026-05-20T12:22", 28.00, "红烧基围虾,米饭", "红烧基围虾,米饭"),
                        parsedImageEvent("2026-05-18T10:38", 43.80, "奥尔良翅根", "奥尔良翅根")
                    ),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 1,
                            recognizedLineCount = 9,
                            parsedCount = 3,
                            message = "识别出 3 条",
                            recognizedTextPreview = "5月\n¥280.27\n54条记账\n05/20 14:41 火车票 ¥195.00",
                            parsedPreview = "火车票 ¥195.00"
                        )
                    )
                )
            )
        )

        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("原图合计：¥280.27，54 条")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("解析合计：¥266.80，3 条")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("条数差异：原图 54 条，解析 3 条")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("差额：¥13.47")
        )
    }

    @Test
    fun imageImportReportComparesMultipleRecognizedLedgerTotalsByMonth() {
        val report = ImportReport.combineImageReports(
            listOf(
                ImportReport(
                    changedCount = 0,
                    parsedCount = 3,
                    pendingImageEvents = listOf(
                        parsedImageEvent("2026-05-20T14:41", 195.00, "火车票", "火车票"),
                        parsedImageEvent("2026-05-20T12:22", 28.00, "红烧基围虾,米饭", "红烧基围虾,米饭"),
                        parsedImageEvent("2026-05-18T10:38", 43.80, "奥尔良翅根", "奥尔良翅根")
                    ),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 1,
                            candidateCount = 1,
                            recognizedLineCount = 3,
                            parsedCount = 3,
                            message = "识别出 3 条",
                            recognizedTextPreview = "5月\n¥280.27\n54条记账",
                            parsedPreview = ""
                        )
                    )
                ),
                ImportReport(
                    changedCount = 0,
                    parsedCount = 2,
                    pendingImageEvents = listOf(
                        parsedImageEvent("2026-04-30T16:17", 32.80, "炸排骨", "炸排骨"),
                        parsedImageEvent("2026-04-30T15:04", 57.20, "零食", "零食")
                    ),
                    imageDiagnostics = listOf(
                        ImageImportDiagnostic(
                            index = 2,
                            candidateCount = 1,
                            recognizedLineCount = 3,
                            parsedCount = 2,
                            message = "识别出 2 条",
                            recognizedTextPreview = "4月\n¥100.00\n64条记账",
                            parsedPreview = ""
                        )
                    )
                )
            )
        )

        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("5月 原图¥280.27，解析¥266.80，差额¥13.47")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("5月 原图 54 条，解析 3 条")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("4月 原图¥100.00，解析¥90.00，差额¥10.00")
        )
        assertTrue(
            report.imageReconciliationSummary,
            report.imageReconciliationSummary.contains("4月 原图 64 条，解析 2 条")
        )
    }

    @Test
    fun imageImportPreviewEscapesPercentLikeOcrNoiseInMerchantName() {
        val event = ParsedExpenseEvent(
            amount = 53.00,
            merchant = "%¥噪声商户",
            normalizedMerchant = "%¥噪声商户",
            rawText = "%¥噪声商户 ¥53.00",
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费",
            region = Region.CN,
            timestamp = 1_000L,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.52
        )

        assertEquals("%¥噪声商户 ¥53.00", ImageImportPreviewFormatter.line(event))
        assertEquals("%¥噪声商户 · 其他消费 · ¥53.00", ImageImportPreviewFormatter.detailLine(event))
    }

    private fun parsedImageEvent(
        isoDateTime: String,
        amount: Double,
        merchant: String,
        rawText: String,
        confidence: Double = 0.72
    ): ParsedExpenseEvent {
        val zone = ZoneId.of("Asia/Shanghai")
        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = rawText,
            l1Category = L1Category.FOOD,
            l2Category = "正餐",
            region = Region.CN,
            timestamp = LocalDateTime.parse(isoDateTime).atZone(zone).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = confidence
        )
    }

    @Test
    fun exportsLedgerRowsIntoDecodablePng() {
        val pngBytes = ImageLedgerExporter.exportPng(
            rows = listOf(
                ExpenseEntity(
                    amount = 42.80,
                    merchant = "美团外卖",
                    normalizedMerchant = MerchantNormalizer.normalize("美团外卖"),
                    rawText = "图片识别测试",
                    l1Category = L1Category.FOOD,
                    l2Category = "外卖聚餐",
                    region = Region.CN,
                    timestamp = LocalDateTime.of(2026, 7, 8, 20, 49)
                        .atZone(ZoneId.of("Asia/Shanghai"))
                        .toInstant()
                        .toEpochMilli(),
                    source = SourceType.IMAGE,
                    confidence = 0.68,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "image-test"
                )
            )
        )

        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals('P'.code.toByte(), pngBytes[1])
        assertEquals('N'.code.toByte(), pngBytes[2])
        assertEquals('G'.code.toByte(), pngBytes[3])
        val decoded = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
        assertNotNull(decoded)
        assertEquals(1080, decoded.width)
    }

    private suspend fun parseImageAsset(assetName: String, zone: ZoneId): ParsedImageAsset =
        recognizeImageAsset(assetName).let { ocrCandidates ->
            val importedAt = LocalDateTime.of(2026, 5, 20, 19, 31)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val candidateStats = ocrCandidates.mapIndexed { index, candidate ->
                val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
                    candidates = listOf(candidate),
                    importedAt = importedAt,
                    zoneId = zone
                )
                val preview = result.events.take(5).joinToString { "${it.amount}:${it.merchant}" }
                val linePreview = candidate.spatialText.lines().take(18).joinToString(" / ")
                "candidate $index lines=${candidate.lines.size} events=${result.events.size} sum=${"%.2f".format(result.events.sumOf { it.amount })} preview=$preview lines=$linePreview"
            }.joinToString("\n") + "\ntrustedDayTotals=" +
                ImageTextExpenseParser.recognizedLedgerDayTotalsForDiagnostics(
                    candidates = ocrCandidates,
                    importedAt = importedAt,
                    zoneId = zone
                )
            val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
                candidates = ocrCandidates,
                importedAt = importedAt,
                zoneId = zone
            )
            ParsedImageAsset(result, candidateStats)
        }

    private fun List<ParsedExpenseEvent>.amountsByDate(zone: ZoneId): Map<String, List<Double>> =
        groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().toString()
        }.mapValues { (_, events) -> events.map { it.amount } }

    private fun List<ParsedExpenseEvent>.toDebugSummary(zone: ZoneId): String =
        joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant}"
        }

    private fun List<ParsedExpenseEvent>.toCategoryDebugSummary(zone: ZoneId): String =
        joinToString("\n") { event ->
            val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), zone)
            "$dateTime ${event.amount} ${event.merchant} ${event.l1Category}/${event.l2Category} raw=${event.rawText}"
        }

    private fun String.hasCategoryHintNoise(): Boolean =
        listOf("购物", "交通", "正餐", "零食", "参食", "日用", "服饰", "通讯").any { category ->
            this == category || contains(" $category") || contains("|$category") || endsWith(category)
        }

    private suspend fun recognizeImageAsset(assetName: String): List<OcrTextCandidate> =
        InstrumentationRegistry.getInstrumentation().let { instrumentation ->
            val context = instrumentation.targetContext
            val imageFile = File(context.cacheDir, assetName)
            instrumentation.context.assets.open(assetName).use { input ->
                imageFile.outputStream().use { output -> input.copyTo(output) }
            }
            try {
                ImageTextRecognizer.recognizeOcrCandidatesFromUri(context, Uri.fromFile(imageFile))
            } finally {
                imageFile.delete()
            }
        }

    private fun assertCleanDecemberLedgerRows(
        result: com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult,
        zone: ZoneId
    ) {
        val eventDates = result.events.map {
            Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
        }
        assert(eventDates.all { it.year == 2025 && it.monthValue == 12 }) {
            "Expected only 2025-12 dates, got $eventDates"
        }
        assert(result.events.none { it.merchant == "图片识别消费" }) {
            "Should keep original row details, got ${result.events.map { it.merchant }}"
        }
        result.events.forEach { event ->
            assertFalse("rawText should not repeat month: ${event.rawText}", event.rawText.contains("12月"))
            assertFalse("rawText should not repeat year: ${event.rawText}", event.rawText.contains("2025"))
            assertFalse("rawText should not keep OCR year noise: ${event.rawText}", event.rawText.contains("2054"))
            assertFalse("rawText should not keep OCR year noise: ${event.rawText}", event.rawText.contains("2052"))
            assertFalse("rawText should not keep OCR year noise: ${event.rawText}", event.rawText.contains("2050"))
            assertFalse("rawText should not repeat amount: ${event.rawText}", event.rawText.contains("Y${event.amount}"))
            assertFalse("rawText should not repeat amount: ${event.rawText}", event.rawText.contains("¥${event.amount}"))
        }
    }

    private fun createPaymentTestImage(file: File) {
        val bitmap = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 34, 48)
            textSize = 72f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 42, 58)
            textSize = 58f
        }
        canvas.drawColor(Color.WHITE)
        canvas.drawText("微信支付", 90f, 180f, titlePaint)
        canvas.drawText("支付成功", 90f, 300f, bodyPaint)
        canvas.drawText("商户 美团外卖", 90f, 430f, bodyPaint)
        canvas.drawText("金额 42.80元", 90f, 560f, bodyPaint)
        canvas.drawText("时间 2026-07-08 20:49", 90f, 690f, bodyPaint)
        file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()
    }

    private fun createLowContrastSmallPaymentImage(file: File) {
        val bitmap = Bitmap.createBitmap(200, 110, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(176, 176, 176)
            textSize = 9f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(186, 186, 186)
            textSize = 8.8f
        }
        canvas.drawColor(Color.rgb(250, 250, 250))
        canvas.drawText("购物账单", 10f, 20f, titlePaint)
        canvas.drawText("金额 Y9,587", 10f, 38f, bodyPaint)
        canvas.drawText("商户 虎小男+", 10f, 56f, bodyPaint)
        canvas.drawText("时间 2026-07-08 20:49", 10f, 74f, bodyPaint)
        file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()
    }

    private fun createLongPaymentScreenshot(file: File) {
        val bitmap = Bitmap.createBitmap(1080, 7200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 39, 52)
            textSize = 46f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(44, 58, 74)
            textSize = 40f
        }
        canvas.drawColor(Color.WHITE)
        drawLongReceiptBlock(canvas, titlePaint, bodyPaint, 500f, "虎小男+", "Y9,587", "2026-07-08 10:12")
        drawLongReceiptBlock(canvas, titlePaint, bodyPaint, 3100f, "美团外卖", "42.80元", "2026-07-08 20:49")
        drawLongReceiptBlock(canvas, titlePaint, bodyPaint, 5900f, "虎小男+", "Y11,317.12", "2026-07-09 19:36")
        file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()
    }

    private fun drawLongReceiptBlock(
        canvas: Canvas,
        titlePaint: Paint,
        bodyPaint: Paint,
        top: Float,
        merchant: String,
        amount: String,
        time: String
    ) {
        canvas.drawText("消费账单", 80f, top, titlePaint)
        canvas.drawText("商户 $merchant", 80f, top + 90f, bodyPaint)
        canvas.drawText("金额 $amount", 80f, top + 180f, bodyPaint)
        canvas.drawText("时间 $time", 80f, top + 270f, bodyPaint)
    }
}
