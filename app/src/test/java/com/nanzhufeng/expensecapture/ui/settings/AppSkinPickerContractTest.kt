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
    fun pickerDialogUsesTheSixCatalogEntriesAndOnlyCallsTheSelectionCallback() {
        assertTrue(pickerSource.contains("fun AppSkinPickerDialog("))
        assertTrue(pickerSource.contains("Dialog("))
        assertTrue(pickerSource.contains("选择视觉皮肤"))
        assertTrue(pickerSource.contains("AppSkin.entries"))
        assertTrue(pickerSource.contains("selectedSkin"))
        assertTrue(pickerSource.contains("onSkinSelected(skin)"))
        assertTrue(pickerSource.contains("onDismissRequest()"))
        assertFalse(pickerSource.contains("SharedPreferences"))
        assertFalse(pickerSource.contains("listOf(AppSkin."))
    }

    @Test
    fun everyPreviewUsesTheRealArtworkAndRequiredSelectionState() {
        listOf(
            "displayName",
            "visualRecipe.headerArtworkRes",
            "painterResource",
            "primaryAccent",
            "secondaryAccent",
            "已使用"
        ).forEach {
            assertTrue("选择器缺少 $it", pickerSource.contains(it))
        }
    }

    @Test
    fun pickerDialogUsesTwoColumnsWithNarrowOrLargeFontFallback() {
        assertTrue(pickerSource.contains("DefaultSkinPickerColumnCount = 2"))
        assertTrue(pickerSource.contains("fontScale > 1.3f"))
        assertTrue(pickerSource.contains("SkinPickerSingleColumnMaxWidth"))
        assertTrue(pickerSource.contains("chunked(columnCount)"))
    }

    @Test
    fun settingsPageKeepsOnlyACompactEntryAndOpensTheDialog() {
        assertTrue(settingsSource.contains("var showSkinPicker by rememberSaveable"))
        assertTrue(settingsSource.contains("SkinPickerSettingRow("))
        assertTrue(settingsSource.contains("AppSkinPickerDialog("))
        assertTrue(settingsSource.contains("selectedSkin.displayName"))
        assertFalse(settingsSource.contains("AppSkinPicker("))
    }
}
