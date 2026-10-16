package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportDateRangeTest {
    @Test
    fun customRangeIncludesBothSelectedDates() {
        val zone = ZoneId.of("Asia/Shanghai")
        val range = ExportDateRange.custom(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 2), zone)
        val rows = listOf(
            rowAt(LocalDate.of(2026, 7, 1).atStartOfDay(zone).toInstant().toEpochMilli()),
            rowAt(LocalDate.of(2026, 7, 2).atTime(23, 59).atZone(zone).toInstant().toEpochMilli()),
            rowAt(LocalDate.of(2026, 7, 3).atStartOfDay(zone).toInstant().toEpochMilli())
        )

        assertEquals(2, range.filter(rows).size)
    }

    @Test
    fun imagePageCountDoesNotDropRows() {
        assertEquals(3, ImageLedgerExporter.pageCount(rowCount = 73, pageSize = 36))
    }

    @Test
    fun imageLedgerUsesTheSameFinalRemarkAsTheLedger() {
        val row = rowAt(1_000L).copy(rawText = "旧备注", userRemark = "最终备注")

        assertEquals("最终备注", imageLedgerRemark(row))
        assertEquals("", imageLedgerRemark(row.copy(userRemark = "")))
    }

    @Test fun imageLedgerDoesNotSilentlyTruncateLongOrMultilineRemarks() {
        val remark = "第一段：" + "这是一份需要完整保存的备注。".repeat(10) + "\n第二段：末尾必须保留✅"
        assertEquals(remark, imageLedgerRemark(rowAt(1000).copy(userRemark = remark)))
    }

    @Test fun imageLedgerUsesActualSourceInsteadOfCallingTaobaoManual() {
        assertEquals("淘宝", imageLedgerSourceLabel(rowAt(1000).copy(source = SourceType.TAOBAO)))
        assertEquals("拼多多", imageLedgerSourceLabel(rowAt(1000).copy(source = SourceType.PINDUODUO)))
        assertEquals("京东", imageLedgerSourceLabel(rowAt(1000).copy(source = SourceType.JD_BAITIAO)))
    }

    @Test fun imageTotalsConvertCurrenciesAndDeclareMissingRates() {
        val rows = listOf(
            rowAt(1000).copy(amount = 100.0, refundAmount = 20.0),
            rowAt(2000).copy(amount = 10.0, currencyCode = "USD", cnyRate = 7.0),
            rowAt(3000).copy(amount = 50.0, currencyCode = "HKD", cnyRate = null),
            rowAt(4000).copy(amount = 10.0, currencyCode = "USD", cnyRate = 7.0, eventType = EventType.INCOME)
        )
        val totals = imageLedgerTotals(rows)
        assertEquals(150.0, totals.expenseCny, 0.001)
        assertEquals(70.0, totals.incomeCny, 0.001)
        assertEquals(1, totals.missingRates)
    }

    @Test fun pendingRateCannotEnterImageTotalEvenWhenAnOldNumericRateExists() {
        val row = rowAt(1000).copy(amount = 10.0, currencyCode = "USD", cnyRate = 7.0,
            rateStatus = com.nanzhufeng.expensecapture.data.db.RateStatus.PENDING)
        val totals = imageLedgerTotals(listOf(row))
        assertEquals(0.0, totals.expenseCny, 0.001)
        assertEquals(1, totals.missingRates)
    }

    private fun rowAt(timestamp: Long) = ExpenseEntity(
        amount = 10.0,
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "",
        l1Category = L1Category.FOOD,
        region = Region.CN,
        timestamp = timestamp,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "test-$timestamp"
    )
}
