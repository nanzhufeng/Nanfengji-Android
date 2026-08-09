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
    fun providerConfigurationOpensInOneDialogInsteadOfExpandingIntoThePage() {
        assertTrue(source.contains("var editingProviderName by rememberSaveable"))
        assertTrue(source.contains("AiProviderOverviewCard("))
        assertTrue(source.contains("AiProviderConfigDialog("))
        assertTrue(source.contains("Dialog("))
        assertTrue(source.contains("editingProviderId?.let { providerId ->"))
        assertTrue(source.contains("onConfigure = { providerId -> editingProviderName = providerId.name }"))
        assertTrue(source.contains("ScreenshotAiModelPresets.configurableProviderIds.forEach { providerId ->"))
        assertFalse("不存在的南枫 AI 不能出现在可配置服务入口", source.contains("ScreenshotAiProviderId.entries.forEach"))
        assertFalse("配置表单不能继续直接插入主页面", source.contains("item(key = \"editor-"))
        assertFalse(
            "四个供应商不能各自同时渲染一套完整表单",
            source.contains("ScreenshotAiProviderId.entries.forEach { providerId ->\n            val config = configs.getValue(providerId)\n            item")
        )
    }

    @Test
    fun overviewUsesCardsAndTheConfigurationHasStableSections() {
        assertTrue(source.contains("modifier = Modifier.fillMaxWidth().padding(18.dp)"))
        assertTrue(source.contains("verticalArrangement = Arrangement.spacedBy(12.dp)"))
        assertTrue(source.contains("bottom = SettingsBottomContentInset"))
        assertTrue(source.contains("AiSettingsSection("))
        assertTrue(source.contains("title = \"连接状态\""))
        assertTrue(source.contains("title = \"模型能力\""))
        assertTrue(source.contains("title = \"访问凭据\""))
        assertTrue(source.contains("title = \"高级选项\""))
        assertTrue(source.contains("Text(\"调用记录\""))
        assertTrue(source.contains("usageHistory.collectAsState"))
        assertTrue(source.contains("itemsIndexed("))
        assertTrue(source.contains("完整历史 · 共 \$count 条"))
        assertTrue(source.contains("yyyy-MM-dd HH:mm:ss"))
        assertTrue(source.contains("toAiUsageMeteringText"))
        assertTrue(source.contains("alternateSurface"))
        assertTrue(source.contains("\"screenshot_capture\" -> \"截图订单识别\""))
        assertFalse("调用记录不能再截断为五条", source.contains("usageRows.take(5)"))
        assertTrue(source.contains("border = BorderStroke("))
        assertTrue(source.contains("color = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)"))
        assertTrue(source.contains("focusedContainerColor = MaterialTheme.colorScheme.surface"))
        assertTrue(source.contains("保存并关闭"))
        assertFalse("AI 页面不应再保留占位的底部返回大按钮", source.contains("Text(\"返回设置\")"))
    }

    @Test
    fun modelSelectionUsesAnOnDemandPickerBeforeCustomTextInput() {
        assertTrue(source.contains("AiOptionPickerDialog("))
        assertTrue(source.contains("AiConfigSelectionRow("))
        assertTrue(source.contains("自定义模型"))
        assertTrue(source.contains("当前使用"))
        assertTrue(source.contains("savedApiKey: String"))
        assertTrue(source.contains("value = apiKey"))
        assertTrue(source.contains("R.drawable.ic_visibility"))
        assertTrue(source.contains("R.drawable.ic_visibility_off"))
        assertFalse("模型预设不能在配置弹窗内常驻铺开", source.contains("AiModelPresetSelector("))
        assertFalse("模型输入不应再成为默认流程", source.contains("label = { Text(\"模型\") }"))
    }
}
