package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassificationEngineTest {
    @Test
    fun appliesUserCorrectionWithOnlineLearning() {
        val oldWeights = mapOf(
            L1Category.FOOD to 0.80,
            L1Category.ENTERTAINMENT to 0.20
        )

        val newWeights = ClassificationEngine.applyCorrection(
            oldWeights = oldWeights,
            selectedCategory = L1Category.ENTERTAINMENT,
            alpha = 0.25
        )

        assertTrue(newWeights.getValue(L1Category.ENTERTAINMENT) > 0.20)
        assertTrue(newWeights.getValue(L1Category.FOOD) < 0.80)
    }

    @Test
    fun returnsHighestWeightedCategory() {
        val weights = mapOf(
            L1Category.FOOD to 0.30,
            L1Category.SHOPPING to 0.70
        )

        assertEquals(L1Category.SHOPPING, ClassificationEngine.predict(weights))
    }
}
