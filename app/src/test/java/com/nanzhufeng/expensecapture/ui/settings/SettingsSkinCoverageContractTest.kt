package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSkinCoverageContractTest {
    private val files = listOf(
        "ui/settings/AppSkinPicker.kt",
        "ui/settings/SettingsScreen.kt",
        "ui/settings/SubscriptionPlansScreen.kt",
        "ui/settings/CategoryManagerScreen.kt",
        "ui/settings/BackupRestoreScreen.kt",
        "ui/settings/ImageImportReviewScreen.kt",
        "ui/importexport/ImportExportScreen.kt"
    )

    @Test
    fun everySettingsAndAuxiliarySurfaceConsumesCurrentSkinTokens() {
        files.forEach { path ->
            assertTrue("$path 必须读取当前皮肤 token", source(path).contains("LocalAppSkinTokens.current"))
        }
    }

    @Test
    fun settingsFamilyDoesNotReadLegacyStructuralColors() {
        val forbidden = listOf(
            "SuishoujiColors.Background",
            "SuishoujiColors.Surface",
            "SuishoujiColors.Glass",
            "SuishoujiColors.GlassStrong",
            "SuishoujiColors.TextPrimary",
            "SuishoujiColors.TextSecondary",
            "SuishoujiColors.WarmLine",
            "SuishoujiColors.CardDepth",
            "SuishoujiColors.ModalSurface"
        )
        files.forEach { path ->
            val source = source(path)
            forbidden.forEach { legacy -> assertFalse("$path 不得继续消费 $legacy", source.contains(legacy)) }
        }
    }

    @Test
    fun settingsFamilyDoesNotOwnSkinPersistenceOrIdentityBranches() {
        files.forEach { path ->
            val source = source(path)
            listOf("getSharedPreferences(\"app_skin_preferences\"", "when (skin)", "Room.databaseBuilder").forEach {
                assertFalse("$path 不得建立旁路 $it", source.contains(it))
            }
        }
    }

    @Test
    fun settingsDateEntrypointsUseTheSharedSkinAwareDialog() {
        val settings = source("ui/settings/SettingsScreen.kt")
        val range = source("ui/common/AppDateRangePickerDialog.kt")
        val subscription = source("ui/settings/SubscriptionPlansScreen.kt")
        assertTrue(settings.contains("AppDateRangePickerDialog("))
        assertTrue(range.contains("appDatePickerColors()"))
        assertTrue(range.contains("AppDatePickerMonthGrid("))
        assertTrue(subscription.contains("showAppDatePicker("))
        assertTrue(subscription.contains("appDatePickerColors()"))
        assertFalse(settings.contains("showWhiteDatePicker("))
        assertFalse(subscription.contains("showWhiteDatePicker("))
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).takeIf(File::exists)?.readText().orEmpty()
}
