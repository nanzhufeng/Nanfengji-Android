package com.nanzhufeng.expensecapture.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryGridAdaptationTest {
    @Test
    fun everySupportedFontScaleKeepsThreeFixedSlots() {
        assertEquals(3, categoryGridColumnsFor(1.0f))
        assertEquals(3, categoryGridColumnsFor(1.24f))
        assertEquals(3, categoryGridColumnsFor(1.25f))
        assertEquals(3, categoryGridColumnsFor(1.5f))
    }
}
