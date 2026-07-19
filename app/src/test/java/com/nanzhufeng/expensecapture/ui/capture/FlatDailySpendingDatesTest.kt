package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.viewmodel.LedgerGroupSummary
import com.nanzhufeng.expensecapture.viewmodel.LedgerUiState
import java.time.LocalDate
import java.time.ZoneId
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlatDailySpendingDatesTest {
    @Test
    fun onlyDatesWithSpendingAreShownNewestFirst() {
        val zone = ZoneId.systemDefault()
        fun summary(date: LocalDate, spending: Double) = LedgerGroupSummary(
            key = date.toString(),
            recordCount = if (spending == 0.0) 0 else 1,
            spendingCny = spending,
            outflowCny = spending,
            incomeCny = 0.0,
            startInclusive = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            endExclusive = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        )
        val state = LedgerUiState(
            groups = listOf(
                summary(LocalDate.of(2026, 7, 13), 30.0),
                summary(LocalDate.of(2026, 7, 14), 0.0),
                summary(LocalDate.of(2026, 7, 15), 18.0)
            )
        )

        assertEquals(
            listOf(LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 13)),
            flatDailyDates(state)
        )
    }

    @Test
    fun flatDailyHeaderMatchesTheRegularLedgerDateFormat() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()
        val section = source.substringAfter("private fun LedgerDateSeparator(")
            .substringBefore("private fun LazyListScope.flatDailySpendingContent(")

        assertTrue(section.contains("\${date.dayOfMonth}日 \${weekdayLabel(date.dayOfWeek)}"))
        assertFalse(section.contains("date.monthValue"))
    }

    @Test
    fun everyLedgerDateHeaderUsesOneLightweightSeparatorWithoutAWhiteCard() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()
        val regularHeader = source.substringAfter("private fun DaySectionHeader(")
            .substringBefore("private fun LedgerDateSeparator(")
        val separator = source.substringAfter("private fun LedgerDateSeparator(")
            .substringBefore("private fun LazyListScope.flatDailySpendingContent(")
        val flatHeader = source.substringAfter("private fun FlatDailySectionHeader(")
            .substringBefore("internal fun flatDailyDates(")

        assertTrue(regularHeader.contains("LedgerDateSeparator("))
        assertTrue(flatHeader.contains("LedgerDateSeparator("))
        assertTrue(separator.contains("colors.divider.copy"))
        assertFalse(separator.contains("softLayerShadow"))
        assertFalse(separator.contains("Color.White"))
        assertFalse(separator.contains(".border("))
        assertFalse(separator.contains("Brush."))
    }
}
