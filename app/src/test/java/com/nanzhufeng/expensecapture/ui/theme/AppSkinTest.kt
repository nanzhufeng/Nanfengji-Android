package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinTest {
    @Test
    fun catalogContainsExactlyTheSixApprovedSkinsWithStableIds() {
        assertEquals(
            listOf(
                "charcoal_relief",
                "forest_maple",
                "burgundy_frost",
                "burgundy_ribbon",
                "brown_contour",
                "jade_satin"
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
                "青玉流岚"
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
    fun everySkinHasCompleteLayeredTokens() {
        AppSkin.entries.forEach { skin ->
            val tokens = skin.tokens
            assertNotEquals(tokens.background, tokens.surface)
            assertNotEquals(tokens.background, tokens.heavySurface)
            assertNotEquals(tokens.surface, tokens.heavySurface)
            assertNotEquals(tokens.primaryAccent, tokens.secondaryAccent)
            assertNotEquals(tokens.textPrimary, tokens.background)
            assertTrue("${skin.id} 图表至少需要六个稳定系列色", tokens.chartPalette.size >= 6)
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

    private fun androidx.compose.ui.graphics.Color.channelSpan(): Float =
        maxOf(red, green, blue) - minOf(red, green, blue)
}
