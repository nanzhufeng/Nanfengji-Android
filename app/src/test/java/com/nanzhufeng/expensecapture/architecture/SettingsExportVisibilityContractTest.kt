package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsExportVisibilityContractTest {
    @Test
    fun exportActionsLiveInTheirOwnScrollablePageWithNavigationClearance() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()
        val dataSection = source.substringAfter("private fun SettingsDataSection(")
            .substringBefore("private fun SettingsExportScreen(")

        assertTrue(dataSection.contains("onClick = onOpenExport"))
        assertTrue(!dataSection.contains("ExportActionsPanel("))
        assertTrue(!source.contains("exportPanelVisible"))
        assertTrue(source.contains("page = SettingsPage.EXPORT"))
        assertTrue(source.contains("SettingsPage.EXPORT ->"))
        val page = source.substringAfter("private fun SettingsExportScreen(").substringBefore("private fun ExportActionsPanel(")
        assertTrue(page.contains("SecondaryPageHeader(title = \"导入与导出\""))
        assertTrue(page.contains(".verticalScroll(rememberScrollState())"))
        assertTrue(page.contains("bottom = SettingsBottomContentInset"))
        assertTrue(page.contains("ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage, operationProgressMessage)"))
        assertTrue(source.contains("contentPadding = PaddingValues(bottom = SettingsBottomContentInset)"))
        assertTrue(source.contains("SettingsBottomContentInset = 24.dp"))
        assertTrue("不得按设置项数量硬编码滚动位置", !source.contains("animateScrollToItem"))
        assertTrue("不得为展开面板保留延时滚动回调", !source.contains("onExportPanelExpanded"))
    }
}
