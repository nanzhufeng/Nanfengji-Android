package com.nanzhufeng.expensecapture.domain.ledger.mutation

import com.nanzhufeng.expensecapture.domain.model.CategoryChoice

/** 逐笔原始依据及现值校验；不能把“零食”等现分类整体翻转。 */
data class CategoryMigrationRecoveryPatch(
    val expenseId: Long,
    val expectedCategory: CategoryChoice,
    val restoredCategory: CategoryChoice,
    val expectedUpdatedAt: Long,
    val expectedIdentity: String
)
data class CategoryMigrationRecoveryBatch(val batchId: String, val patches: List<CategoryMigrationRecoveryPatch>)
sealed interface CategoryMigrationRecoveryResult {
    data class Applied(val changed: Int, val alreadyCorrect: Int) : CategoryMigrationRecoveryResult
    data class Rejected(val reason: String) : CategoryMigrationRecoveryResult
}
