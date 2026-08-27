package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.ui.graphics.Color
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import org.junit.Assert.assertTrue
import org.junit.Test

class UiAccessibilityContractTest {
    @Test
    fun fixedActionColorsAlwaysChooseReadableText() {
        listOf(
            SuishoujiColors.WarmOrange,
            SuishoujiColors.MossGreen,
            SuishoujiColors.Sage,
            SuishoujiColors.MistBlue
        ).forEach { background ->
            val content = accessibleContentColor(
                background = background,
                lightCandidate = Color(0xFFFFFBF7),
                darkCandidate = Color(0xFF181A2A)
            )
            assertTrue(contrastRatio(content, background) >= 4.5f)
        }
    }

    @Test
    fun everySkinCanRenderReadableBottomNavigationLabels() {
        AppSkin.entries.forEach { skin ->
            val tokens = skin.tokens
            val selectedBackground = tokens.navSelected
            val selectedContent = accessibleContentColor(
                background = selectedBackground,
                lightCandidate = tokens.textOnHeavy,
                darkCandidate = tokens.textPrimary
            )
            val inactiveContent = accessibleContentColor(
                background = tokens.navContainer,
                lightCandidate = tokens.textOnHeavy,
                darkCandidate = tokens.textPrimary
            )
            assertTrue("${skin.id} selected nav", contrastRatio(selectedContent, selectedBackground) >= 4.5f)
            assertTrue("${skin.id} inactive nav", contrastRatio(inactiveContent, tokens.navContainer) >= 4.5f)
        }
    }

    @Test
    fun pickerFallsBackWhenAccentIsNotReadableOnTheCard() {
        AppSkin.entries.forEach { skin ->
            val tokens = skin.tokens
            val statusColor = accessiblePreferredColor(
                preferred = tokens.primaryAccent,
                fallback = tokens.textPrimary,
                background = tokens.surface,
                minimumContrast = 4.5f
            )
            assertTrue("${skin.id} picker status", contrastRatio(statusColor, tokens.surface) >= 4.5f)
        }
    }
}
