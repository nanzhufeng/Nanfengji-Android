package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortableLedgerRemarkRoundTripTest {
    @Test
    fun approvedModelRemarksSurviveExportImportExactly() {
        com.nanzhufeng.expensecapture.test.modelRemarkExamples.forEach { sample ->
            val restored = CsvImporter.parse(CsvExporter.export(listOf(expense(sample.expected)))).single()
            assertEquals(sample.expected, restored.userRemark)
        }
    }

    @Test
    fun csvRoundTripPreservesExplicitlyBlankRemark() {
        val restored = CsvImporter.parse(
            CsvExporter.export(listOf(expense(userRemark = "")))
        ).single()

        assertEquals("", restored.userRemark)
    }

    @Test
    fun unsetRemarkExportsEmptyProtocolValueInsteadOfDisplayFallback() {
        val row = PortableLedgerFormat.row(expense(userRemark = null))

        assertEquals("false", row[PortableLedgerFormat.headers.indexOf("userRemarkSet")])
        assertEquals("", row[PortableLedgerFormat.headers.indexOf("userRemark")])
    }

    @Test
    fun portableCsvRoundTripPreservesExplicitTextExactly() {
        val value = "  最终备注  "

        assertEquals(value, CsvImporter.parse(CsvExporter.export(listOf(expense(value)))).single().userRemark)
    }

    @Test
    fun portableCsvRoundTripPreservesLockedTransactionDateRate() {
        val expense = expense(userRemark = null).copy(
            region = Region.US,
            currencyCode = "USD",
            cnyRate = 6.7745,
            rateReferenceEpochDay = 20_914,
            rateSource = RateSource.ECB_FRANKFURTER,
            rateStatus = RateStatus.RESOLVED
        )

        val restored = CsvImporter.parse(CsvExporter.export(listOf(expense))).single()
        assertEquals(6.7745, restored.cnyRate!!, 0.000001)
        assertEquals(20_914L, restored.rateReferenceEpochDay)
        assertEquals("ECB_FRANKFURTER", restored.rateSource)
        assertEquals("RESOLVED", restored.rateStatus)
    }

    @Test
    fun legacyPortableV1WithoutRemarkColumnsRestoresLegacyNull() {
        val csv = listOf(
            legacyHeaders.joinToString(","),
            listOf(
                "1", "1000", "12.00", "0.00", "12.00", "CNY", "现金", "原商户",
                "原商户", "旧备注", "购物消费", "电商购物", "CN", "CSV", "EXPENSE",
                "true", "", "false", ""
            ).joinToString(",")
        ).joinToString("\n")

        val restored = CsvImporter.parse(csv).single()

        assertNull(restored.userRemark)
    }

    @Test
    fun simpleCsvNoteBecomesTheCanonicalUserRemark() {
        val csv = "date,amount,merchant,category,note\n" +
            "2026-07-06,12.00,原商户,Food,导入备注"

        val restored = CsvImporter.parse(csv).single()

        assertEquals("导入备注", restored.userRemark)
    }

    private fun expense(userRemark: String?) = ExpenseEntity(
        amount = 12.0,
        merchant = "原商户",
        normalizedMerchant = "原商户",
        rawText = "历史原文",
        userRemark = userRemark,
        l1Category = L1Category.SHOPPING,
        l2Category = "电商购物",
        region = Region.CN,
        timestamp = 1_000L,
        source = SourceType.CSV,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "portable-remark"
    )

    private val legacyHeaders = listOf(
        "schemaVersion", "timestamp", "amount", "refundAmount", "netAmount",
        "currencyCode", "accountName", "merchant", "normalizedMerchant", "rawText",
        "l1Category", "l2Category", "region", "source", "eventType",
        "includedInSpending", "refundNote", "userCorrected", "importEvidence"
    )
}
