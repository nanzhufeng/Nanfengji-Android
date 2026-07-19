package com.nanzhufeng.expensecapture.ui.analytics

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsFilterAssemblyContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt"
    ).readText()

    @Test
    fun analyticsKeepsThreeFiltersAndTheExistingPieChart() {
        val bar = source.substringAfter("private fun ReportBottomFilterBar(")
            .substringBefore("private fun ReportFilterSheet(")
        assertEquals(3, Regex("FilterBarItemSpec\\(").findAll(bar).count())
        listOf(
            "ReportFilterSheet.RANGE",
            "ReportFilterSheet.CHART",
            "ReportFilterSheet.DIMENSION"
        ).forEach { assertTrue("缺少 $it", bar.contains(it)) }
        assertTrue(source.contains("ChartMode.PIE -> ReportCard"))
        assertTrue(source.contains("DonutChart("))
        assertTrue(source.contains("SelectionSheetOption("))
        assertFalse(source.contains("private fun ReportBottomFilterItem("))
        assertFalse(source.contains("private fun SheetOption("))
        assertFalse(source.contains("private fun filterChipSurface("))
        assertFalse(source.contains("private fun tintedListSurface("))
        assertFalse(source.contains("private fun tintedListBorder("))
    }
}
