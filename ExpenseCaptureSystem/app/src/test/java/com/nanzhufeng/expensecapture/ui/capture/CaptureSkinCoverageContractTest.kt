package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureSkinCoverageContractTest {
    private val files = listOf(
        "ui/capture/CapturePanelScreen.kt",
        "ui/capture/ExpenseCard.kt",
        "ui/capture/ExpenseEditScreen.kt",
        "ui/capture/ExpenseEditBottomSheet.kt",
        "ui/capture/NonExpenseSection.kt",
        "ui/capture/review/CaptureReviewScreen.kt"
    )

    @Test
    fun everyCaptureSurfaceConsumesTheCurrentSkinTokens() {
        files.forEach { path ->
            assertTrue("$path 必须读取当前皮肤 token", source(path).contains("LocalAppSkinTokens.current"))
        }
    }

    @Test
    fun captureSurfacesDoNotOwnSkinPersistenceOrIdentityBranches() {
        files.forEach { path ->
            val source = source(path)
            listOf("AppSkin.", "when (skin)", "SharedPreferences", "Room.databaseBuilder", "Dao(").forEach { forbidden ->
                assertFalse("$path 不得建立皮肤或数据旁路 $forbidden", source.contains(forbidden))
            }
        }
    }

    @Test
    fun captureSurfacesDoNotReadLegacyStructuralColors() {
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
            forbidden.forEach { legacy ->
                assertFalse("$path 不得继续消费 $legacy", source.contains(legacy))
            }
        }
    }

    @Test
    fun captureDateEntrypointsUseTheSharedSkinAwareDialog() {
        listOf("ui/capture/CapturePanelScreen.kt", "ui/capture/ExpenseEditScreen.kt").forEach { path ->
            val source = source(path)
            assertTrue(source.contains("showAppDatePicker("))
            assertTrue(source.contains("appDatePickerColors()"))
            assertFalse(source.contains("showWhiteDatePicker("))
        }
    }

    @Test
    fun expenseEditorUsesTheDedicatedLowChromaBackground() {
        val source = source("ui/capture/ExpenseEditScreen.kt")
        assertTrue(source.contains(".background(colors.entryBackground)"))
        assertFalse(source.contains(".background(colors.background)"))
    }

    @Test
    fun expenseEditorCardsUseTheDedicatedBrightWhiteSurface() {
        val source = source("ui/capture/ExpenseEditScreen.kt")
        assertTrue(source.contains(".background(colors.entrySurface)"))
        assertFalse(source.contains(".background(colors.surface)"))
        assertFalse(source.contains(".background(colors.surface.copy"))
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).readText()
}
