package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import androidx.compose.ui.graphics.Color
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengAiSettingsPresentationContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/NanfengAiSettingsScreen.kt"
    ).readText()
    private val actionGroupSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsActionGroup.kt"
    ).readText()

    @Test
    fun serviceMenuGroupsTheTwoActionsInsideOneSharedWhiteCard() {
        assertTrue(source.contains("\"AI 模型服务\""))
        assertTrue(source.contains("SettingsActionGroup("))
        assertTrue(source.contains("SettingsActionItem("))
        assertTrue(source.contains("key = \"ai-model-settings\""))
        assertTrue(source.contains("key = \"ai-usage-history\""))
        assertTrue(source.contains("title = \"模型设置\""))
        assertTrue(source.contains("title = \"调用记录\""))
        assertTrue(source.contains("Column(modifier = modifier)"))
        assertTrue(source.contains(".weight(1f)"))
        assertTrue(source.contains("contentAlignment = Alignment.Center"))
        assertFalse(source.contains("AiServiceMenuEntry("))
        assertTrue(source.contains("AiServiceDestination.MODEL_SETTINGS"))
        assertTrue(source.contains("AiServiceDestination.USAGE_HISTORY"))
    }

    @Test
    fun groupedServiceMenuUsesTheVerifiedActionGroupSurfaceAndDividerRecipe() {
        assertTrue(actionGroupSource.contains("val shape = RoundedCornerShape(18.dp)"))
        assertTrue(actionGroupSource.contains(".whiteCardShadow(shape)"))
        assertTrue(actionGroupSource.contains("CardDefaults.cardColors(containerColor = colors.calendarSurface)"))
        assertTrue(actionGroupSource.contains("colors.outline.copy(alpha = 0.72f)"))
        assertTrue(actionGroupSource.contains("colors.divider.copy(alpha = 0.72f)"))
        assertTrue(actionGroupSource.contains("CardDefaults.cardElevation(defaultElevation = 0.dp)"))
        assertFalse(actionGroupSource.contains("shadowElevation = 5.dp"))
    }

    @Test
    fun modelSettingsUsesOneSegmentedProviderModuleAndSynchronizesTheEditorBelow() {
        assertTrue(source.contains("private fun AiModelSettingsPage("))
        assertTrue(source.contains("AiSettingsPageHeader(title = \"模型设置\""))
        assertFalse(source.contains("AiModelSettingsDialog("))
        assertFalse(source.contains("Dialog(onDismissRequest"))
        assertTrue(source.contains("AiProviderSegmentedControl("))
        assertTrue(source.contains("shape = RoundedCornerShape(50.dp)"))
        assertEquals(2, Regex(Regex.escape("modifier = Modifier.fillMaxWidth().height(42.dp)")).findAll(source).count())
        assertEquals(
            2,
            Regex(Regex.escape("Row(modifier = Modifier.fillMaxSize().padding(1.dp))")).findAll(source).count()
        )
        assertTrue(source.contains("private fun AiAccentSwitch("))
        assertTrue(source.contains("checkedTrackColor = AiControlOrange"))
        assertTrue(source.contains("ButtonDefaults.buttonColors(containerColor = AiControlOrange)"))
        assertTrue(source.contains("color = if (selectedProvider) AiControlOrange else Color.Transparent"))
        assertTrue(source.contains("selectedProviderName"))
        assertTrue(source.contains("selectedProvider.displayName"))
        assertTrue(source.contains("Icons.Filled.KeyboardArrowDown"))
        assertTrue(source.contains("AiProviderModelPickerPopup("))
        assertTrue(source.contains("NanfengWhiteSelectionPopup("))
        assertTrue(source.contains("所有选择列表的唯一弹层承载入口"))
        assertFalse(source.contains("DropdownMenu("))
        assertFalse(source.contains("DropdownMenuItem("))
        assertTrue(source.contains("val maxPopupHeight = LocalConfiguration.current.screenHeightDp.dp * 0.82f"))
        assertTrue(source.contains("heightIn(max = maxPopupHeight)"))
        assertTrue(source.contains("Box(modifier = Modifier.padding(18.dp))"))
        assertFalse(source.contains("fillMaxHeight(0.86f)"))
        assertTrue(source.contains("color = style.container"))
        assertTrue(source.contains("aiModelVendorStyle(preset)"))
        assertTrue(source.contains("color = Color.White"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiOpenAiSurface"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiClaudeSurface"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiDeepSeekSurface"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiQwenSurface"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiFallbackSurface"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiDeepSeekText"))
        assertTrue(source.contains("SuishoujiColors.NanfengAiQwenText"))
        assertTrue(source.contains("widthIn(min = 4.dp, max = 4.dp)"))
        assertTrue(source.contains("R.drawable.ic_visibility"))
        assertTrue(source.contains("R.drawable.ic_visibility_off"))
        assertTrue(source.contains("Text(\"API Key\""))
        assertTrue(source.contains("providers = ScreenshotAiModelPresets.configurableProviderIds"))
        assertFalse(source.contains("AiServiceCredentialSection("))
        assertTrue(source.contains("AiLedgerLearningSection("))
        assertTrue(source.contains("Text(\"修正学习与记忆\""))
        assertTrue(source.contains("Text(\"个人分类记忆\""))
        assertTrue(source.contains("\"AI 归纳（外发）\""))
        assertTrue(source.contains("AiAccentSwitch(checked = personalMemoryEnabled"))
        assertTrue(source.contains("AiAccentSwitch(checked = enabled"))
        assertTrue(source.contains("运行状态 · \${status.userSummary()}"))
        assertFalse(source.contains("AiModelRoutingGuidance("))
        assertFalse(source.contains("自定义模型"))
        assertFalse(source.contains("自定义接口地址"))
    }

    @Test
    fun deepSeekAndZhipuModelsUseTheirCurrentVendorSurfaces() {
        val deepSeek = aiModelVendorStyle(
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).first()
        )
        val zhipu = aiModelVendorStyle(
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).first()
        )

        assertEquals(SuishoujiColors.NanfengAiDeepSeekSurface, deepSeek.container)
        assertEquals(SuishoujiColors.NanfengAiDeepSeekText, deepSeek.title)
        assertEquals(SuishoujiColors.NanfengAiFallbackSurface, zhipu.container)
        assertEquals(SuishoujiColors.NanfengAiGold.copy(alpha = 0.96f), zhipu.title)
    }

    @Test
    fun usageHistoryIsASecondLevelUsagePageAndCorrectionLearningIsStillPreserved() {
        assertTrue(source.contains("private fun AiUsageHistoryPage("))
        assertTrue(source.contains("AiSettingsPageHeader(title = \"费用与用量\""))
        assertTrue(source.contains("AiRecordSegmentedControl("))
        assertTrue(source.contains("label = \"AI 调用记录\""))
        assertTrue(source.contains("label = \"修正学习记录\""))
        assertTrue(source.contains("AiRecordTab.AI_CALLS"))
        assertTrue(source.contains("AiRecordTab.CORRECTION_LEARNING"))
        assertTrue(source.contains("AiUsageHistoryRow(row)"))
        assertFalse(source.contains("AiUsageHistoryDialog("))
        assertTrue(source.contains("Text(\"修正学习记录（本地）\""))
        assertTrue(source.contains("Text(\"AI 调用记录（真实外发）\""))
        assertTrue(source.contains("金额估算：≈"))
        assertTrue(source.contains("estimatedMicros.usdMicrosToCnyText()"))
        assertTrue(source.contains("estimate.amountMicros.usdMicrosToCnyText()"))
        assertTrue(source.contains("实际金额："))
        assertTrue(source.contains("真实调用费用：¥"))
        assertTrue(source.contains("CorrectionLearningRecordPresentation.visibleItems(learningEvents)"))
        assertTrue(source.contains("Text(\"尚无分类修改记录\""))
        assertFalse(source.contains("event.statusReason"))
        assertTrue(source.contains("row.status == \"NO_APPLICABLE_RULE\""))
        assertTrue(source.contains("\"ledger_correction_learning\" -> \"修正学习\""))
        assertFalse(source.contains("onLearningProviderChange"))
        assertTrue(source.contains("private fun AiSectionDivider("))
        assertTrue(source.contains("colors.outline.copy(alpha = 0.78f)"))
    }

    @Test
    fun aiSecondLevelPagesKeepScrollableContentAboveTheFloatingBottomNavigation() {
        assertEquals(2, "bottom = SettingsBottomContentInset".toRegex().findAll(source).count())
    }
}
