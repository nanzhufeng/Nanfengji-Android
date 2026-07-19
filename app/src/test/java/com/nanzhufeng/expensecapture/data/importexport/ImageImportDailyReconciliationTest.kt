package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageImportDailyReconciliationTest {
    @Test
    fun preservesMatchedAndMismatchedEvidenceBackedDays() {
        val zone = ZoneId.of("Asia/Shanghai")
        val expected = mapOf(
            LocalDate.of(2026, 11, 12) to 6_815L,
            LocalDate.of(2026, 11, 13) to 7_684L
        )
        val events = listOf(
            eventAt(LocalDate.of(2026, 11, 12), 68.15, zone),
            eventAt(LocalDate.of(2026, 11, 13), 70.00, zone)
        )

        val result = ImageImportDailyReconciliation.from(expected, events, zone)

        assertEquals(2, result.size)
        assertEquals(0L, result[0].differenceCents)
        assertEquals(684L, result[1].differenceCents)
        assertEquals(1, result[1].parsedCount)
    }

    private fun eventAt(date: LocalDate, amount: Double, zone: ZoneId): ParsedExpenseEvent =
        ParsedExpenseEvent(
            amount = amount,
            merchant = "测试商户",
            normalizedMerchant = "测试商户",
            rawText = "测试",
            l1Category = L1Category.FOOD,
            region = Region.CN,
            timestamp = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 1.0
        )
}
