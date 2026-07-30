package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCurrentDateOwnershipContractTest {
    private val activity = File(
        "src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt"
    ).readText()
    private val home = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt"
    ).readText()

    @Test
    fun rootOwnsOneObservableDateForHomeAnalyticsAndLedgerRanges() {
        assertTrue(activity.contains("private val appCurrentDateClock = AppCurrentDateClock()"))
        assertTrue(activity.contains("appCurrentDateClock.monitor()"))
        assertTrue(activity.contains("appCurrentDateClock.refresh()"))
        assertTrue(
            "首页和图表必须消费同一日期流",
            Regex("currentDates = appCurrentDateClock\\.currentDate")
                .findAll(activity)
                .count() == 2
        )
        assertTrue(activity.contains("today = currentDate"))
        assertTrue(
            activity.substringAfter("LaunchedEffect(")
                .substringBefore(") {")
                .contains("currentDate") ||
                activity.contains("ledgerInteractionState.categoryFilter,\n                        currentDate")
        )
    }

    @Test
    fun homeAndLedgerDoNotRecreatePrivateRelativeDateClocks() {
        val overview = home.substringAfter("private fun HomeSpendingOverview(")
            .substringBefore("internal data class HomeSpendingRangeLabels")
        val monthly = home.substringAfter("private fun MonthlyDailySpendCard(")
            .substringBefore("private fun MonthAxisLabel(")
        val ledgerRange = activity.substringAfter("private fun ledgerDateRange(")
            .substringBefore("private fun SourceType?.toLedgerSourceSet")

        assertFalse(overview.contains("LocalDate.now()"))
        assertFalse(monthly.contains("LocalDate.now()"))
        assertFalse(ledgerRange.contains("LocalDate.now()"))
    }
}
