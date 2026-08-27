package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.LegacySuishoujiCategoryMapper

/** 原始账本导入只把明确商品/服务证据置于旧分类提示之前。 */
internal object ImportedExpenseCategoryResolver {
    fun resolve(
        legacyL1: String,
        legacyL2: String,
        merchant: String,
        note: String,
        amount: Double
    ): CategoryChoice {
        val byEvidence = CategoryClassifier.classifyExpense(
            merchant = merchant,
            note = note,
            amount = amount
        )
        return byEvidence.takeIf { it.l1 != L1Category.OTHER_ABNORMAL }
            ?: LegacySuishoujiCategoryMapper.map(legacyL1, legacyL2)
            ?: byEvidence
    }
}
