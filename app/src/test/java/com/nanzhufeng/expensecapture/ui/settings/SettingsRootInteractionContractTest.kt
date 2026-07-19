package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRootInteractionContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()

    @Test
    fun rootUsesStableTaskOrderAndKeepsEveryExistingAction() {
        val root = source.substringAfter("private fun SettingsRootScreen(")
            .substringBefore("private fun ImportReportCard(")
        val titles = listOf(
            "皮肤",
            "权限与采集",
            "账本与分类",
            "导出与备份",
            "存储与诊断",
            "危险操作"
        )
        val positions = titles.map { root.indexOf("title = \"$it\"") }
        assertTrue("设置分组必须全部存在", positions.all { it >= 0 })
        assertTrue("设置分组顺序错误", positions.zipWithNext().all { (a, b) -> a < b })
        listOf(
            "onOpenSources",
            "onOpenSubscriptions",
            "onOpenCategories",
            "onExportCsv",
            "onExportXlsx",
            "onExportImage",
            "onOpenBackupRestore",
            "onClearData"
        ).forEach { assertTrue("根页面丢失动作 $it", root.contains(it)) }
        assertTrue(root.contains("SettingsLedgerAndCategorySection("))
        assertTrue(root.contains("SettingsTransferSection("))
        assertTrue(
            root.indexOf("DataMaintenanceCard(") > root.indexOf("title = \"危险操作\"")
        )
    }

    @Test
    fun sourceEntryUsesTheUnifiedAuthorizationAndImportName() {
        assertTrue(source.contains("title = \"授权与导入\""))
        assertTrue(source.contains("text = \"‹ 授权与导入\""))
    }

    @Test
    fun dangerousAndDebugActionsKeepTheirGuards() {
        assertTrue(source.contains("if (BuildConfig.DEBUG)"))
        assertTrue(source.contains("DataClearDialog("))
        assertTrue(source.contains("clearDialogVisible = true"))
        assertTrue(source.contains("onClearData(it)"))
    }

    @Test
    fun rootKeepsComfortableClearanceAboveFloatingNavigation() {
        val root = source.substringAfter("private fun SettingsRootScreen(")
            .substringBefore("private fun ImportReportCard(")
        assertTrue(root.contains("contentPadding = PaddingValues(bottom = 112.dp)"))
    }
}
