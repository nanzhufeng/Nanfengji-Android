package com.nanzhufeng.expensecapture.data.importexport

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PortableLedgerRoundTripInstrumentedTest {
    @Test
    fun portableCsvNormalizesInvalidCategoriesWithoutChangingLedgerFields() {
        val restored = CsvImporter.parse(
            portableCsv(
                listOf(
                    portableValues(l1 = L1Category.SHOPPING, l2 = "General"),
                    portableValues(l1 = L1Category.INCOME, l2 = "")
                )
            ),
            "旧备份.csv"
        )

        assertEquals(CategoryCatalog.defaultL2(L1Category.SHOPPING), restored[0].l2Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.INCOME), restored[1].l2Category)
        assertTrue(restored[1].l2Category in CategoryCatalog.incomeGroups.values.flatten())
        assertPortableFieldsAreUnchanged(restored)
    }

    @Test
    fun portableXlsxNormalizesInvalidCategoriesWithoutChangingLedgerFields() {
        val restored = XlsxImporter.parse(
            portableWorkbook(
                listOf(
                    portableValues(l1 = L1Category.SHOPPING, l2 = "General"),
                    portableValues(l1 = L1Category.INCOME, l2 = "")
                )
            ),
            "旧备份.xlsx"
        )

        assertEquals(CategoryCatalog.defaultL2(L1Category.SHOPPING), restored[0].l2Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.INCOME), restored[1].l2Category)
        assertTrue(restored[1].l2Category in CategoryCatalog.incomeGroups.values.flatten())
        assertPortableFieldsAreUnchanged(restored)
    }

    @Test
    fun csvRoundTripPreservesPortableLedgerFieldsIncludingQuotedNewlines() {
        val original = fixture(
            rawText = "第一行,\"特价\"\n第二行",
            currencyCode = "HKD",
            accountName = "港卡"
        )

        val restored = CsvImporter.parse(CsvExporter.export(listOf(original)), "备份.csv").single()

        assertEquals(original.amount, restored.amount, 0.001)
        assertEquals(original.l1Category, restored.l1Category)
        assertEquals(original.l2Category, restored.l2Category)
        assertEquals(original.currencyCode, restored.currencyCode)
        assertEquals(original.accountName, restored.accountName)
        assertEquals(original.rawText, restored.rawText)
    }

    @Test
    fun xlsxRoundTripReadsInlineStringsAndPreservesPortableLedgerFields() {
        val original = fixture(importEvidence = "旧账本.xlsx / 支出 / 第 17 行")

        val restored = XlsxImporter.parse(XlsxExporter.export(listOf(original)), "备份.xlsx").single()

        assertEquals(original.importEvidence, restored.importEvidence)
        assertEquals(original.eventType, restored.eventType)
        assertEquals(original.refundAmount, restored.refundAmount, 0.001)
        assertEquals(original.amount, restored.amount, 0.001)
    }

    @Test
    fun suishoujiCsvPreservesAccountCurrencyAndOriginalRowEvidence() {
        val csv = """
            ﻿交易类型,日期,一级分类,二级分类,账户1,账户币种,金额,备注,原始工作表,原始行号
            支出,2026-07-10 12:30:00,购物,衣服裤子,港卡,HKD,88.50,夏装,支出明细,17
        """.trimIndent()

        val restored = CsvImporter.parse(csv, "原始随手记.csv").single()

        assertEquals("港卡", restored.accountName)
        assertEquals("HKD", restored.currencyCode)
        assertEquals("原始随手记.csv / 支出明细 / 第 17 行", restored.importEvidence)
    }

    @Test
    fun suishoujiCsvNoteSpecificProductOverridesLegacyCategory() {
        val csv = """
            ﻿交易类型,日期,一级分类,二级分类,商家,账户1,账户币种,金额,备注
            支出,2026-07-10 12:30:00,食品酒水,早午晚餐,数码配件店,港卡,HKD,88.50,电源适配器
        """.trimIndent()

        val restored = CsvImporter.parse(csv, "原始随手记.csv").single()

        assertEquals(L1Category.SHOPPING, restored.l1Category)
        assertEquals("数码硬件", restored.l2Category)
        assertEquals("电源适配器", restored.rawText)
    }

    @Test
    fun suishoujiXlsxUsesWorkbookRelationshipAndReadsAllCellTypes() {
        val restored = XlsxImporter.parse(suishoujiWorkbook(), "原始随手记.xlsx").single()

        assertEquals(88.50, restored.amount, 0.001)
        assertEquals("港卡", restored.accountName)
        assertEquals("HKD", restored.currencyCode)
        assertEquals("夏装", restored.rawText)
        assertEquals("原始随手记.xlsx / 支出明细 / 第 17 行", restored.importEvidence)
    }

    @Test
    fun suishoujiXlsxNoteSpecificProductOverridesLegacyCategory() {
        val restored = XlsxImporter.parse(
            suishoujiWorkbook(
                primaryCategory = "食品酒水",
                secondaryCategory = "早午晚餐",
                merchant = "数码配件店",
                note = "电源适配器"
            ),
            "原始随手记.xlsx"
        ).single()

        assertEquals(L1Category.SHOPPING, restored.l1Category)
        assertEquals("数码硬件", restored.l2Category)
        assertEquals("电源适配器", restored.rawText)
    }

    @Test
    fun simpleCsvRemainsCompatible() {
        val csv = """
            date,amount,merchant,category,note
            2026-07-10,42.80,"Meituan,Delivery",Food,"Lunch""Discount"
        """.trimIndent()

        val restored = CsvImporter.parse(csv, "简易.csv").single()

        assertEquals(42.80, restored.amount, 0.001)
        assertEquals("Meituan,Delivery", restored.merchant)
        assertEquals("Lunch\"Discount", restored.rawText)
        assertEquals(L1Category.FOOD, restored.l1Category)
    }

    private fun fixture(
        rawText: String = "原始备注",
        currencyCode: String = "CNY",
        accountName: String = "现金",
        importEvidence: String = ""
    ): ExpenseEntity = ExpenseEntity(
        amount = 123.45,
        refundAmount = 23.45,
        refundNote = "部分退款",
        merchant = "测试商家",
        normalizedMerchant = "测试商家",
        rawText = rawText,
        l1Category = L1Category.SHOPPING,
        l2Category = "衣物鞋包",
        region = Region.HK,
        currencyCode = currencyCode,
        accountName = accountName,
        importEvidence = importEvidence,
        timestamp = 1_700_000_000_000L,
        source = SourceType.CSV,
        confidence = 0.9,
        userCorrected = true,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "portable-round-trip"
    )

    private fun portableValues(l1: L1Category, l2: String): List<String> = listOf(
        PortableLedgerFormat.schemaVersion,
        "1700000000000",
        "123.45",
        "23.45",
        "100.00",
        "HKD",
        "港卡",
        "测试商家",
        "测试商家",
        "原始 raw text",
        l1.label,
        l2,
        Region.HK.name,
        SourceType.XLSX.name,
        EventType.EXPENSE.name,
        "true",
        "部分退款",
        "true",
        "旧备份 / 支出 / 第 17 行",
        "false",
        "测试商家 · 原始 raw text"
    )

    private fun portableCsv(rows: List<List<String>>): String = buildString {
        append(PortableLedgerFormat.headers.joinToString(","))
        rows.forEach { values ->
            append('\n')
            append(values.joinToString(","))
        }
    }

    private fun portableWorkbook(rows: List<List<String>>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeEntry(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
                      ${portableXmlRow(1, PortableLedgerFormat.headers)}
                      ${rows.mapIndexed { index, values -> portableXmlRow(index + 2, values) }.joinToString("")}
                    </sheetData></worksheet>""".trimIndent()
            )
        }
        return output.toByteArray()
    }

    private fun portableXmlRow(rowNumber: Int, values: List<String>): String =
        "<row r=\"$rowNumber\">${values.mapIndexed { index, value ->
            "<c r=\"${('A'.code + index).toChar()}$rowNumber\" t=\"inlineStr\"><is><t>${xml(value)}</t></is></c>"
        }.joinToString("")}</row>"

    private fun assertPortableFieldsAreUnchanged(restored: List<ImportedExpenseDraft>) {
        restored.forEach { expense ->
            assertEquals(123.45, expense.amount, 0.001)
            assertEquals("原始 raw text", expense.rawText)
            assertEquals("港卡", expense.accountName)
            assertEquals("旧备份 / 支出 / 第 17 行", expense.importEvidence)
        }
    }

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun suishoujiWorkbook(
        primaryCategory: String = "购物",
        secondaryCategory: String = "衣服裤子",
        merchant: String = "港卡",
        note: String = "夏装"
    ): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="支出明细" sheetId="7" r:id="rId9"/></sheets>
                    </workbook>""".trimIndent()
            )
            zip.writeEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId9" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet7.xml"/>
                    </Relationships>""".trimIndent()
            )
            zip.writeEntry(
                "xl/sharedStrings.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <si><t>交易类型</t></si><si><t>日期</t></si><si><t>一级分类</t></si>
                      <si><t>二级分类</t></si><si><t>账户1</t></si><si><t>账户币种</t></si>
                      <si><t>金额</t></si><si><t>备注</t></si><si><t>支出</t></si>
                    </sst>""".trimIndent()
            )
            zip.writeEntry(
                "xl/worksheets/sheet7.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
                      <row r="1">
                        <c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c>
                        <c r="C1" t="s"><v>2</v></c><c r="D1" t="s"><v>3</v></c>
                        <c r="E1" t="s"><v>4</v></c><c r="F1" t="s"><v>5</v></c>
                        <c r="G1" t="s"><v>6</v></c><c r="H1" t="s"><v>7</v></c>
                      </row>
                      <row r="17">
                        <c r="A17" t="s"><v>8</v></c>
                        <c r="B17" t="inlineStr"><is><t>2026-07-10 12:30:00</t></is></c>
                        <c r="C17" t="inlineStr"><is><t>${xml(primaryCategory)}</t></is></c>
                        <c r="D17" t="inlineStr"><is><t>${xml(secondaryCategory)}</t></is></c>
                        <c r="E17" t="inlineStr"><is><t>${xml(merchant)}</t></is></c>
                        <c r="F17" t="inlineStr"><is><t>HKD</t></is></c>
                        <c r="G17"><v>88.50</v></c>
                        <c r="H17" t="inlineStr"><is><t>${xml(note)}</t></is></c>
                      </row>
                    </sheetData></worksheet>""".trimIndent()
            )
        }
        return output.toByteArray()
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
