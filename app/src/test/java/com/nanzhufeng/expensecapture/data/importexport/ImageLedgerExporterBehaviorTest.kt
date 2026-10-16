package com.nanzhufeng.expensecapture.data.importexport

import android.graphics.BitmapFactory
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageLedgerExporterBehaviorTest {
    private fun row(id: Long = 1) = ExpenseEntity(
        id = id, amount = 100.0, merchant = "测试店铺", normalizedMerchant = "测试店铺", rawText = "原始证据不作为备注",
        userRemark = "午餐", l1Category = L1Category.FOOD, l2Category = "外卖", region = Region.CN,
        timestamp = 1792123200000L + id, source = SourceType.TAOBAO, confidence = 1.0,
        eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "image-export-$id"
    )

    @Test fun longMultilineRemarkExpandsTheActualPngAndRetainsItsEnding() {
        val text = "第一段：" + "测试完整长备注，不再保留前二十八字。".repeat(8) + "\n第二段：末尾标记必须显示。"
        val shortBytes = ImageLedgerExporter.exportPng(listOf(row()))
        val longRows = listOf(row().copy(userRemark = text, refundAmount = 20.0))
        val longBytes = ImageLedgerExporter.exportPng(longRows)
        val shortImage = BitmapFactory.decodeByteArray(shortBytes, 0, shortBytes.size)
        val longImage = BitmapFactory.decodeByteArray(longBytes, 0, longBytes.size)
        try {
            assertEquals(1080, longImage.width)
            assertTrue(longImage.height > shortImage.height + 100)
            assertEquals(text, imageLedgerRemark(longRows.single()))
        } finally { shortImage.recycle(); longImage.recycle() }
        val folder = File("/tmp/nanfengji-export-record-qa").apply { mkdirs() }
        File(folder, "long-remark.png").writeBytes(longBytes)
        File(folder, "mixed-currency.png").writeBytes(ImageLedgerExporter.exportPng(listOf(
            row().copy(refundAmount = 20.0, userRemark = "人民币原金额100，退款20"),
            row(2).copy(amount = 10.0, currencyCode = "USD", cnyRate = 7.0, userRemark = "美元10，汇率7，计入人民币70"),
            row(3).copy(amount = 50.0, currencyCode = "HKD", cnyRate = null, source = SourceType.PINDUODUO, userRemark = "港币50，缺汇率，不计入人民币汇总"),
            row(4).copy(amount = 10.0, currencyCode = "USD", cnyRate = 7.0, eventType = EventType.INCOME, userRemark = "美元收入10，人民币70")
        )) )
    }

    @Test fun seventyThreeRecordsProduceThreeValidPngPagesAndCompleteProgress() {
        val rows = (1L..73L).map(::row)
        val progress = mutableListOf<Pair<Int, Int>>()
        val output = java.io.ByteArrayOutputStream()
        ImageLedgerExporter.writeZip(output, rows, onProgress = { current, total -> progress.add(current to total) })
        val names = mutableListOf<String>()
        ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                names.add(entry.name)
                val bytes = zip.readBytes()
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                assertNotNull(bitmap)
                assertEquals(1080, bitmap.width)
                bitmap.recycle()
            }
        }
        assertEquals(listOf("Nanfengji_Ledger_001.png", "Nanfengji_Ledger_002.png", "Nanfengji_Ledger_003.png"), names)
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), progress)
    }

    @Test fun directSinglePngRejectsTooManyRecordsInsteadOfDroppingThem() {
        try {
            ImageLedgerExporter.exportPng((1L..37L).map(::row))
            fail("single image cannot silently drop record 37")
        } catch (expected: IllegalArgumentException) { assertTrue(expected.message!!.contains("分页")) }
    }
}
