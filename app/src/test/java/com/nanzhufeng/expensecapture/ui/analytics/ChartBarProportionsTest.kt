package com.nanzhufeng.expensecapture.ui.analytics

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartBarProportionsTest {
    @Test fun lengthsPreserveActualAmountRatios() {
        assertEquals(1f, chartBarFraction(200.0, 200.0), 0f)
        assertEquals(.25f, chartBarFraction(50.0, 200.0), 0f)
        assertEquals(.5f, chartBarFraction(100.0, 200.0), 0f)
    }
    @Test fun smallAmountsAreNotInflatedToAMinimumVisibleLength() {
        assertEquals(.0001f, chartBarFraction(.02, 200.0), .00000001f)
    }
    @Test fun zeroAndNegativeAmountsNeverPaintAPositiveBar() {
        assertEquals(0f, chartBarFraction(0.0, 200.0), 0f)
        assertEquals(0f, chartBarFraction(-20.0, 200.0), 0f)
        assertEquals(0f, chartBarFraction(0.0, 0.0), 0f)
    }
    @Test fun invalidValuesDoNotReachComposeFractionConstraints() {
        assertEquals(0f, chartBarFraction(Double.NaN, 200.0), 0f)
        assertEquals(0f, chartBarFraction(20.0, Double.POSITIVE_INFINITY), 0f)
        assertEquals(0f, chartBarFraction(20.0, 0.0), 0f)
    }
}
