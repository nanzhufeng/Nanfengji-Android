package com.nanzhufeng.expensecapture.domain.ledger.query

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class LedgerRangePreset {
    ALL,
    TODAY,
    WEEK,
    MONTH,
    YEAR,
    CUSTOM
}

data class LedgerDateRange(
    val startInclusive: Long?,
    val endExclusive: Long?
)

object LedgerDateRanges {
    fun resolve(
        preset: LedgerRangePreset,
        today: LocalDate,
        zoneId: ZoneId,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): LedgerDateRange {
        val dates = when (preset) {
            LedgerRangePreset.ALL -> null to null
            LedgerRangePreset.TODAY -> today to today.plusDays(1)
            LedgerRangePreset.WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                start to start.plusWeeks(1)
            }
            LedgerRangePreset.MONTH -> {
                val start = today.withDayOfMonth(1)
                start to start.plusMonths(1)
            }
            LedgerRangePreset.YEAR -> {
                val start = today.withDayOfYear(1)
                start to start.plusYears(1)
            }
            LedgerRangePreset.CUSTOM -> customStart to customEnd?.plusDays(1)
        }
        return LedgerDateRange(
            startInclusive = dates.first?.startOfDayMillis(zoneId),
            endExclusive = dates.second?.startOfDayMillis(zoneId)
        )
    }

    private fun LocalDate.startOfDayMillis(zoneId: ZoneId): Long =
        atStartOfDay(zoneId).toInstant().toEpochMilli()
}
