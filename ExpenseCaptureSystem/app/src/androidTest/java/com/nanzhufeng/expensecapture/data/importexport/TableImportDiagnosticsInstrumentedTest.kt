package com.nanzhufeng.expensecapture.data.importexport

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TableImportDiagnosticsInstrumentedTest {
    @Test
    fun csvDiagnosticsCoverPortableSuishoujiAndSimpleFormats() {
        val portable = CsvImporter.parseWithDiagnostics(
            portableCsv(
                listOf(
                    portableValues(version = "0", merchant = "BadVersion"),
                    portableValues(eventType = "NOT_A_TYPE", merchant = "BadType"),
                    portableValues(merchant = "GoodPortable")
                )
            ),
            "便携.csv"
        )
        assertEquals(listOf("版本无效", "交易类型无效"), portable.rejectedRows.map { it.reason })
        assertEquals(listOf(2, 3), portable.rejectedRows.map { it.rowNumber })
        assertEquals(1, portable.rows.size)

        val suishouji = CsvImporter.parseWithDiagnostics(
            """
                交易类型,日期,一级分类,二级分类,账户1,账户币种,金额,备注,原始工作表,原始行号
                未知,2026-07-10 12:30:00,购物,衣服裤子,现金,CNY,10.00,坏类型,支出明细,17
                支出,2026-07-10 12:31:00,购物,衣服裤子,现金,CNY,11.00,好行,支出明细,18
            """.trimIndent(),
            "随手记.csv"
        )
        assertEquals(1, suishouji.rows.size)
        assertEquals("支出明细", suishouji.rejectedRows.single().sheetName)
        assertEquals(17, suishouji.rejectedRows.single().rowNumber)
        assertEquals("交易类型无效", suishouji.rejectedRows.single().reason)

        val simple = CsvImporter.parseWithDiagnostics(
            """
                date,amount,merchant,category,note
                broken-date,99.00,BadDate,Food,跳过
                2026-07-10,42.80,GoodSimple,Food,午餐
            """.trimIndent(),
            "简易.csv"
        )
        assertEquals(1, simple.rows.size)
        assertEquals("GoodSimple", simple.rows.single().merchant)
        assertEquals("日期无效", simple.rejectedRows.single().reason)
    }

    @Test
    fun xlsxDiagnosticsCoverPortableSuishoujiAndSimpleFormats() {
        val portable = XlsxImporter.parseWithDiagnostics(
            workbookWithSheets(
                firstSheetRows = listOf(
                    row(*PortableLedgerFormat.headers.toTypedArray()),
                    row(*portableValues(amount = "bad-money", merchant = "BadAmount").toTypedArray()),
                    row(*portableValues(eventType = "NOT_A_TYPE", merchant = "BadType").toTypedArray()),
                    row(*portableValues(merchant = "GoodPortable").toTypedArray())
                )
            ),
            "便携.xlsx"
        )
        assertEquals(1, portable.rows.size)
        assertEquals(listOf("金额无效", "交易类型无效"), portable.rejectedRows.map { it.reason })
        assertTrue(portable.rejectedRows.all { it.fileType == "XLSX" && it.sheetName == "支出" })

        val suishouji = XlsxImporter.parseWithDiagnostics(
            workbookWithSheets(
                firstSheetRows = listOf(
                    row("交易类型", "日期", "一级分类", "二级分类", "账户1", "账户币种", "金额", "备注"),
                    row("支出", "坏日期", "购物", "衣服裤子", "现金", "CNY", "77.0", "坏日期"),
                    row("支出", "2026-07-10 12:31:00", "购物", "衣服裤子", "现金", "CNY", "11.0", "好行")
                )
            ),
            "随手记.xlsx"
        )
        assertEquals(1, suishouji.rows.size)
        assertEquals("日期无效", suishouji.rejectedRows.single().reason)
        assertEquals(2, suishouji.rejectedRows.single().rowNumber)

        val simple = XlsxImporter.parseWithDiagnostics(
            workbookWithSheets(
                firstSheetRows = listOf(
                    row("date", "amount", "merchant", "category", "note"),
                    row("2026-07-10", "bad-money", "BadAmount", "Food", "跳过"),
                    row("2026-07-10", "42.80", "GoodSimple", "Food", "午餐")
                )
            ),
            "简易.xlsx"
        )
        assertEquals(1, simple.rows.size)
        assertEquals("GoodSimple", simple.rows.single().merchant)
        assertEquals("金额无效", simple.rejectedRows.single().reason)
    }

    @Test
    fun importReportKeepsTableRejectedRows() {
        val report = ImportReport(
            changedCount = 1,
            parsedCount = 1,
            tableRejectedRows = listOf(
                TableImportRowDiagnostic("CSV", "支出", 17, "交易类型无效")
            )
        )

        assertEquals(1, report.tableRejectedCount)
        assertEquals("CSV", report.tableRejectedRows.single().fileType)
        assertEquals("支出", report.tableRejectedRows.single().sheetName)
        assertEquals(17, report.tableRejectedRows.single().rowNumber)
        assertEquals("交易类型无效", report.tableRejectedRows.single().reason)
    }

    private fun portableCsv(rows: List<List<String>>): String =
        buildString {
            append(PortableLedgerFormat.headers.joinToString(","))
            rows.forEach { values ->
                append('\n')
                append(values.joinToString(","))
            }
        }

    private fun portableValues(
        version: String = PortableLedgerFormat.schemaVersion,
        timestamp: String = "1783324800000",
        amount: String = "42.80",
        eventType: String = "EXPENSE",
        merchant: String = "GoodPortable"
    ): List<String> = listOf(
        version,
        timestamp,
        amount,
        "0.00",
        amount,
        "CNY",
        "现金",
        merchant,
        merchant,
        "原始备注",
        "饮食消费",
        "正餐",
        "CN",
        "CSV",
        eventType,
        "true",
        "",
        "false",
        "原始证据",
        "false",
        "$merchant · 原始备注"
    )

    private fun workbookWithSheets(firstSheetRows: List<String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="支出" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent()
            )
            zip.writeEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent()
            )
            zip.writeEntry(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData>${firstSheetRows.joinToString("")}</sheetData>
                </worksheet>""".trimIndent()
            )
        }
        return output.toByteArray()
    }

    private fun row(vararg values: String): String {
        return "<row>" + values.mapIndexed { index, value ->
            val column = ('A'.code + index).toChar()
            "<c r=\"$column\" t=\"inlineStr\"><is><t>${xml(value)}</t></is></c>"
        }.joinToString("") + "</row>"
    }

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

}
