package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRootInteractionContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()
    private val sourceScreen = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsSourceScreen.kt"
    ).readText()

    @Test
    fun rootUsesStableTaskOrderAndKeepsEveryExistingAction() {
        val root = source.substringAfter("private fun SettingsRootScreen(")
            .substringBefore("private fun ImportReportCard(")
        val titles = listOf(
            "外观",
            "南枫云",
            "AI 服务",
            "记录",
            "数据",
            "高级",
            "关于"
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
        assertTrue(root.contains("SettingsRecordSection("))
        assertTrue(root.contains("SettingsDataSection("))
        assertTrue(root.contains("SettingsAdvancedSection("))
        assertTrue(root.contains("SettingsNanfengAccountSection("))
        assertTrue(root.contains("SettingsAiServiceSection("))
        assertTrue(root.contains("SettingsAboutSection("))
        assertTrue(root.contains("onOpenAbout"))
        assertTrue(root.contains("nanfengjiAboutInfo(context).versionName"))
        assertTrue("顶部皮肤选择器必须保持原入口", root.contains("SkinPickerSettingRow("))
        assertTrue("外观页必须在左上角提供字体大小标题", root.contains("title = \"字体大小\""))
        assertTrue("字体大小入口必须显示当前选择", root.contains("title = \"当前：\${selectedFontSize.displayName}\""))
        assertTrue("字体大小入口不得重复无价值说明", !root.contains("仅影响南枫记内文字"))
        assertTrue("字体大小弹层不得附带辅助小字", !source.contains("option.description"))
        assertTrue(root.contains("FontSizePickerDialog("))
        assertTrue("设置根页不得继续使用统计宫格", !root.contains("GroupedActionCard("))
        assertTrue("设置根页不得继续展示独立大卡", !root.contains("SourceEntryCard("))
    }

    @Test
    fun accountAndAiServiceAreTopLevelEntriesInsteadOfDataOrAdvancedItems() {
        val data = source.substringAfter("private fun SettingsDataSection(")
            .substringBefore("private fun ExportActionsPanel(")
        val advanced = source.substringAfter("private fun SettingsAdvancedSection(")
            .substringBefore("private fun DataClearDialog(")

        assertTrue(source.contains("title = \"Google 账号与同步\""))
        assertTrue(source.contains("title = \"AI 模型服务\""))
        assertTrue(!data.contains("nanfeng-account"))
        assertTrue(!advanced.contains("nanfeng-ai"))
    }

    @Test
    fun sourceEntryUsesTheUnifiedAuthorizationAndImportName() {
        assertTrue(source.contains("title = \"授权与导入\""))
        assertTrue(sourceScreen.contains("text = \"‹ 授权与导入\""))
    }

    @Test
    fun dangerousAndDebugActionsKeepTheirGuards() {
        assertTrue(source.contains("if (BuildConfig.DEBUG)"))
        assertTrue(source.contains("DataClearDialog("))
        assertTrue(source.contains("clearDialogVisible = true"))
        assertTrue(source.contains("onClearData(it)"))
    }

    @Test
    fun rootRemovesRedundantMetricsAndHardCodedScrollOffsets() {
        assertTrue(!source.contains("SourceMetricChip("))
        assertTrue(!source.contains("RecordEntryCardMinHeight"))
        assertTrue(!source.contains("animateScrollToItem"))
        assertTrue(!source.contains("截图主路径"))
        assertTrue(!source.contains("可追溯"))
    }

    @Test
    fun rootKeepsComfortableClearanceAboveFloatingNavigation() {
        val root = source.substringAfter("private fun SettingsRootScreen(")
            .substringBefore("private fun ImportReportCard(")
        assertTrue(root.contains("contentPadding = PaddingValues(bottom = SettingsBottomContentInset)"))
    }
}
