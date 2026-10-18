package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinCoverageContractTest {
    private data class Surface(val path: String, val marker: String)

    private val coverageMatrix = mapOf(
        "applicationShell" to listOf(
            Surface("MainActivity.kt", "skin = selectedSkin,"),
            Surface("ui/theme/Theme.kt", "LocalAppSkinTokens provides tokens"),
            Surface("ui/common/AppSurfaceBackground.kt", "LocalAppSkinTokens.current"),
            Surface("ui/navigation/MainBottomBar.kt", "LocalAppSkinTokens.current")
        ),
        "home" to listOf(
            Surface("ui/home/HomeScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/home/SpendingCalendarCard.kt", "LocalAppSkinTokens.current"),
            Surface("ui/home/AppSkinHeaderArtwork.kt", "AppSkinVisualRecipe")
        ),
        "capture" to listOf(
            Surface("ui/capture/CapturePanelScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/capture/ExpenseCard.kt", "LocalAppSkinTokens.current"),
            Surface("ui/capture/ExpenseEditScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/capture/ExpenseEditBottomSheet.kt", "LocalAppSkinTokens.current"),
            Surface("ui/capture/NonExpenseSection.kt", "LocalAppSkinTokens.current"),
            Surface("ui/capture/review/CaptureReviewScreen.kt", "LocalAppSkinTokens.current")
        ),
        "analytics" to listOf(
            Surface("ui/analytics/AnalyticsScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/analytics/SimpleCharts.kt", "LocalAppSkinTokens.current")
        ),
        "settings" to listOf(
            Surface("ui/settings/AppSkinPicker.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/SettingsActionGroup.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/SettingsScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/SubscriptionPlansScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/CategoryManagerScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/BackupRestoreScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/settings/ImageImportReviewScreen.kt", "LocalAppSkinTokens.current"),
            Surface("ui/importexport/ImportExportScreen.kt", "LocalAppSkinTokens.current")
        ),
        "modals" to listOf(
            Surface("ui/common/AppDatePickerDialog.kt", "LocalAppSkinTokens.current"),
            Surface("ui/common/FilterControls.kt", "LocalAppSkinTokens.current"),
            Surface("ui/common/GroupedActionCard.kt", "LocalAppSkinTokens.current"),
            Surface("ui/common/NativeFormTextField.kt", "LocalAppSkinTokens.current"),
            Surface("ui/common/SectionHeader.kt", "LocalAppSkinTokens.current"),
            Surface("ui/common/SuishoujiStyle.kt", "LocalAppSkinTokens.current")
        )
    )

    @Test
    fun sixRealPageFamiliesHaveTraceableSkinCoverage() {
        assertTrue(coverageMatrix.keys == setOf("applicationShell", "home", "capture", "analytics", "settings", "modals"))
        coverageMatrix.forEach { (family, surfaces) ->
            assertTrue("$family 不得为空", surfaces.isNotEmpty())
            surfaces.forEach { surface ->
                val file = sourceFile(surface.path)
                assertTrue("${surface.path} 不存在", file.isFile)
                assertTrue("${surface.path} 未登记 token 化入口", file.readText().contains(surface.marker))
            }
        }
    }

    @Test
    fun retainedImportExportPageIsCoveredButNotPretendedToBeAMainRoute() {
        assertTrue(coverageMatrix.getValue("settings").any { it.path.endsWith("ImportExportScreen.kt") })
        assertFalse(sourceFile("MainActivity.kt").readText().contains("ImportExportScreen("))
    }

    @Test
    fun businessUiCannotOwnSkinIdentityPersistenceOrPrivateThemes() {
        val businessFiles = coverageMatrix
            .filterKeys { it != "applicationShell" }
            .values.flatten().map { it.path }.distinct()
        val skinIdentity = Regex("AppSkin\\.[A-Z][A-Z_]+")
        businessFiles.forEach { path ->
            val source = sourceFile(path).readText()
            assertFalse("$path 不得解释皮肤身份", skinIdentity.containsMatchIn(source))
            assertFalse("$path 不得读写皮肤偏好", source.contains("getSharedPreferences(\"app_skin_preferences\""))
            assertFalse("$path 不得创建私有主题", source.contains("lightColorScheme("))
        }
    }

    @Test
    fun productionUiHasNoLegacyStructuralColorsOrUnregisteredColorLiterals() {
        val forbiddenLegacy = listOf(
            "SuishoujiColors.Background", "SuishoujiColors.Surface", "SuishoujiColors.ModalSurface",
            "SuishoujiColors.Glass", "SuishoujiColors.GlassStrong", "SuishoujiColors.TextPrimary",
            "SuishoujiColors.TextSecondary", "SuishoujiColors.WarmLine", "SuishoujiColors.CardDepth",
            "PanelBorder", "PanelSurface", "AppBackground", "TextMuted", "WarningSurface", "WarningText"
        )
        val allowedLiteralFiles = setOf(
            "ui/theme/AppSkin.kt",
            "ui/capture/ExpenseEditScreen.kt",
            "ui/capture/FlatIcons.kt", // Existing category/source palette moved to the shared glyph owner.
            "ui/common/SuishoujiStyle.kt"
        )
        productionUiFiles().forEach { file ->
            val path = relativePath(file)
            val source = file.readText()
            forbiddenLegacy.forEach { legacy -> assertFalse("$path 仍包含结构色旁路 $legacy", source.contains(legacy)) }
            if (path !in allowedLiteralFiles) {
                assertFalse("$path 含未登记 Color literal", source.contains("Color(0x"))
            }
        }
    }

    private fun productionUiFiles(): List<File> = File("src/main/java/com/nanzhufeng/expensecapture/ui")
        .walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun sourceFile(relativePath: String): File = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    )

    private fun relativePath(file: File): String = file.invariantSeparatorsPath
        .substringAfter("src/main/java/com/nanzhufeng/expensecapture/")
}
