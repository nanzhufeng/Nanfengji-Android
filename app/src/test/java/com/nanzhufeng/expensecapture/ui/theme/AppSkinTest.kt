package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinTest {
    @Test
    fun borderlessControlsKeepDistinctSurfacesAndReadableTextAcrossSkins() {
        AppSkin.entries.forEach { skin ->
            val tokens = skin.tokens
            val selected = tokens.selectionSurface(com.nanzhufeng.expensecapture.ui.common.SuishoujiColors.WarmOrange)
            assertNotEquals("${skin.id} 控件应通过底色区别于卡片", tokens.surface, tokens.controlSurface)
            assertNotEquals("${skin.id} 选中底应区别于未选中", tokens.controlSurface, selected)
            listOf(tokens.controlSurface, selected).forEach { surface ->
                assertTrue("${skin.id} 控件文字须清晰可读", ratio(tokens.textPrimary, surface) >= 4.5f)
                if (tokens.isDark) assertTrue("暗色控件不可变成浅灰白块", surface.luminance() < 0.2f)
            }
        }
    }

    @Test
    fun materialPageBackgroundUsesTheSameMutedPaletteAsSharedPages() {
        AppSkin.entries.forEach { skin ->
            val scheme = appColorScheme(skin.tokens)
            assertEquals("${skin.id} Material页面不能绕过共享背景减色", skin.tokens.forMutedPageBackground().background, scheme.background)
            if (!skin.tokens.isDark) {
                assertTrue("${skin.id} 页面底不能整页染色", scheme.background.channelSpan() <= 0.006f)
            }
            assertEquals(skin.tokens.primaryAccent, scheme.primary)
            assertEquals(skin.tokens.secondaryAccent, scheme.secondary)
        }
    }

    @Test
    fun functionalAccentsStayReadableOnLightSurfacesAndFilledActions() {
        AppSkin.entries.forEach { skin ->
            val tokens = skin.tokens
            listOf(tokens.surface, tokens.background, tokens.surfaceRaised).forEach { background ->
                assertTrue("${skin.id} 主强调文字须清晰可读", ratio(tokens.primaryAccent, background) >= 4.5f)
                assertTrue("${skin.id} 成功提示文字须清晰可读", ratio(tokens.success, background) >= 4.5f)
            }
            assertTrue("${skin.id} 主按钮文字须清晰可读", ratio(tokens.onAccent, tokens.primaryAccent) >= 4.5f)
        }
    }

    private fun ratio(first: Color, second: Color): Float =
        (maxOf(first.luminance(), second.luminance()) + 0.05f) /
            (minOf(first.luminance(), second.luminance()) + 0.05f)

    @Test
    fun catalogPreservesSixLightSkinsAndAddsTheDarkSkinWithStableIds() {
        assertEquals(
            listOf(
                "charcoal_relief",
                "forest_maple",
                "burgundy_frost",
                "burgundy_ribbon",
                "brown_contour",
                "jade_satin",
                "midnight_slate"
            ),
            AppSkin.entries.map(AppSkin::id)
        )
    }

    @Test
    fun catalogUsesTheApprovedFourCharacterDisplayNames() {
        assertEquals(
            listOf(
                "玄岩浮影",
                "青林木语",
                "枫绯凝霜",
                "绛绡叠韵",
                "铜棕弦影",
                "青玉流岚",
                "墨夜静谧"
            ),
            AppSkin.entries.map(AppSkin::displayName)
        )
    }

    @Test
    fun unknownOrMissingStoredValueFallsBackToTheOriginalLayoutDefault() {
        assertEquals(AppSkin.CHARCOAL_RELIEF, AppSkin.fromStoredId(null))
        assertEquals(AppSkin.CHARCOAL_RELIEF, AppSkin.fromStoredId("removed_skin"))
    }

    @Test
    fun everyLightSkinHasCompleteLayeredTokens() {
        AppSkin.entries.filterNot { it.tokens.isDark }.forEach { skin ->
            val tokens = skin.tokens
            assertNotEquals(tokens.background, tokens.surface)
            assertNotEquals(tokens.background, tokens.heavySurface)
            assertNotEquals(tokens.surface, tokens.heavySurface)
            assertNotEquals(tokens.primaryAccent, tokens.secondaryAccent)
            assertNotEquals(tokens.textPrimary, tokens.background)
            assertTrue("${skin.id} 每个内置消费分类必须有独立系列色，不能八色循环", tokens.chartPalette.size >= com.nanzhufeng.expensecapture.domain.model.CategoryCatalog.expenseL1Categories.size)
            assertEquals(
                "${skin.id} 图表系列色不得重复",
                tokens.chartPalette.size,
                tokens.chartPalette.toSet().size
            )
            assertTrue("${skin.id} 普通日历格必须保持浅色", tokens.calendarCell.luminance() > 0.78f)
            assertTrue(
                "${skin.id} 普通卡片必须明显亮于灰白背景",
                tokens.surface.luminance() - tokens.background.luminance() >= 0.035f
            )
            assertTrue(
                "${skin.id} 记一笔背景必须比全局主题底色更轻",
                tokens.entryBackground.luminance() > tokens.background.luminance()
            )
            assertTrue(
                "${skin.id} 记一笔背景只保留极轻主题色相",
                tokens.entryBackground.channelSpan() <= 0.016f
            )
            assertTrue(
                "${skin.id} 记一笔卡片必须清楚浮在浅灰白背景上",
                tokens.entrySurface.luminance() - tokens.entryBackground.luminance() >= 0.055f
            )
            assertTrue(
                "${skin.id} 记一笔卡片必须接近纯白且不带主题色相",
                tokens.entrySurface.luminance() >= 0.99f &&
                    tokens.entrySurface.channelSpan() <= 0.002f
            )
            assertTrue(
                "${skin.id} 日期格必须以浅色填充区别于整张白色日历卡",
                tokens.calendarSurface.luminance() - tokens.calendarCell.luminance() >= 0.025f
            )
            assertTrue(
                "${skin.id} 消费日历整张承载面必须比灰白背景更亮",
                tokens.calendarSurface.luminance() - tokens.background.luminance() >= 0.055f
            )
            assertTrue(
                "${skin.id} 背景装饰必须保持克制",
                tokens.backgroundDecorationAlpha in 0f..0.08f
            )
        }
        assertEquals(6, AppSkin.entries.map { it.tokens.headerMaterial }.toSet().size)
    }

    @Test
    fun everySkinOwnsADistinctCoordinatedCenterActionColor() {
        val centerColors = AppSkin.entries.filterNot { it.tokens.isDark }.map { it.tokens.centerAction }

        assertEquals(
            "中央主操作色板必须保持已实看的六套材质关系",
            listOf(
                Color(0xFFDCA966),
                Color(0xFFEDAA45),
                Color(0xFFF38F7E),
                Color(0xFFF9D46C),
                Color(0xFFF58F55),
                Color(0xFFF4A060)
            ),
            centerColors
        )
        assertEquals("六套中央主操作不得继续复用近似橙色", 6, centerColors.toSet().size)
        AppSkin.entries.filterNot { it.tokens.isDark }.forEach { skin ->
            val tokens = skin.tokens
            assertNotEquals("${skin.id} 中央主操作不能直接复制主强调", tokens.primaryAccent, tokens.centerAction)
            assertTrue(
                "${skin.id} 中央主操作应保持中高明度，避免球体明暗被深色放大",
                tokens.centerAction.luminance() in 0.38f..0.72f
            )
            assertTrue(
                "${skin.id} 中央主操作必须保持明确暖色和足够饱和度，禁止再次退回灰蓝灰绿",
                tokens.centerAction.red >= tokens.centerAction.blue &&
                    tokens.centerAction.channelSpan() >= 0.42f
            )
        }
    }

    @Test
    fun warmSkinsKeepOnlyATraceOfHueWhileGreenSkinsRetainGentleIdentity() {
        val warmSkins = listOf(
            AppSkin.CHARCOAL_RELIEF,
            AppSkin.BURGUNDY_FROST,
            AppSkin.BURGUNDY_RIBBON,
            AppSkin.BROWN_CONTOUR
        )
        warmSkins.forEach { skin ->
            assertTrue(
                "${skin.id} 暖色背景应接近中性灰白",
                skin.tokens.background.channelSpan() <= 0.025f
            )
        }
        listOf(AppSkin.FOREST_MAPLE, AppSkin.JADE_SATIN).forEach { skin ->
            assertTrue(
                "${skin.id} 绿色皮肤可保留克制的身份色相",
                skin.tokens.background.channelSpan() >= 0.026f
            )
        }
    }

    @Test
    fun everyFormalHeaderRecipeOwnsALegibilityScrim() {
        assertEquals(6, AppSkin.entries.map { it.visualRecipe.headerArtworkRes }.toSet().size)
        AppSkin.entries.forEach { skin ->
            assertTrue(
                "${skin.id} 顶部文字保护层必须保持克制",
                skin.visualRecipe.headerTextScrimAlpha in 0.18f..0.58f
            )
        }
    }

    @Test
    fun jadeHeaderUsesACoolNeutralBrightnessWashWithoutChangingOtherArtwork() {
        val jadeRecipe = AppSkin.JADE_SATIN.visualRecipe

        assertTrue(jadeRecipe.headerToneWashAlpha in 0.10f..0.20f)
        assertTrue(jadeRecipe.headerToneWashColor.blue >= jadeRecipe.headerToneWashColor.red)
        assertTrue(jadeRecipe.headerToneWashColor.green >= jadeRecipe.headerToneWashColor.red)
        AppSkin.entries.filterNot { it == AppSkin.JADE_SATIN || it.tokens.isDark }.forEach { skin ->
            assertEquals(0f, skin.visualRecipe.headerToneWashAlpha, 0.0001f)
        }
    }

    private fun androidx.compose.ui.graphics.Color.channelSpan(): Float =
        maxOf(red, green, blue) - minOf(red, green, blue)
}
