package com.nanzhufeng.expensecapture.data.importexport

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PortableLedgerFormatInstrumentedTest {
    @Test
    fun portableRowNormalizesAnOutOfCatalogL2() {
        val row = PortableLedgerFormat.row(
            fixture(currencyCode = "CNY", accountName = "现金", importEvidence = "")
        )

        assertEquals(CategoryCatalog.defaultL2(L1Category.SHOPPING), row[11])
    }

    @Test
    fun exportersWriteTheSamePortableLedgerFields() {
        val expense = fixture(
            currencyCode = "USD",
            accountName = "Wise",
            importEvidence = "账本.xlsx / 支出 / 第 23 行"
        )
        val expectedHeaders = listOf(
            "schemaVersion", "timestamp", "amount", "refundAmount", "netAmount",
            "currencyCode", "accountName", "merchant", "normalizedMerchant", "rawText",
            "l1Category", "l2Category", "region", "source", "eventType",
            "includedInSpending", "refundNote", "userCorrected", "importEvidence",
            "userRemarkSet", "userRemark"
        )

        val csv = CsvExporter.export(listOf(expense))
        val xml = readZipEntry(XlsxExporter.export(listOf(expense)), "xl/worksheets/sheet1.xml")

        assertTrue(csv.startsWith("\uFEFF${expectedHeaders.joinToString(",")}"))
        assertEquals(expectedHeaders, csv.lineSequence().first().removePrefix("\uFEFF").split(","))
        assertEquals(expectedHeaders, xml.inlineStringValues().take(expectedHeaders.size))
        assertTrue(xml.contains("账本.xlsx / 支出 / 第 23 行"))
    }

    private fun fixture(
        currencyCode: String,
        accountName: String,
        importEvidence: String
    ): ExpenseEntity = ExpenseEntity(
        amount = 123.45,
        refundAmount = 23.45,
        refundNote = "partial refund",
        merchant = "Example Store",
        normalizedMerchant = "example store",
        rawText = "payment succeeded",
        l1Category = L1Category.SHOPPING,
        l2Category = "General",
        region = Region.US,
        currencyCode = currencyCode,
        accountName = accountName,
        importEvidence = importEvidence,
        timestamp = 1_700_000_000_000L,
        source = SourceType.CSV,
        confidence = 0.9,
        userCorrected = true,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "portable-ledger-test"
    )

    private fun readZipEntry(bytes: ByteArray, name: String): String {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == name) return zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        error("Missing zip entry $name")
    }

    private fun String.inlineStringValues(): List<String> =
        Regex("<t>(.*?)</t>").findAll(this).map { it.groupValues[1] }.toList()
}
