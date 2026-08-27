package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
    @Test
    fun exportsStandardCsvHeaderAndRow() {
        val csv = CsvExporter.export(
            listOf(
                ExpenseEntity(
                    amount = 42.80,
                    merchant = "美团",
                    normalizedMerchant = "美团",
                    rawText = "美团月付支付成功42.80元",
                    l1Category = L1Category.FOOD,
                    region = Region.CN,
                    timestamp = 1000L,
                    source = SourceType.MEITUAN_MONTHLY_PAY,
                    confidence = 0.9,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "group-1"
                )
            )
        )

        assertTrue(csv.startsWith("\uFEFF"))
        assertEquals(
            PortableLedgerFormat.headers,
            csv.lineSequence().first().removePrefix("\uFEFF").split(",")
        )
        assertTrue(csv.contains("美团"))
    }

    @Test
    fun escapesMerchantWithCommaAndQuote() {
        val csv = CsvExporter.export(
            listOf(
                ExpenseEntity(
                    amount = 12.30,
                    merchant = "美团,\"午餐\"",
                    normalizedMerchant = "美团午餐",
                    rawText = "美团午餐12.30元",
                    l1Category = L1Category.FOOD,
                    region = Region.CN,
                    timestamp = 2000L,
                    source = SourceType.CSV,
                    confidence = 0.9,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "group-2"
                )
            )
        )

        assertTrue(csv.contains("\"美团,\"\"午餐\"\"\""))
    }
}
