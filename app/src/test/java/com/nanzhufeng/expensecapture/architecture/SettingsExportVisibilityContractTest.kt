package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsExportVisibilityContractTest {
    @Test
    fun expandedExportActionsMoveAboveTheFloatingNavigation() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()

        assertTrue(source.contains("settingsListState.animateScrollToItem"))
        assertTrue(source.contains("onExportPanelExpanded"))
        assertTrue(source.contains("contentPadding = PaddingValues(bottom = 112.dp)"))
    }
}
