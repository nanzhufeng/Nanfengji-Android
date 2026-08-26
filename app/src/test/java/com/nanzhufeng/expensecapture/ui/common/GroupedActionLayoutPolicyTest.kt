package com.nanzhufeng.expensecapture.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupedActionLayoutPolicyTest {
    @Test
    fun narrowWidthFallsBackToOneColumn() {
        assertEquals(1, groupedActionColumnCount(maxWidthDp = 299f, fontScale = 1f))
    }

    @Test
    fun normalWidthUsesTwoColumns() {
        assertEquals(2, groupedActionColumnCount(maxWidthDp = 300f, fontScale = 1f))
    }

    @Test
    fun largeFontFallsBackToOneColumn() {
        assertEquals(1, groupedActionColumnCount(maxWidthDp = 340f, fontScale = 1.51f))
    }

    @Test
    fun oppoFindN5OuterScreenWidthKeepsTwoColumnsForTheThreeInAppFontSizes() {
        assertEquals(2, groupedActionColumnCount(maxWidthDp = 319f, fontScale = 0.8f))
        assertEquals(2, groupedActionColumnCount(maxWidthDp = 319f, fontScale = 1f))
        assertEquals(2, groupedActionColumnCount(maxWidthDp = 319f, fontScale = 1.12f))
    }

    @Test
    fun veryLargeFontStillUsesOneColumn() {
        assertEquals(1, groupedActionColumnCount(maxWidthDp = 380f, fontScale = 1.51f))
    }
}
