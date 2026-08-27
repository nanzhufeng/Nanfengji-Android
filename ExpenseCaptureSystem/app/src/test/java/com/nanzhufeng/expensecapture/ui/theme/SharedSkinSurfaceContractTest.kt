package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedSkinSurfaceContractTest {
    private val sharedFiles = listOf(
        "ui/common/SuishoujiStyle.kt",
        "ui/common/AppSurfaceBackground.kt",
        "ui/common/GroupedActionCard.kt",
        "ui/common/FilterControls.kt",
        "ui/common/SectionHeader.kt",
        "ui/common/NativeFormTextField.kt",
        "ui/common/AppDatePickerDialog.kt",
        "ui/navigation/MainBottomBar.kt"
    )

    @Test
    fun everySharedSurfaceReadsTheCurrentSkinTokens() {
        sharedFiles.forEach { path ->
            assertTrue("$path 必须读取当前皮肤 token", source(path).contains("LocalAppSkinTokens.current"))
        }
    }

    @Test
    fun sharedConsumersDoNotReadLegacyStructuralColors() {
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
        sharedFiles.forEach { path ->
            val source = source(path)
            forbidden.forEach { legacy ->
                assertFalse("$path 不得继续消费 $legacy", source.contains(legacy))
            }
        }
    }

    @Test
    fun nativeTextFieldRefreshesColorsWhenSkinChanges() {
        val source = source("ui/common/NativeFormTextField.kt")
        val update = source.substringAfter("update = { editText ->")
        assertTrue(update.contains("editText.setTextColor(colors.textPrimary.toArgb())"))
        assertTrue(update.contains("editText.setHintTextColor(colors.textSecondary.toArgb())"))
    }

    @Test
    fun bottomNavigationUsesSkinOwnedContainerAndSelectionColors() {
        val source = source("ui/navigation/MainBottomBar.kt")
        assertTrue(source.contains("colors.navContainer"))
        assertTrue(source.contains("colors.navSelected"))
        assertTrue(source.contains("colors.textOnHeavy"))
        assertFalse(source.contains("Color(0xFF171928)"))
        assertFalse(source.contains("Color(0xFFF19A45)"))
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).readText()
}
