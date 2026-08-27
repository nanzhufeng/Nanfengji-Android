package com.nanzhufeng.expensecapture.ui.home

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSpendingRangeLabelsTest {
    @Test
    fun fourHomeCardsShowConcreteYearMonthDayRanges() {
        val labels = homeSpendingRangeLabels(today = LocalDate.of(2026, 7, 19))

        assertEquals("2026年7月19日", labels.today)
        assertEquals("2026年7月13日—2026年7月19日", labels.week)
        assertEquals("2026年7月1日—2026年7月31日", labels.month)
        assertEquals("2026年1月1日—2026年12月31日", labels.year)
        assertEquals("7月19日", labels.compactToday)
        assertEquals("7/13—7/19", labels.compactWeek)
        assertEquals("2026年7月", labels.compactMonth)
        assertEquals("2026年", labels.compactYear)
    }
}
