package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.material3.ButtonColors
import com.nanzhufeng.expensecapture.ui.common.skinButtonColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.ui.common.categoryAccent
import org.junit.Assert.*
import org.junit.Test

class DarkSkinTest {
    private val tokens = AppSkin.MIDNIGHT_SLATE.tokens

    @Test
    fun darkSurfacesRemainDarkAndTextIsReadableAcrossEveryLayer() {
        assertTrue(tokens.isDark)
        val categoryCount = com.nanzhufeng.expensecapture.domain.model.CategoryCatalog.expenseL1Categories.size
        assertTrue("暗色图表也必须覆盖全部内置分类而不复用颜色", tokens.chartPalette.size >= categoryCount)
        assertEquals(tokens.chartPalette.size, tokens.chartPalette.toSet().size)
        val surfaces = listOf(tokens.background, tokens.backgroundTop, tokens.surface,
            tokens.surfaceRaised, tokens.entrySurface, tokens.inputSurface, tokens.modalSurface,
            tokens.calendarSurface, tokens.calendarCell, tokens.calendarSelected, tokens.navContainer)
        surfaces.forEach { surface ->
            assertTrue("Unexpected bright surface", surface.luminance() < 0.10f)
            listOf(tokens.textPrimary, tokens.textSecondary).forEach { text ->
                assertTrue("Unreadable dark text", contrast(text, surface) >= 4.5f)
            }
        }
        assertTrue(tokens.surface.luminance() > tokens.background.luminance())
        assertTrue(tokens.surfaceRaised.luminance() > tokens.surface.luminance())
        assertNotEquals(tokens.calendarCell, tokens.calendarSelected)
    }

    @Test
    fun materialDefaultsAndActionsUseDarkRolesWithContrastingLabels() {
        val scheme = appColorScheme(tokens)
        assertEquals(tokens.surface, scheme.surface)
        assertEquals(tokens.onAccent, scheme.onPrimary)
        assertTrue(scheme.surfaceContainer.luminance() < 0.10f)
        listOf(tokens.primaryAccent, tokens.success, tokens.warning, tokens.error).forEach {
            assertTrue(contrast(tokens.onAccent, it) >= 4.5f)
        }
        L1Category.entries.forEach {
            assertTrue(contrast(tokens.readableAccent(categoryAccent(it)), tokens.surfaceRaised) >= 4.5f)
        }
    }

    @Test
    fun filledActionsStayDarkWithReadableLabelsAndSemanticDifferences() {
        val accents = listOf(tokens.primaryAccent, tokens.success, tokens.warning, tokens.error) +
            L1Category.entries.map { categoryAccent(it) }
        accents.forEach { accent ->
            val result = skinButtonColors(tokens, ButtonColors(accent, tokens.onAccent, accent, tokens.onAccent))
            assertTrue("Bright filled button for $accent", result.containerColor.luminance() < 0.10f)
            assertTrue("Unreadable action", contrast(result.contentColor, result.containerColor) >= 4.5f)
            assertTrue(result.disabledContainerColor.luminance() < 0.10f)
            assertTrue(result.disabledContentColor.alpha < result.contentColor.alpha)
        }
        assertNotEquals(tokens.actionSurface(tokens.error), tokens.actionSurface(tokens.warning))
        assertEquals(tokens.actionContainer, tokens.actionSurface(tokens.primaryAccent))
        assertEquals(tokens.actionContainer, tokens.centerAction)
        assertEquals(tokens.actionContainer, tokens.navSelected)
        assertTrue(contrast(tokens.textPrimary, tokens.centerAction) >= 4.5f)
        assertTrue(contrast(tokens.textSecondary, tokens.navContainer) >= 4.5f)
    }

    @Test
    fun lightSkinsKeepTheirExistingButtonColors() {
        val requested = ButtonColors(Color.Red, Color.White, Color.Gray, Color.Black)
        AppSkin.entries.filterNot { it.tokens.isDark }.forEach { skin ->
            assertEquals(requested, skinButtonColors(skin.tokens, requested))
        }
    }

    @Test
    fun filledActionsUseLightInkOnSolidColoredOrDarkSurfacesAndDarkInkOnLightSurfaces() {
        AppSkin.entries.filterNot { it.tokens.isDark }.forEach { skin ->
            listOf(Color(0xFF202A34), Color(0xFFF47A20), Color(0xFFE08B3E)).forEach { background ->
                val requested = ButtonColors(background, Color.Black, Color.Gray, Color.Gray)
                val actual = skinButtonColors(skin.tokens, requested)
                assertEquals(background, actual.containerColor)
                assertEquals(Color.White, actual.contentColor)
                assertEquals(requested.disabledContainerColor, actual.disabledContainerColor)
            }
            val requested = ButtonColors(Color.White, Color.White, Color.Gray, Color.Gray)
            assertEquals(Color.Black, skinButtonColors(skin.tokens, requested).contentColor)
        }
    }

    private fun contrast(a: Color, b: Color): Float =
        (maxOf(a.luminance(), b.luminance()) + 0.05f) / (minOf(a.luminance(), b.luminance()) + 0.05f)
    @Test fun darkModuleCarriersAndControlsHaveDistinctReadableLevelsAtActualConsumers() {
        val page = tokens.forMutedPageBackground()
        val home = tokens.forHomeCardSurfaces()
        assertTrue("普通模块与页面底混在一起", contrast(home.surface, page.background) >= 1.4f)
        assertTrue("主要模块与页面底混在一起", contrast(home.calendarSurface, page.background) >= 1.5f)
        assertTrue("控件与模块承载面混在一起", contrast(tokens.controlSurface, tokens.surface) >= 1.5f)
        assertTrue("弹窗与页面缺少抬升", contrast(tokens.modalSurface, page.background) >= 1.8f)
        assertTrue(contrast(tokens.textPrimary, tokens.controlSurface) >= 4.5f)
        assertTrue(contrast(tokens.textSecondary, tokens.inputSurface) >= 4.5f)
        val scheme = appColorScheme(tokens)
        val levels = listOf(scheme.surfaceContainerLowest, scheme.surfaceContainerLow,
            scheme.surfaceContainer, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)
        assertTrue("Material容器层级没有逐级抬升", levels.zipWithNext().all { (a, b) -> a.luminance() < b.luminance() })
    }

}
