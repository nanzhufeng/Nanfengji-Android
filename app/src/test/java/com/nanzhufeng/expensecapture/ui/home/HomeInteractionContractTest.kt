package com.nanzhufeng.expensecapture.ui.home

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeInteractionContractTest {
    private val homeSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt"
    ).readText()
    private val calendarSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt"
    ).readText()
    private val calendarDataSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarData.kt"
    ).readText()

    @Test
    fun spendingSummariesFollowTimeOrderAndKeepIndependentLedgerFilters() {
        val expected = listOf(
            "今天消费" to "LedgerDateFilter.TODAY",
            "本周消费" to "LedgerDateFilter.WEEK",
            "本月消费" to "LedgerDateFilter.MONTH",
            "本年消费" to "LedgerDateFilter.YEAR"
        )
        val titlePositions = expected.map { (title, _) ->
            homeSource.indexOf("title = \"$title\"")
        }

        assertTrue("首页统计卡片必须全部存在", titlePositions.all { it >= 0 })
        assertTrue("首页统计卡片必须按今天、本周、本月、本年排列", titlePositions.zipWithNext().all { (a, b) -> a < b })
        expected.forEachIndexed { index, (_, filter) ->
            val sectionEnd = titlePositions.getOrNull(index + 1)?.takeIf { it > titlePositions[index] }
                ?: homeSource.length
            val section = homeSource.substring(titlePositions[index], sectionEnd)
            assertTrue("每张统计卡片必须保留独立流水入口 $filter", section.contains(filter))
        }
    }

    @Test
    fun spendingCardsUseDedicatedHomeSpendingNavigation() {
        assertTrue(homeSource.contains("onOpenHomeSpendingLedger(LedgerDateFilter.TODAY)"))
        assertTrue(homeSource.contains("onOpenHomeSpendingLedger(LedgerDateFilter.WEEK)"))
        assertTrue(homeSource.contains("onOpenHomeSpendingLedger(LedgerDateFilter.MONTH)"))
    }

    @Test
    fun spendingSummariesUseTheSharedPanelWithFourIndependentItems() {
        assertTrue("首页统计必须复用共享面板", homeSource.contains("GroupedActionCard("))
        assertEquals(4, Regex("GroupedActionItem\\(").findAll(homeSource).count())
        assertTrue("首页不得继续维护私有面板", !homeSource.contains("private fun SpendStatsPanel("))
        assertTrue("首页不得继续维护私有单元格", !homeSource.contains("private fun SpendStatCell("))
        assertTrue("业务页不得绕过共享单元格", !homeSource.contains("GroupedActionCell("))
    }

    @Test
    fun calendarBlanksAndDatesShareTheSameSquareCellContract() {
        assertTrue(
            "日历日期格必须声明统一正方形比例",
            calendarSource.contains("internal const val CalendarTileAspectRatio = 1f")
        )
        assertEquals(
            "空白日期格和有效日期格必须复用同一比例",
            2,
            Regex("aspectRatio\\(CalendarTileAspectRatio\\)").findAll(calendarSource).count()
        )
    }

    @Test
    fun spendingCalendarUsesOneCyclePolicyForRangesTitlesAndNavigation() {
        assertTrue(calendarDataSource.contains("object SpendingCalendarCyclePolicy"))
        assertTrue(calendarDataSource.contains("SpendingCalendarCyclePolicy.monthStarts(anchorDate)"))
        assertTrue(calendarDataSource.contains("SpendingCalendarCyclePolicy.years(anchorDate)"))
        assertTrue(calendarSource.contains("SpendingCalendarCyclePolicy.title(granularity, anchorDate)"))
        assertTrue(calendarSource.contains("SpendingCalendarCyclePolicy.visibleRange(granularity, anchorDate)"))
        assertTrue(calendarSource.contains("SpendingCalendarCyclePolicy.previousAnchor(granularity, anchorDate)"))
        assertTrue(calendarSource.contains("SpendingCalendarCyclePolicy.nextAnchor(granularity, anchorDate)"))
        assertFalse(calendarDataSource.contains("(1..12).map"))
        assertFalse(calendarDataSource.contains("(-5..4).map"))
        assertFalse(calendarSource.contains("anchorDate.year - 5"))
        assertFalse(calendarSource.contains("anchorDate.year + 4"))
    }

    @Test
    fun homeAndCalendarConsumeStructuredReadStateInsteadOfExpenseEntities() {
        assertTrue(homeSource.contains("HomeUiState"))
        assertFalse(homeSource.contains("CapturePanelUiState"))
        assertFalse(homeSource.contains("state.expenses"))
        assertFalse(homeSource.contains("List<ExpenseEntity>"))
        assertFalse(calendarSource.contains("expenses: List<ExpenseEntity>"))
        assertTrue(calendarSource.contains("dailyAmounts: Map<LocalDate, Double>"))
    }

    @Test
    fun skinArtworkDoesNotCreateASecondInteractionOrNavigationPath() {
        assertTrue(homeSource.contains("AppSkinHeaderArtwork(recipe"))
        assertFalse(homeSource.contains("when (skin)"))
        assertFalse(homeSource.contains("when (LocalAppSkin"))
        assertEquals(4, Regex("GroupedActionItem\\(").findAll(homeSource).count())
    }

    @Test
    fun amountAndPercentageUseASecondaryAccentDistinctFromTimeGranularity() {
        val displayModeSection = calendarSource.substringAfter("private fun DisplayModeGroup(")
            .substringBefore("private fun GroupSurface(")
        val granularitySection = calendarSource.substringAfter("private fun GranularityGroup(")
            .substringBefore("private fun TextSegment(")

        assertTrue(displayModeSection.contains("colors.secondaryAccent"))
        assertFalse(displayModeSection.contains("colors.primaryAccent"))
        assertTrue(granularitySection.contains("colors.primaryAccent"))
    }

    @Test
    fun homeWhiteCardsUseTheSameBrightCarrierAsTheSpendingCalendar() {
        val overviewSource = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt"
        ).readText()
        val monthlySection = homeSource.substringAfter("private fun MonthlyDailySpendCard(")
            .substringBefore("private fun buildMonthlyDailySpend(")

        assertTrue(overviewSource.contains("containerColor = colors.calendarSurface"))
        assertTrue(monthlySection.contains("containerColor = colors.calendarSurface"))
        assertTrue(monthlySection.contains("colors.calendarSurface"))
    }

    @Test
    fun allHomeRelativeDateTextConsumesTheObservedUiDate() {
        val overviewSection = homeSource.substringAfter("private fun HomeSpendingOverview(")
            .substringBefore("internal data class HomeSpendingRangeLabels")
        val monthlySection = homeSource.substringAfter("private fun MonthlyDailySpendCard(")
            .substringBefore("private fun MonthAxisLabel(")
        val monthlyBuilder = homeSource.substringAfter("private fun buildMonthlyDailySpend(")

        assertTrue(overviewSection.contains("state.currentDate"))
        assertFalse(overviewSection.contains("LocalDate.now()"))
        assertTrue(monthlySection.contains("currentDate: LocalDate"))
        assertFalse(monthlySection.contains("LocalDate.now()"))
        assertTrue(monthlyBuilder.contains("currentDate: LocalDate"))
        assertFalse(monthlyBuilder.contains("LocalDate.now()"))
    }
}
