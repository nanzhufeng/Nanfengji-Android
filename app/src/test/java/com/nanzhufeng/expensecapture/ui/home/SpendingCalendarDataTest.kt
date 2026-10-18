package com.nanzhufeng.expensecapture.ui.home

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendingCalendarDataTest {
    @Test
    fun dayItemsUseStructuredDailyAmountsInSelectedMonth() {
        val result = SpendingCalendarAggregator.items(
            dailyAmounts = amounts("2026-07-01" to 20.0, "2026-06-30" to 99.0),
            granularity = SpendingCalendarGranularity.DAY,
            anchorDate = LocalDate.of(2026, 7, 10)
        )

        assertEquals(31, result.size)
        assertEquals(20.0, result.items.first().amount, 0.001)
        assertEquals(0.0, result.items[1].amount, 0.001)
        assertEquals(20.0, result.total, 0.001)
    }

    @Test
    fun weekItemsKeepOnlyDaysInsideSelectedMonth() {
        val result = SpendingCalendarAggregator.items(
            dailyAmounts = amounts("2026-06-29" to 50.0, "2026-07-01" to 20.0, "2026-07-05" to 10.0),
            granularity = SpendingCalendarGranularity.WEEK,
            anchorDate = LocalDate.of(2026, 7, 10)
        )

        assertEquals(30.0, result.items.first().amount, 0.001)
        assertEquals(30.0, result.total, 0.001)
        assertEquals("第1周", result.items.first().label)
    }

    @Test
    fun monthItemsUseFebruaryToNextJanuaryAndPercentagesUseVisibleTotal() {
        val result = SpendingCalendarAggregator.items(
            dailyAmounts = amounts(
                "2026-01-01" to 999.0,
                "2026-02-01" to 25.0,
                "2026-07-12" to 75.0,
                "2027-01-15" to 100.0
            ),
            granularity = SpendingCalendarGranularity.MONTH,
            anchorDate = LocalDate.of(2026, 7, 10)
        )

        assertEquals(12, result.size)
        assertEquals(100.0, result.items.sumOf { it.percentage }, 0.001)
        assertEquals("2月", result.items.first().label)
        assertEquals(LocalDate.of(2026, 2, 1), result.items.first().startDate)
        assertEquals("1月", result.items.last().label)
        assertEquals(LocalDate.of(2027, 1, 31), result.items.last().endDate)
        assertEquals(25.0, result.items.first().amount, 0.001)
        assertEquals(75.0, result.items[5].amount, 0.001)
        assertEquals(100.0, result.items.last().amount, 0.001)
        assertEquals(200.0, result.total, 0.001)
    }

    @Test
    fun januaryBelongsToTheCycleThatStartedThePreviousFebruary() {
        val range = SpendingCalendarCyclePolicy.visibleRange(
            SpendingCalendarGranularity.MONTH,
            LocalDate.of(2026, 1, 10)
        )

        assertEquals(LocalDate.of(2025, 2, 1), range.startDate)
        assertEquals(LocalDate.of(2026, 1, 31), range.endDate)
        assertEquals(
            "2025年2月-2026年1月",
            SpendingCalendarCyclePolicy.title(SpendingCalendarGranularity.MONTH, LocalDate.of(2026, 1, 10))
        )
    }

    @Test
    fun emptyItemsHaveZeroPercentages() {
        val result = SpendingCalendarAggregator.items(
            emptyMap(),
            SpendingCalendarGranularity.MONTH,
            LocalDate.of(2026, 7, 10)
        )

        assertTrue(result.items.all { it.percentage == 0.0 })
    }

    @Test
    fun yearItemsUseSevenToSixAsTheStableTenYearWindow() {
        val result = SpendingCalendarAggregator.items(
            dailyAmounts = amounts(
                "2016-12-31" to 999.0,
                "2017-01-01" to 20.0,
                "2026-07-01" to 80.0,
                "2027-01-01" to 999.0
            ),
            granularity = SpendingCalendarGranularity.YEAR,
            anchorDate = LocalDate.of(2026, 7, 10)
        )

        assertEquals(10, result.size)
        assertEquals("2017年", result.items.first().label)
        assertEquals("2026年", result.items.last().label)
        assertEquals(20.0, result.items.first().amount, 0.001)
        assertEquals(80.0, result.items.last().amount, 0.001)
        assertEquals(100.0, result.items.sumOf { it.percentage }, 0.001)
        assertEquals(
            "2017-2026年",
            SpendingCalendarCyclePolicy.title(SpendingCalendarGranularity.YEAR, LocalDate.of(2026, 7, 10))
        )
    }

    @Test
    fun yearCycleSwitchesAtTheStartOfASevenYear() {
        assertEquals(
            SpendingCalendarDateRange(LocalDate.of(2017, 1, 1), LocalDate.of(2026, 12, 31)),
            SpendingCalendarCyclePolicy.visibleRange(
                SpendingCalendarGranularity.YEAR,
                LocalDate.of(2026, 12, 31)
            )
        )
        assertEquals(
            SpendingCalendarDateRange(LocalDate.of(2027, 1, 1), LocalDate.of(2036, 12, 31)),
            SpendingCalendarCyclePolicy.visibleRange(
                SpendingCalendarGranularity.YEAR,
                LocalDate.of(2027, 1, 1)
            )
        )
    }

    @Test
    fun cycleNavigationUsesTheSamePolicyAsTitlesAndRanges() {
        val anchor = LocalDate.of(2026, 7, 10)

        assertEquals(
            LocalDate.of(2025, 7, 10),
            SpendingCalendarCyclePolicy.previousAnchor(SpendingCalendarGranularity.MONTH, anchor)
        )
        assertEquals(
            LocalDate.of(2036, 7, 10),
            SpendingCalendarCyclePolicy.nextAnchor(SpendingCalendarGranularity.YEAR, anchor)
        )
    }

    @Test
    fun barScaleKeepsCrossMonthHeightOrderingWithoutExtremeCompression() {
        val tiny = SpendingBarScale.visualRatio(22.0)
        val twoHundred = SpendingBarScale.visualRatio(200.0)
        val small = SpendingBarScale.visualRatio(189.0)
        val medium = SpendingBarScale.visualRatio(842.0)
        val large = SpendingBarScale.visualRatio(3_146.0)
        val highAmount = SpendingBarScale.visualRatio(2_733.70)
        val veryHighAmount = SpendingBarScale.visualRatio(7_279.60)

        assertEquals(0.0, SpendingBarScale.visualRatio(0.0), 0.0)
        assertTrue(twoHundred > tiny * 2.0)
        assertTrue(tiny < 0.10)
        assertTrue(small < medium)
        assertTrue(medium < large)
        assertTrue(large < 1.0)
        assertTrue(veryHighAmount - highAmount > 0.30)
    }

    @Test
    fun chartAxisLabelMatchesTheSelectedGranularity() {
        val day = SpendingPeriodItem("14", LocalDate.of(2025, 8, 14), LocalDate.of(2025, 8, 14), 22.0, 1.0)
        val week = SpendingPeriodItem("第3周", LocalDate.of(2025, 8, 11), LocalDate.of(2025, 8, 17), 22.0, 1.0)
        val month = SpendingPeriodItem("6月", LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30), 22.0, 1.0)
        val year = SpendingPeriodItem("2025年", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 22.0, 1.0)

        assertEquals("14", SpendingChartAxisLabel.forItem(day, SpendingCalendarGranularity.DAY))
        assertEquals("第3周", SpendingChartAxisLabel.forItem(week, SpendingCalendarGranularity.WEEK))
        assertEquals("6月", SpendingChartAxisLabel.forItem(month, SpendingCalendarGranularity.MONTH))
        assertEquals("2025年", SpendingChartAxisLabel.forItem(year, SpendingCalendarGranularity.YEAR))
    }

    @Test
    fun barScaleUsesANiceDynamicAxisForTheCurrentPeriod() {
        assertEquals(10_000.0, SpendingBarScale.axisMaximum(7_279.60), 0.001)
        assertEquals(25_000.0, SpendingBarScale.axisMaximum(19_000.0), 0.001)
        assertEquals(200_000.0, SpendingBarScale.axisMaximum(159_000.0), 0.001)

        val axisMaximum = SpendingBarScale.axisMaximum(3_146.0)
        assertTrue(SpendingBarScale.visualRatio(200.0, axisMaximum) > SpendingBarScale.visualRatio(22.0, axisMaximum) * 2.0)
        assertTrue(SpendingBarScale.visualRatio(3_146.0, axisMaximum) < 1.0)
    }

    @Test
    fun detailRangeKeepsTheExactCalendarTileBoundaries() {
        val item = SpendingPeriodItem(
            label = "week",
            startDate = LocalDate.of(2025, 8, 11),
            endDate = LocalDate.of(2025, 8, 17),
            amount = 22.0,
            percentage = 1.0
        )

        assertEquals(
            SpendingCalendarDetailRange(LocalDate.of(2025, 8, 11), LocalDate.of(2025, 8, 17)),
            item.detailRange()
        )
    }

    @Test
    fun calendarUiStateKeepsHistoryUntilBottomNavigationExplicitlyResetsIt() {
        val state = SpendingCalendarUiState(LocalDate.of(2026, 7, 11))
        state.granularity = SpendingCalendarGranularity.MONTH
        state.anchorDate = LocalDate.of(2023, 10, 4)
        state.displayMode = SpendingDisplayMode.PERCENTAGE

        assertEquals(SpendingCalendarGranularity.MONTH, state.granularity)
        assertEquals(LocalDate.of(2023, 10, 4), state.anchorDate)
        assertEquals(SpendingDisplayMode.PERCENTAGE, state.displayMode)

        state.resetToDefaults(LocalDate.of(2026, 7, 11))

        assertEquals(SpendingCalendarGranularity.DAY, state.granularity)
        assertEquals(LocalDate.of(2026, 7, 11), state.anchorDate)
        assertEquals(SpendingDisplayMode.AMOUNT, state.displayMode)
    }

    @Test
    fun calendarUiStateSnapshotRestoresTheVisiblePeriodAndSelection() {
        val selected = SpendingPeriodItem(
            label = "6月",
            startDate = LocalDate.of(2025, 6, 1),
            endDate = LocalDate.of(2025, 6, 30),
            amount = 1_234.56,
            percentage = 42.5
        )
        val state = SpendingCalendarUiState(LocalDate.of(2026, 7, 11)).apply {
            visual = SpendingVisual.BAR_CHART
            granularity = SpendingCalendarGranularity.MONTH
            displayMode = SpendingDisplayMode.PERCENTAGE
            anchorDate = LocalDate.of(2025, 6, 11)
            selectedItem = selected
        }

        val restored = SpendingCalendarUiState.restore(state.snapshot())

        assertEquals(SpendingVisual.BAR_CHART, restored.visual)
        assertEquals(SpendingCalendarGranularity.MONTH, restored.granularity)
        assertEquals(SpendingDisplayMode.PERCENTAGE, restored.displayMode)
        assertEquals(LocalDate.of(2025, 6, 11), restored.anchorDate)
        assertEquals(selected, restored.selectedItem)
    }

    @Test
    fun selectingDateClearsTheOldTileSelectionWithoutResettingTheViewConfiguration() {
        val selected = SpendingPeriodItem(
            label = "7月",
            startDate = LocalDate.of(2026, 7, 1),
            endDate = LocalDate.of(2026, 7, 31),
            amount = 34.10,
            percentage = 100.0
        )
        val state = SpendingCalendarUiState(LocalDate.of(2026, 7, 11)).apply {
            visual = SpendingVisual.BAR_CHART
            granularity = SpendingCalendarGranularity.MONTH
            displayMode = SpendingDisplayMode.PERCENTAGE
            selectedItem = selected
        }

        state.selectDate(LocalDate.of(2024, 2, 29))

        assertEquals(LocalDate.of(2024, 2, 29), state.anchorDate)
        assertNull(state.selectedItem)
        assertEquals(SpendingVisual.BAR_CHART, state.visual)
        assertEquals(SpendingCalendarGranularity.MONTH, state.granularity)
        assertEquals(SpendingDisplayMode.PERCENTAGE, state.displayMode)
    }

    @Test
    fun datePickerUtcMillisRoundTripKeepsMonthStartAndLeapDay() {
        listOf(
            LocalDate.of(2026, 7, 1),
            LocalDate.of(2024, 2, 29)
        ).forEach { date ->
            assertEquals(date, datePickerUtcMillisToLocalDate(date.toDatePickerUtcMillis()))
        }
    }

    @Test
    fun dayGridRowsFollowTheVisibleMonthInsteadOfAlwaysReservingSixWeeks() {
        fun rowsFor(date: LocalDate): Int {
            val result = SpendingCalendarAggregator.items(
                dailyAmounts = emptyMap(),
                granularity = SpendingCalendarGranularity.DAY,
                anchorDate = date
            )
            return spendingCalendarRowCount(result.items, SpendingCalendarGranularity.DAY)
        }

        assertEquals(5, rowsFor(LocalDate.of(2026, 10, 18)))
        assertEquals(6, rowsFor(LocalDate.of(2026, 3, 18)))
    }

    @Test
    fun monthGridRowsUseFourColumns() {
        val result = SpendingCalendarAggregator.items(
            dailyAmounts = emptyMap(),
            granularity = SpendingCalendarGranularity.MONTH,
            anchorDate = LocalDate.of(2026, 10, 18)
        )

        assertEquals(4, spendingCalendarColumnCount(SpendingCalendarGranularity.MONTH))
        assertEquals(3, spendingCalendarRowCount(result.items, SpendingCalendarGranularity.MONTH))
    }

    private fun amounts(vararg values: Pair<String, Double>): Map<LocalDate, Double> =
        values.associate { (date, amount) -> LocalDate.parse(date) to amount }
}
