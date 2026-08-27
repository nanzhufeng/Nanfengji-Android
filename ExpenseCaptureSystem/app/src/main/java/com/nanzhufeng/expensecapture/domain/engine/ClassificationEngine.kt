package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.L1Category

object ClassificationEngine {
    fun applyCorrection(
        oldWeights: Map<L1Category, Double>,
        selectedCategory: L1Category,
        alpha: Double = 0.25
    ): Map<L1Category, Double> {
        val categories = oldWeights.keys + selectedCategory
        val updated = categories.associateWith { category ->
            val old = oldWeights[category] ?: 0.0
            val userLabel = if (category == selectedCategory) 1.0 else 0.0
            old * (1.0 - alpha) + alpha * userLabel
        }
        val total = updated.values.sum().takeIf { it > 0.0 } ?: 1.0
        return updated.mapValues { (_, value) -> value / total }
    }

    fun predict(weights: Map<L1Category, Double>): L1Category =
        weights.maxByOrNull { it.value }?.key ?: L1Category.OTHER_ABNORMAL
}
