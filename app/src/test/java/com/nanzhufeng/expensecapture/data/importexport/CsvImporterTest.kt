package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvImporterTest {
    @Test
    fun importsSuishoujiLikeCsv() {
        val csv = """
            date,amount,merchant,category,note
            2026-07-06,42.80,Meituan,Food,Lunch
        """.trimIndent()

        val rows: List<ImportedExpenseDraft> = CsvImporter.parse(csv)

        assertEquals(1, rows.size)
        assertEquals(42.80, rows.first().amount, 0.001)
        assertEquals("Meituan", rows.first().merchant)
        assertEquals(L1Category.FOOD, rows.first().l1Category)
    }

    @Test
    fun skipsRowsWithInvalidDate() {
        val csv = """
            date,amount,merchant,category,note
            broken-date,99.00,BrokenDateMerchant,Food,Skip
            2026-07-06,42.80,ValidMerchant,Food,Lunch
        """.trimIndent()

        val rows = CsvImporter.parse(csv)

        assertEquals(1, rows.size)
        assertEquals("ValidMerchant", rows.first().merchant)
        assertEquals(42.80, rows.first().amount, 0.001)
    }

    @Test
    fun reportsRejectedSimpleCsvRowsWithoutDroppingValidRows() {
        val csv = """
            date,amount,merchant,category,note
            broken-date,99.00,BrokenDateMerchant,Food,Skip
            2026-07-06,not-money,BrokenAmountMerchant,Food,Skip
            2026-07-06,42.80,ValidMerchant,Food,Lunch
        """.trimIndent()

        val result = CsvImporter.parseWithDiagnostics(csv, "坏行.csv")

        assertEquals(1, result.rows.size)
        assertEquals("ValidMerchant", result.rows.first().merchant)
        assertEquals(2, result.rejectedRows.size)
        assertEquals("CSV", result.rejectedRows[0].fileType)
        assertEquals("CSV", result.rejectedRows[0].sheetName)
        assertEquals(2, result.rejectedRows[0].rowNumber)
        assertEquals("日期无效", result.rejectedRows[0].reason)
        assertEquals(3, result.rejectedRows[1].rowNumber)
        assertEquals("金额无效", result.rejectedRows[1].reason)
    }

    @Test
    fun reportsRejectedSuishoujiCsvEventTypeRows() {
        val csv = """
            交易类型,日期,一级分类,二级分类,账户1,账户2,账户币种,金额,成员,商家,项目分类,项目,记账人,备注,来源账本,来源文件,原始工作表,原始行号
            未知,2013-08-22 15:34:09,食品酒水,早午晚餐,其他,,CNY,5,,,,,874945061z9,午餐,大二上账单,随手记大二上账单20260520.xlsx,支出,354
            支出,2013-08-22 15:34:09,食品酒水,早午晚餐,其他,,CNY,5,,,,,874945061z9,午餐,大二上账单,随手记大二上账单20260520.xlsx,支出,355
        """.trimIndent()

        val result = CsvImporter.parseWithDiagnostics(csv, "随手记.csv")

        assertEquals(1, result.rows.size)
        assertEquals(1, result.rejectedRows.size)
        assertEquals("CSV", result.rejectedRows.single().fileType)
        assertEquals("支出", result.rejectedRows.single().sheetName)
        assertEquals(354, result.rejectedRows.single().rowNumber)
        assertEquals("交易类型无效", result.rejectedRows.single().reason)
    }

    @Test
    fun reportsRejectedPortableCsvRowsWithoutDroppingValidRows() {
        val header = PortableLedgerFormat.headers.joinToString(",")
        fun row(
            version: String = PortableLedgerFormat.schemaVersion,
            timestamp: String = "1783324800000",
            amount: String = "42.80",
            eventType: String = "EXPENSE",
            merchant: String = "ValidPortable"
        ): String = listOf(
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
            "CSV",
            eventType,
            "true",
            "",
            "false",
            "原始证据",
            "false",
            "$merchant · 便携备注"
        ).joinToString(",")
        val csv = listOf(
            header,
            row(version = "0", merchant = "BadVersion"),
            row(timestamp = "bad-timestamp", merchant = "BadTimestamp"),
            row(amount = "bad-money", merchant = "BadAmount"),
            row(eventType = "NOT_A_TYPE", merchant = "BadEventType"),
            row(merchant = "ValidPortable")
        ).joinToString("\n")

        val result = CsvImporter.parseWithDiagnostics(csv, "便携账本.csv")

        assertEquals(1, result.rows.size)
        assertEquals("ValidPortable", result.rows.single().merchant)
        assertEquals(listOf("版本无效", "日期无效", "金额无效", "交易类型无效"), result.rejectedRows.map { it.reason })
        assertEquals(listOf(2, 3, 4, 5), result.rejectedRows.map { it.rowNumber })
        assertTrue(result.rejectedRows.all { it.fileType == "CSV" && it.sheetName == "CSV" })
    }

    @Test
    fun importsQuotedFieldsWithCommaAndQuote() {
        val csv = "date,amount,merchant,category,note\n" +
            "2026-07-06,42.80,\"Meituan,Delivery\",Food,\"Lunch\"\"Discount\""

        val rows = CsvImporter.parse(csv)

        assertEquals(1, rows.size)
        assertEquals("Meituan,Delivery", rows.first().merchant)
        assertEquals("Lunch\"Discount", rows.first().rawText)
    }

    @Test
    fun importsRealSuishoujiChineseLedgerCsv() {
        val csv = """
            交易类型,日期,一级分类,二级分类,账户1,账户2,账户币种,金额,成员,商家,项目分类,项目,记账人,备注,来源账本,来源文件,原始工作表,原始行号
            收入,2013-08-21 20:35:59,其他收入,经营所得  ,其他,,CNY,100,,,,,874945061z9,,大二上账单,随手记大二上账单20260520.xlsx,收入,2
            支出,2013-08-22 15:34:09,食品酒水,早午晚餐  ,其他,,CNY,5,,,,,874945061z9,午餐,大二上账单,随手记大二上账单20260520.xlsx,支出,354
        """.trimIndent()

        val rows = CsvImporter.parse(csv)

        assertEquals(2, rows.size)
        assertEquals(EventType.INCOME, rows[0].eventType)
        assertEquals(false, rows[0].includedInSpending)
        assertEquals(EventType.EXPENSE, rows[1].eventType)
        assertEquals(true, rows[1].includedInSpending)
        assertEquals(5.0, rows[1].amount, 0.001)
        assertEquals(L1Category.FOOD, rows[1].l1Category)
        assertEquals("早午晚餐", rows[1].merchant)
        assertEquals("午餐", rows[1].rawText)
    }
}
