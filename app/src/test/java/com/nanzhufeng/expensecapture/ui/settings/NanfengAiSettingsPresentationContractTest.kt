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
    fun serviceMenuCardsReuseTheVerifiedSettingsActionGroupSurfaceRecipe() {
        assertTrue(source.contains("val colors = LocalAppSkinTokens.current"))
        assertTrue(source.contains("val shape = RoundedCornerShape(percent = 50)"))
        assertTrue(source.contains(".whiteCardShadow(shape)"))
        assertTrue(source.contains("CardDefaults.cardColors(containerColor = colors.calendarSurface)"))
        assertTrue(source.contains("colors.outline.copy(alpha = 0.72f)"))
        assertTrue(source.contains("CardDefaults.cardElevation(defaultElevation = 0.dp)"))
        assertFalse(source.contains("shadowElevation = 5.dp"))
    }

    @Test
    fun modelSettingsDialogHasOneGlobalModelPickerAndSeparateCredentialEditors() {
        assertTrue(source.contains("Text(\"AI 模型设置\""))
        assertTrue(source.contains("Text(\"模型选择\""))
        assertTrue(source.contains("ScreenshotAiProviderRouting.displayName(visibleSelection)"))
        assertFalse(source.contains("ScreenshotAiProviderRouting.summary(visibleSelection)"))
        assertTrue(source.contains("Icons.Filled.KeyboardArrowDown"))
        assertTrue(source.contains("AiGlobalModelPickerPopup("))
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
        assertTrue(source.contains("AiServiceCredentialSection("))
        assertTrue(source.contains("Text(\"服务密钥\""))
        assertFalse(source.contains("上方的“模型选择”是全 App 唯一的模型入口"))
        assertTrue(source.contains("title = \"自动\""))
        assertTrue(source.contains("ScreenshotAiModelPresets.selectableModels.forEach"))
        assertFalse(source.contains("自定义模型"))
        assertFalse(source.contains("自定义接口地址"))
    }

    @Test
    fun directDeepSeekAndQwenModelsKeepTheirOwnBlueAndPurplePalettes() {
        val deepSeek = aiModelVendorStyle(
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.DEEPSEEK).first()
        )
        val qwen = aiModelVendorStyle(
            ScreenshotAiModelPresets.forProvider(ScreenshotAiProviderId.QWEN).first()
        )

        assertEquals(SuishoujiColors.NanfengAiDeepSeekSurface, deepSeek.container)
        assertEquals(SuishoujiColors.NanfengAiDeepSeekText, deepSeek.title)
        assertEquals(SuishoujiColors.NanfengAiQwenSurface, qwen.container)
        assertEquals(SuishoujiColors.NanfengAiQwenText, qwen.title)
    }

    @Test
    fun usageHistoryAndCorrectionLearningAreBothPreservedUnderTheGlobalModelChoice() {
        assertTrue(source.contains("AiUsageHistoryDialog("))
        assertTrue(source.contains("Text(\"修正学习记录（本地）\""))
        assertTrue(source.contains("Text(\"AI 调用记录（真实外发）\""))
        assertTrue(source.contains("Text(\"你还没有修改过自动录入的分类\""))
        assertTrue(source.contains("AiLedgerLearningSection("))
        assertTrue(source.contains("AiModelRoutingGuidance()"))
        assertTrue(source.contains("Text(\"自动选择规则\""))
        assertTrue(source.contains("Text(\"个人分类记忆\""))
        assertTrue(source.contains("\"AI 归纳（外发）\""))
        assertTrue(source.contains("运行状态 · \${status.userSummary()}"))
        assertTrue(source.contains("row.status == \"NO_APPLICABLE_RULE\""))
        assertTrue(source.contains("\"ledger_correction_learning\" -> \"修正学习\""))
        assertFalse(source.contains("onLearningProviderChange"))
        assertTrue(source.contains("截图录入：千问 Plus → Terra"))
        assertTrue(source.contains("修正学习推荐：\\n1. 千问 3.7 Max"))
        assertTrue(source.contains("2. DeepSeek V4 Pro：复杂语义分析强"))
        assertTrue(source.contains("3. GPT-5.6 Terra：疑难规则核对强"))
        assertTrue(source.contains("手动选择具体模型时，截图录入和修正学习都会使用该模型。"))
    }
}
