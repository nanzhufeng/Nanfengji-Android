package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category

internal fun createNewManualExpenseDraft(
    categoryGroups: List<ManagedCategoryGroup> = emptyList(),
    now: Long = System.currentTimeMillis()
): ExpenseEditorDraft {
    val defaultL2 = categoryGroups.firstOrNull { it.l1 == L1Category.FOOD }?.defaultL2Name()
        .takeUnless { it.isNullOrBlank() }
        ?: CategoryCatalog.defaultL2(L1Category.FOOD)
    return ExpenseEditorDraft.newManual(now = now, l2Category = defaultL2)
}
