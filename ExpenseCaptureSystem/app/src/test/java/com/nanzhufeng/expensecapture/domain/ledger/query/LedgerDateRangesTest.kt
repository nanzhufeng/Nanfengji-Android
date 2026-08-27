package com.nanzhufeng.expensecapture.domain.ledger.query

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerDateRangesTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 7, 15)

    @Test
    fun allHasNoDateBounds() {
        val range = LedgerDateRanges.resolve(LedgerRangePreset.ALL, today, shanghai)

        assertNull(range.startInclusive)
        assertNull(range.endExclusive)
    }

    @Test
    fun todayUsesAHalfOpenLocalDay() {
        val range = LedgerDateRanges.resolve(LedgerRangePreset.TODAY, today, shanghai)

        assertEquals(today.startMillis(shanghai), range.startInclusive)
        assertEquals(today.plusDays(1).startMillis(shanghai), range.endExclusive)
    }

    @Test
    fun weekStartsOnMondayAndEndsAtNextMonday() {
        val range = LedgerDateRanges.resolve(LedgerRangePreset.WEEK, today, shanghai)
        val monday = LocalDate.of(2026, 7, 13)

        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(monday.startMillis(shanghai), range.startInclusive)
        assertEquals(monday.plusWeeks(1).startMillis(shanghai), range.endExclusive)
    }

    @Test
    fun monthAndYearUseNextPeriodAsExclusiveEnd() {
        val month = LedgerDateRanges.resolve(LedgerRangePreset.MONTH, today, shanghai)
        val year = LedgerDateRanges.resolve(LedgerRangePreset.YEAR, today, shanghai)

        assertEquals(LocalDate.of(2026, 7, 1).startMillis(shanghai), month.startInclusive)
        assertEquals(LocalDate.of(2026, 8, 1).startMillis(shanghai), month.endExclusive)
        assertEquals(LocalDate.of(2026, 1, 1).startMillis(shanghai), year.startInclusive)
        assertEquals(LocalDate.of(2027, 1, 1).startMillis(shanghai), year.endExclusive)
    }

    @Test
    fun customEndDateIsInclusiveForTheUserAndExclusiveForTheQuery() {
        val range = LedgerDateRanges.resolve(
            preset = LedgerRangePreset.CUSTOM,
            today = today,
            zoneId = shanghai,
            customStart = LocalDate.of(2025, 12, 31),
            customEnd = LocalDate.of(2026, 1, 2)
        )

        assertEquals(LocalDate.of(2025, 12, 31).startMillis(shanghai), range.startInclusive)
        assertEquals(LocalDate.of(2026, 1, 3).startMillis(shanghai), range.endExclusive)
    }

    @Test
    fun customRangeKeepsMissingSidesOpen() {
        val startOnly = LedgerDateRanges.resolve(
            LedgerRangePreset.CUSTOM,
            today,
            shanghai,
            customStart = LocalDate.of(2026, 2, 1)
        )
        val endOnly = LedgerDateRanges.resolve(
            LedgerRangePreset.CUSTOM,
            today,
            shanghai,
            customEnd = LocalDate.of(2026, 2, 28)
        )

        assertEquals(LocalDate.of(2026, 2, 1).startMillis(shanghai), startOnly.startInclusive)
        assertNull(startOnly.endExclusive)
        assertNull(endOnly.startInclusive)
        assertEquals(LocalDate.of(2026, 3, 1).startMillis(shanghai), endOnly.endExclusive)
    }

    @Test
    fun dayBoundsRespectZoneTransitionsInsteadOfAssumingTwentyFourHours() {
        val newYork = ZoneId.of("America/New_York")
        val daylightSavingStart = LocalDate.of(2026, 3, 8)
        val range = LedgerDateRanges.resolve(LedgerRangePreset.TODAY, daylightSavingStart, newYork)

        assertEquals(
            Duration.ofHours(23).toMillis(),
            requireNotNull(range.endExclusive) - requireNotNull(range.startInclusive)
        )
    }

    private fun LocalDate.startMillis(zoneId: ZoneId): Long =
        atStartOfDay(zoneId).toInstant().toEpochMilli()
}
