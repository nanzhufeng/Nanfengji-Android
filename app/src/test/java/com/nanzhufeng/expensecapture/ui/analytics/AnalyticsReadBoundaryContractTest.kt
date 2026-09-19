package com.nanzhufeng.expensecapture.ui.analytics

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsReadBoundaryContractTest {
    private val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt").readText()
    private val detailSource = File("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/ReportDetailScreen.kt").readText()

    @Test
    fun analyticsAndDetailConsumeStructuredBoundedStates() {
        assertTrue(source.contains("state: AnalyticsUiState"))
        assertTrue(detailSource.contains("state: ReportDetailUiState"))
        assertFalse(detailSource.contains("rows: List<ExpenseEntity>"))
        assertFalse(source.contains("rows: List<ExpenseEntity>"))
        assertFalse(source.contains("AnalyticsUiState.fromExpenses"))
        assertFalse(source.contains("detail.rows"))
    }

    @Test
    fun drilldownCarriesOnlyTitleAndQuery() {
        val declaration = source.substringAfter("data class ReportDrilldown(").substringBefore(")")
        assertTrue(declaration.contains("val title: String"))
        assertTrue(declaration.contains("val query: LedgerQuery"))
        assertFalse(declaration.contains("ExpenseEntity"))
        assertFalse(declaration.contains("List<"))
    }
}
