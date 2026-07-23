package com.nanzhufeng.expensecapture.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class SpendingCalendarFormatTest {
    @Test
    fun tileAmountsAlwaysKeepTwoDecimalsWithoutCurrencyOrAbbreviation() {
        assertEquals("5.00", formatCalendarTileAmount(5.0))
        assertEquals("34.10", formatCalendarTileAmount(34.1))
        assertEquals("2564.00", formatCalendarTileAmount(2564.0))
        assertEquals("12345.60", formatCalendarTileAmount(12_345.6))
    }

    @Test
    fun zeroSpendingLeavesTheTileAmountBlank() {
        assertEquals("", formatCalendarTileAmount(0.0))
    }

    @Test
    fun summaryKeepsCurrencyGroupingAndTwoDecimals() {
        assertEquals("¥4,909.01", formatCalendarSummaryAmount(4_909.01))
    }

    @Test
    fun weekMonthAndYearAmountsUseStableProminentTypeRegardlessOfDigitCount() {
        listOf("34.10", "2564.00", "12345.60", "172180.60").forEach { amount ->
            assertEquals(14, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.WEEK, expandedLayout = false, compactLayout = false))
            assertEquals(14, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.MONTH, expandedLayout = false, compactLayout = false))
            assertEquals(14, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.YEAR, expandedLayout = false, compactLayout = false))
            assertEquals(16, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.WEEK, expandedLayout = true, compactLayout = false))
            assertEquals(16, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.MONTH, expandedLayout = true, compactLayout = false))
            assertEquals(16, calendarTileAmountFontSize(amount, SpendingCalendarGranularity.YEAR, expandedLayout = true, compactLayout = false))
        }
    }

    @Test
    fun onlyDayTilesMayUseLengthAwareAmountSizing() {
        assertEquals(13, calendarTileAmountFontSize("34.10", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = false))
        assertEquals(11, calendarTileAmountFontSize("2564.00", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = false))
        assertEquals(9, calendarTileAmountFontSize("12345.60", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = false))
        assertEquals(12, calendarTileAmountFontSize("34.10", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = true))
        assertEquals(10, calendarTileAmountFontSize("2564.00", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = true))
        assertEquals(8, calendarTileAmountFontSize("12345.60", SpendingCalendarGranularity.DAY, expandedLayout = false, compactLayout = true))
        assertEquals(17, calendarTileAmountFontSize("34.10", SpendingCalendarGranularity.DAY, expandedLayout = true, compactLayout = false))
    }

    @Test
    fun calendarTileUsesConsistentOuterAndInnerVerticalGapRatio() {
        assertEquals(1f, CalendarTileOuterGapWeight, 0f)
        assertEquals(0.8f, CalendarTileMiddleGapWeight, 0f)
    }
}
