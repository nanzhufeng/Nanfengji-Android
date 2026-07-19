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
}
