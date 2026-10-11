package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XlsxImporterTest {
    @Test fun portableXlsxKeepsAnExplicitSavedCategoryInsteadOfGuessingItsMeaning() {
        val saved = com.nanzhufeng.expensecapture.data.db.ExpenseEntity(amount = 12.5, merchant = "fixture",
            normalizedMerchant = "fixture", rawText = "保存事实", l1Category = com.nanzhufeng.expensecapture.domain.model.L1Category.FOOD,
            l2Category = "饮料", region = com.nanzhufeng.expensecapture.domain.model.Region.CN, timestamp = 1000,
            source = com.nanzhufeng.expensecapture.domain.model.SourceType.CSV, confidence = 1.0,
            eventType = com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE, includedInSpending = true, dedupGroupId = "fixture")
        val bytes = workbookWithSheets(listOf(row(*PortableLedgerFormat.headers.toTypedArray()),
            row(*PortableLedgerFormat.row(saved).toTypedArray())), emptyList())
        assertEquals("饮料", XlsxImporter.parse(bytes).single().l2Category)
    }

    @Test
    fun importsSuishoujiWorkbookWithRefundSheet() {
        val bytes = suishoujiWorkbook()

        val rows = XlsxImporter.parseSuishouji(bytes)

        assertEquals(2, rows.size)
        assertEquals(EventType.EXPENSE, rows[0].eventType)
        assertEquals(100.0, rows[0].amount, 0.001)
        assertEquals(L1Category.SHOPPING, rows[0].l1Category)
        assertEquals("衣物鞋包", rows[0].l2Category)
        assertEquals(EventType.REFUND, rows[1].eventType)
        assertEquals(-40.0, rows[1].amount, 0.001)
        assertEquals(false, rows[1].includedInSpending)
        assertEquals("#退款#", rows[1].rawText)
        assertEquals("#退款#", rows[1].userRemark)
    }

    @Test
    fun reportsRejectedXlsxRowsWithoutDroppingValidRows() {
        val bytes = suishoujiWorkbook(
            firstSheetRows = listOf(
                row("交易类型", "日期", "一级分类", "二级分类", "账户1", "账户2", "账户币种", "金额", "成员", "商家", "项目分类", "项目", "记账人", "备注"),
                row("未知", "2026-07-05 12:00:00", "购物", "衣服裤子", "现金", "", "CNY", "66.0", "南烛枫", "", "", "", "南烛枫", "未知类型"),
                row("支出", "坏日期", "购物", "衣服裤子", "现金", "", "CNY", "77.0", "南烛枫", "", "", "", "南烛枫", "坏日期"),
                row("支出", "2026-07-06 12:00:00", "购物", "衣服裤子", "现金", "", "CNY", "坏金额", "南烛枫", "", "", "", "南烛枫", "坏金额"),
                row("支出", "2026-07-07 12:00:00", "购物", "衣服裤子", "现金", "", "CNY", "88.0", "南烛枫", "", "", "", "南烛枫", "有效行")
            ),
            secondSheetRows = emptyList()
        )

        val result = XlsxImporter.parseWithDiagnostics(bytes, "坏行.xlsx")

        assertEquals(1, result.rows.size)
        assertEquals(88.0, result.rows.single().amount, 0.001)
        assertEquals(3, result.rejectedRows.size)
        assertEquals(listOf("交易类型无效", "日期无效", "金额无效"), result.rejectedRows.map { it.reason })
        assertEquals(listOf(2, 3, 4), result.rejectedRows.map { it.rowNumber })
        assertEquals(listOf("支出", "支出", "支出"), result.rejectedRows.map { it.sheetName })
        assertEquals(listOf("XLSX", "XLSX", "XLSX"), result.rejectedRows.map { it.fileType })
    }

    @Test
    fun reportsRejectedPortableXlsxRowsWithoutDroppingValidRows() {
        fun portableRow(
            version: String = PortableLedgerFormat.schemaVersion,
            timestamp: String = "1783324800000",
            amount: String = "42.80",
            eventType: String = "EXPENSE",
            merchant: String = "ValidPortable"
        ): String = row(
            version,
            timestamp,
            amount,
            "0.00",
            amount,
            "CNY",
            "现金",
            merchant,
            merchant,
            "便携备注",
            "饮食消费",
            "正餐",
            "CN",
            "XLSX",
            eventType,
            "true",
            "",
            "false",
            "原始证据",
            "false",
            "$merchant · 便携备注"
        )
        val bytes = workbookWithSheets(
            firstSheetRows = listOf(
                row(*PortableLedgerFormat.headers.toTypedArray()),
                portableRow(version = "0", merchant = "BadVersion"),
                portableRow(timestamp = "bad-timestamp", merchant = "BadTimestamp"),
                portableRow(amount = "bad-money", merchant = "BadAmount"),
                portableRow(eventType = "NOT_A_TYPE", merchant = "BadEventType"),
                portableRow(merchant = "ValidPortable")
            ),
            secondSheetRows = emptyList()
        )

        val result = XlsxImporter.parseWithDiagnostics(bytes, "便携账本.xlsx")

        assertEquals(1, result.rows.size)
        assertEquals("ValidPortable", result.rows.single().merchant)
        assertEquals(listOf("版本无效", "日期无效", "金额无效", "交易类型无效"), result.rejectedRows.map { it.reason })
        assertEquals(listOf(2, 3, 4, 5), result.rejectedRows.map { it.rowNumber })
        assertTrue(result.rejectedRows.all { it.fileType == "XLSX" && it.sheetName == "支出" })
    }

    @Test
    fun reportsRejectedSimpleXlsxRowsWithoutDroppingValidRows() {
        val bytes = workbookWithSheets(
            firstSheetRows = listOf(
                row("date", "amount", "merchant", "category", "note"),
                row("broken-date", "99.00", "BrokenDateMerchant", "Food", "Skip"),
                row("2026-07-06", "not-money", "BrokenAmountMerchant", "Food", "Skip"),
                row("2026-07-06", "42.80", "ValidMerchant", "Food", "Lunch")
            ),
            secondSheetRows = emptyList()
        )

        val result = XlsxImporter.parseWithDiagnostics(bytes, "简易.xlsx")

        assertEquals(1, result.rows.size)
        assertEquals("ValidMerchant", result.rows.single().merchant)
        assertEquals(listOf("日期无效", "金额无效"), result.rejectedRows.map { it.reason })
        assertEquals(listOf(2, 3), result.rejectedRows.map { it.rowNumber })
        assertEquals(listOf("支出", "支出"), result.rejectedRows.map { it.sheetName })
        assertEquals(listOf("XLSX", "XLSX"), result.rejectedRows.map { it.fileType })
    }

    private fun suishoujiWorkbook(): ByteArray {
        return workbookWithSheets(
            firstSheetRows = listOf(
                row("交易类型", "日期", "一级分类", "二级分类", "账户1", "账户2", "账户币种", "金额", "成员", "商家", "项目分类", "项目", "记账人", "备注"),
                row("支出", "2026-07-06 12:00:00", "购物", "衣服裤子", "现金", "", "CNY", "100.0", "南烛枫", "", "", "", "南烛枫", "T恤")
            ),
            secondSheetRows = listOf(
                row("交易类型", "日期", "一级分类", "二级分类", "账户1", "账户2", "账户币种", "金额", "成员", "商家", "项目分类", "项目", "记账人", "备注"),
                row("退款", "2026-07-08 12:00:00", "购物", "衣服裤子", "现金", "", "CNY", "-40.0", "南烛枫", "", "", "", "南烛枫", "#退款#")
            )
        )
    }

    private fun suishoujiWorkbook(firstSheetRows: List<String>, secondSheetRows: List<String>): ByteArray =
        workbookWithSheets(firstSheetRows, secondSheetRows)

    private fun workbookWithSheets(firstSheetRows: List<String>, secondSheetRows: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putText("[Content_Types].xml", contentTypes())
            zip.putText("_rels/.rels", rootRels())
            zip.putText("xl/workbook.xml", workbook())
            zip.putText("xl/_rels/workbook.xml.rels", workbookRels())
            zip.putText("xl/worksheets/sheet1.xml", sheet(firstSheetRows))
            zip.putText("xl/worksheets/sheet2.xml", sheet(secondSheetRows))
        }
        return out.toByteArray()
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun contentTypes(): String = """<?xml version="1.0" encoding="UTF-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun rootRels(): String = """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbook(): String = """<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="支出" sheetId="1" r:id="rId1"/><sheet name="退款" sheetId="2" r:id="rId2"/></sheets>
</workbook>"""

    private fun workbookRels(): String = """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
</Relationships>"""

    private fun sheet(rows: List<String>): String = """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>${rows.joinToString("")}</sheetData></worksheet>"""

    private fun row(vararg cells: String): String =
        "<row>${cells.mapIndexed { index, value -> "<c r=\"${('A'.code + index).toChar()}1\" t=\"inlineStr\"><is><t>${xml(value)}</t></is></c>" }.joinToString("")}</row>"

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
