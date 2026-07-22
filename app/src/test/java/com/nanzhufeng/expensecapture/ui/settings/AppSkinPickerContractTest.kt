package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinPickerContractTest {
    private val pickerSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/AppSkinPicker.kt"
    ).takeIf(File::exists)?.readText().orEmpty()
    private val settingsSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).takeIf(File::exists)?.readText().orEmpty()

    @Test
    fun pickerDialogSeparatesLivePreviewCommitAndCancelRestore() {
        assertTrue(pickerSource.contains("fun AppSkinPickerDialog("))
        assertTrue(pickerSource.contains("Dialog("))
        assertTrue(pickerSource.contains("选择视觉皮肤"))
        assertTrue(pickerSource.contains("AppSkin.entries"))
        assertTrue(pickerSource.contains("selectedSkin"))
        assertTrue(pickerSource.contains("onSkinPreview(AppSkin.entries[page])"))
        assertTrue(pickerSource.contains("onSkinCommitted(AppSkin.entries[pagerState.currentPage])"))
        assertTrue(pickerSource.contains("onSkinPreview(originalSkin)"))
        assertTrue(pickerSource.contains("snapshotFlow { pagerState.currentPage }"))
        assertTrue(pickerSource.contains("progress = 0.4f"))
        assertFalse(pickerSource.contains("usePlatformWindowBlur"))
        assertTrue(pickerSource.contains("onDismissRequest()"))
        assertFalse(pickerSource.contains("SharedPreferences"))
        assertFalse(pickerSource.contains("listOf(AppSkin."))
    }

    @Test
    fun everyPreviewUsesTheRealArtworkAndRequiredSelectionState() {
        listOf(
            "displayName",
            "AppSkinHeaderArtwork(",
            "visualRecipe.stripPreviewAlignment",
            "primaryAccent",
            "当前预览"
        ).forEach {
            assertTrue("选择器缺少 $it", pickerSource.contains(it))
        }
        assertTrue(pickerSource.contains("modifier = Modifier.fillMaxSize()"))
        assertFalse(
            "长条裁切位置必须由皮肤配方拥有，选择器不得按皮肤 ID 打补丁",
            pickerSource.contains("if (skin == AppSkin.JADE_SATIN)")
        )
        assertFalse("选中项不得缩成左侧小图", pickerSource.contains(".width(112.dp)"))
        val previewCardSource = pickerSource.substringAfter("private fun SkinPreviewCard")
        assertTrue(
            "全幅皮肤图必须由共享渲染器在选中状态分支之外统一渲染",
            previewCardSource.indexOf("AppSkinHeaderArtwork(") <
                previewCardSource.indexOf("if (selected) {")
        )
        assertFalse(
            "设置皮肤入口和滚筒不得绕过共享头图渲染器直接绘制原图",
            pickerSource.contains("painterResource(")
        )
    }

    @Test
    fun pickerUsesANarrowSnappingRailWithAVisibleSelectedState() {
        assertTrue(pickerSource.contains("VerticalPager("))
        assertTrue(pickerSource.contains("SkinPickerCardWidthFraction"))
        assertTrue(pickerSource.contains("AppHapticEvent.SNAP"))
        assertTrue(pickerSource.contains("currentPageOffsetFraction"))
        assertTrue(pickerSource.contains("pageOffsetProvider"))
        assertTrue(pickerSource.contains("rotationX"))
        assertTrue(pickerSource.contains("cameraDistance"))
        assertTrue(pickerSource.contains("scaleX"))
        assertTrue(pickerSource.contains("scaleY"))
        assertTrue(pickerSource.contains("当前预览"))
        assertTrue(pickerSource.contains("PaddingValues(vertical ="))
        assertFalse(pickerSource.contains("HorizontalPager("))
        assertFalse(pickerSource.contains("chunked(columnCount)"))
    }

    @Test
    fun settingsPageKeepsOnlyACompactEntryAndOpensTheDialog() {
        assertTrue(settingsSource.contains("var showSkinPicker by rememberSaveable"))
        assertTrue(settingsSource.contains("SkinPickerSettingRow("))
        assertTrue(settingsSource.contains("AppSkinPickerDialog("))
        assertTrue(settingsSource.contains("onSkinPreview = onSkinPreview"))
        assertTrue(settingsSource.contains("onSkinCommitted = onSkinCommitted"))
        assertTrue(settingsSource.contains("selectedSkin.displayName"))
        assertTrue(pickerSource.contains("当前皮肤"))
        assertTrue(pickerSource.contains(".height(87.dp)"))
        assertFalse(settingsSource.contains("AppSkinPicker("))
    }
}
