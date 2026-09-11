package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AppTypographyTest {
    @Test
    fun appTypographyUsesOneBundledFontFamilyAcrossCoreTextStyles() {
        val fontFamily = FontFamily.SansSerif
        val typography = appTypography(fontFamily)

        assertSame(fontFamily, typography.bodyLarge.fontFamily)
        assertSame(fontFamily, typography.titleMedium.fontFamily)
        assertSame(fontFamily, typography.titleSmall.fontFamily)
        assertSame(fontFamily, typography.headlineMedium.fontFamily)
        assertSame(fontFamily, typography.labelSmall.fontFamily)
    }

    @Test
    fun homeSummaryTitleUsesBundledBoldStyle() {
        val typography = appTypography(FontFamily.SansSerif)

        assertEquals(FontWeight.Bold, typography.titleSmall.fontWeight)
    }

    @Test
    fun enlargedSystemFontIsDampedWithoutDiscardingAccessibilityPreference() {
        assertEquals(1f, appFontScale(1f), 0.001f)
        assertEquals(1.21f, appFontScale(1.3f), 0.001f)
        assertEquals(1.7f, appFontScale(2f), 0.001f)
    }

    @Test
    fun reducedSystemFontRemainsUserControlled() {
        assertEquals(0.85f, appFontScale(0.85f), 0.001f)
    }

    @Test
    fun threeInAppFontSizesScaleFromTheCurrentStandard() {
        assertEquals(1f, appFontScale(1f, AppFontSize.STANDARD), 0.001f)
        assertEquals(0.8f, appFontScale(1f, AppFontSize.SMALL), 0.001f)
        assertEquals(1.12f, appFontScale(1f, AppFontSize.LARGE), 0.001f)
        assertEquals(AppFontSize.STANDARD, AppFontSize.fromStoredId("unknown"))
    }

    @Test
    fun iconsFollowTheSameThreeInAppFontSizeValuesWithoutChangingLayoutDensity() {
        assertEquals(0.8f, appIconScale(AppFontSize.SMALL), 0.001f)
        assertEquals(1f, appIconScale(AppFontSize.STANDARD), 0.001f)
        assertEquals(1.12f, appIconScale(AppFontSize.LARGE), 0.001f)
    }
}
