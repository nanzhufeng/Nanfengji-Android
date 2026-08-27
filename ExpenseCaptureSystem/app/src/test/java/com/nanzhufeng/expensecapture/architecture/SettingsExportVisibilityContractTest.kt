package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsExportVisibilityContractTest {
    @Test
    fun expandedExportActionsStayInScrollableContentWithNavigationClearance() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()
        val dataSection = source.substringAfter("private fun SettingsDataSection(")
            .substringBefore("private fun ExportActionsPanel(")

        assertTrue(dataSection.contains("if (exportPanelVisible)"))
        assertTrue(dataSection.contains("ExportActionsPanel("))
        assertTrue(source.contains("contentPadding = PaddingValues(bottom = SettingsBottomContentInset)"))
        assertTrue(source.contains("SettingsBottomContentInset = MainBottomNavigationContentInset + 38.dp"))
        assertTrue("不得按设置项数量硬编码滚动位置", !source.contains("animateScrollToItem"))
        assertTrue("不得为展开面板保留延时滚动回调", !source.contains("onExportPanelExpanded"))
    }
}
