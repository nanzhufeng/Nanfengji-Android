package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToLong

data class ImageImportDayReconciliation(
    val date: LocalDate,
    val expectedCents: Long,
    val parsedCents: Long,
    val parsedCount: Int
) {
    val differenceCents: Long get() = expectedCents - parsedCents
}

object ImageImportDailyReconciliation {
    fun from(
        expectedDayTotals: Map<LocalDate, Long>,
        events: List<ParsedExpenseEvent>,
        zoneId: ZoneId
    ): List<ImageImportDayReconciliation> {
        val parsedByDay = events.groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zoneId).toLocalDate()
        }
        return expectedDayTotals.toSortedMap().map { (date, expectedCents) ->
            val parsed = parsedByDay[date].orEmpty()
            ImageImportDayReconciliation(
                date = date,
                expectedCents = expectedCents,
                parsedCents = parsed.sumOf { event -> (event.amount * 100).roundToLong() },
                parsedCount = parsed.size
            )
        }
    }
}
