package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.util.zip.ZipInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XlsxExporterTest {
    @Test
    fun exportsTheSameReadableChineseColumnsAsCsvWithoutInternalFields() {
        val bytes = XlsxExporter.export(
            listOf(
                ExpenseEntity(
                    amount = 100.0,
                    refundAmount = 25.0,
                    refundNote = "部分退款",
                    merchant = "Apple",
                    normalizedMerchant = "apple",
                    rawText = "订阅",
                    l1Category = L1Category.DIGITAL_SERVICE,
                    region = Region.CN,
                    timestamp = 1000L,
                    source = SourceType.CSV,
                    confidence = 0.9,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "row-1"
                )
            )
        )

        val sheet = readZipEntry(bytes, "xl/worksheets/sheet1.xml")
        val styles = readZipEntry(bytes, "xl/styles.xml")

        ReadableLedgerCsvExporter.headers.forEach { header -> assertTrue(sheet.contains(header)) }
        assertTrue(sheet.contains("100.00 - 退款 25.00 = 75.00"))
        assertTrue(sheet.contains("Apple · 订阅"))
        assertTrue(!sheet.contains("金额明细"))
        assertTrue(!sheet.contains("实际金额"))
        assertTrue(!sheet.contains("商家或订单"))
        assertTrue(sheet.contains("state=\"frozen\""))
        assertTrue(sheet.contains("<autoFilter ref=\"A1:J2\""))
        assertTrue(sheet.contains("showGridLines=\"0\""))
        assertTrue(styles.contains("微软雅黑"))
        assertTrue(styles.contains("horizontal=\"center\""))
        assertTrue(styles.contains("wrapText=\"1\""))
        assertTrue(!sheet.contains("normalizedMerchant"))
        assertTrue(!sheet.contains("importEvidence"))
        assertTrue(!sheet.contains("userRemarkSet"))
    }

    @Test
    fun streamsLargeWorkbookAndReportsIncrementalProgress() {
        val template = ExpenseEntity(
            amount = 10.0,
            merchant = "测试",
            normalizedMerchant = "测试",
            rawText = "测试",
            l1Category = L1Category.FOOD,
            region = Region.CN,
            timestamp = 1_000L,
            source = SourceType.MANUAL,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "template"
        )
        val rows = List(620) { index -> template.copy(id = index.toLong(), dedupGroupId = "row-$index") }
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Pair<Int, Int>>()

        XlsxExporter.write(
            output = output,
            expenses = rows,
            onProgress = { current, total -> progress += current to total }
        )

        assertTrue(output.size() > 0)
        assertEquals(0 to 620, progress.first())
        assertEquals(620 to 620, progress.last())
        assertTrue(progress.size >= 3)
    }

    @Test
    fun removesIllegalXmlControlCharactersFromOcrText() {
        val bytes = XlsxExporter.export(
            listOf(
                ExpenseEntity(
                    amount = 1.0,
                    merchant = "正常商家\u0000残留",
                    normalizedMerchant = "正常商家",
                    rawText = "不会导出的 OCR\u0001文本",
                    userRemark = "保留备注\u0001文本",
                    l1Category = L1Category.FOOD,
                    region = Region.CN,
                    timestamp = 1_000L,
                    source = SourceType.IMAGE,
                    confidence = 1.0,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "xml-control"
                )
            )
        )

        val xml = readZipEntry(bytes, "xl/worksheets/sheet1.xml")
        assertTrue(!xml.contains("正常商家残留"))
        assertTrue(xml.contains("保留备注文本"))
        assertTrue(!xml.contains("不会导出的"))
    }

    private fun readZipEntry(bytes: ByteArray, name: String): String {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == name) return zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        error("Missing zip entry $name")
    }
}
