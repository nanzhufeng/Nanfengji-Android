package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerFilterAssemblyContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
    ).readText()

    @Test
    fun ledgerKeepsFourBusinessFiltersAndDelegatesRendering() {
        val bar = source.substringAfter("private fun LedgerBottomFilterBar(")
            .substringBefore("private fun LedgerFilterSheet(")
        assertEquals(4, Regex("FilterBarItemSpec\\(").findAll(bar).count())
        listOf(
            "LedgerSheet.TIME",
            "LedgerSheet.CATEGORY",
            "LedgerSheet.SOURCE",
            "LedgerSheet.MORE"
        ).forEach { assertTrue("缺少 $it", bar.contains(it)) }
        assertTrue(source.contains("SelectionSheetOption("))
        assertFalse(source.contains("private fun BottomFilterItem("))
        assertFalse(source.contains("private fun SheetOption("))
        assertFalse(source.contains("private fun filterChipSurface("))
        assertFalse(source.contains("private fun tintedListSurface("))
        assertFalse(source.contains("private fun tintedListBorder("))
    }
}
