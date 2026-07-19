package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerVisualRestraintContractTest {
    @Test
    fun ledgerFiltersUseOneSkinAccentAndSummaryAvoidsMixedAccentGradient() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt").readText()
        val filter = source.substringAfter("private fun LedgerBottomFilterBar(")
            .substringBefore("private fun LedgerFilterSheet(")
        val header = source.substringAfter("private fun LedgerHeader(")
            .substringBefore("private fun LedgerGroupCard(")

        assertTrue(filter.contains("val accent = LocalAppSkinTokens.current.primaryAccent"))
        assertFalse(filter.contains("SuishoujiColors.MistBlue"))
        assertFalse(filter.contains("SuishoujiColors.WarmOrange"))
        assertFalse(header.contains("colors.secondaryAccent.copy(alpha = 0.78f)"))
    }
}
