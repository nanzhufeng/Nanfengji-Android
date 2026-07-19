package com.nanzhufeng.expensecapture.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupedActionLayoutPolicyTest {
    @Test
    fun narrowWidthFallsBackToOneColumn() {
        assertEquals(1, groupedActionColumnCount(maxWidthDp = 319f, fontScale = 1f))
    }

    @Test
    fun normalWidthUsesTwoColumns() {
        assertEquals(2, groupedActionColumnCount(maxWidthDp = 320f, fontScale = 1f))
    }

    @Test
    fun largeFontFallsBackToOneColumn() {
        assertEquals(1, groupedActionColumnCount(maxWidthDp = 400f, fontScale = 1.31f))
    }
}
