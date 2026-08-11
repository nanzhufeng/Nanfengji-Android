package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengAiSettingsPresentationContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/NanfengAiSettingsScreen.kt"
    ).readText()

    @Test
    fun serviceMenuUsesTheSameTwoEntryStructureAsNanfengBazi() {
        assertTrue(source.contains("\"AI 模型服务\""))
        assertTrue(source.contains("AiServiceMenuEntry("))
        assertTrue(source.contains("title = \"模型设置\""))
        assertTrue(source.contains("title = \"调用记录\""))
        assertTrue(source.contains("Column(modifier = modifier)"))
        assertTrue(source.contains(".weight(1f)"))
        assertTrue(source.contains("contentAlignment = Alignment.Center"))
        assertTrue(source.contains("RoundedCornerShape(24.dp)"))
        assertTrue(source.contains("shadowElevation = 16.dp"))
        assertTrue(source.contains("Icons.Filled.Close"))
    }

    @Test
    fun modelSettingsDialogCopiesTheBaziProviderAndModelPickerStructure() {
        assertTrue(source.contains("Text(\"AI 模型设置\""))
        assertTrue(source.contains("ScreenshotAiModelPresets.configurableProviderIds.forEach"))
        assertTrue(source.contains("BaziGold.copy(alpha = 0.16f)"))
        assertTrue(source.contains("Text(\"启用 \${providerId.displayName}\")"))
        assertTrue(source.contains("Text(\"模型\""))
        assertTrue(source.contains("Icons.Filled.KeyboardArrowDown"))
        assertTrue(source.contains("DropdownMenu("))
        assertTrue(source.contains("color = style.container"))
        assertTrue(source.contains("aiModelVendorStyle(preset)"))
        assertTrue(source.contains("widthIn(min = 4.dp, max = 4.dp)"))
        assertTrue(source.contains("R.drawable.ic_visibility"))
        assertTrue(source.contains("R.drawable.ic_visibility_off"))
        assertFalse(source.contains("自定义模型"))
        assertFalse(source.contains("自定义接口地址"))
    }

    @Test
    fun usageHistoryAndCorrectionLearningAreBothPreserved() {
        assertTrue(source.contains("AiUsageHistoryDialog("))
        assertTrue(source.contains("Text(\"仅记录模型、用量和运行状态\""))
        assertTrue(source.contains("Text(\"暂无 AI 调用记录\""))
        assertTrue(source.contains("AiLedgerLearningSection("))
        assertTrue(source.contains("Text(\"修正学习\""))
        assertTrue(source.contains("onLearningProviderChange"))
        assertTrue(source.contains("仅处理开启后保存的自动截图修正"))
    }
}
