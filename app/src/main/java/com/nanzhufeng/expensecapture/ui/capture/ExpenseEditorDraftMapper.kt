package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft

internal fun ExpenseEntity.toEditorDraft(
    currentCatalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = null
): ExpenseEditorDraft = ExpenseEditorDraft(
    expenseId = id,
    amount = amount,
    merchant = merchant,
    userRemark = LedgerRemarkPolicy.resolve(this),
    l1Category = l1Category,
    l2Category = currentCatalog?.canonicalChoice(com.nanzhufeng.expensecapture.domain.model.CategoryChoice(l1Category, l2Category))?.l2 ?: l2Category,
    region = region,
    timestamp = timestamp,
    source = source,
    eventType = eventType,
    hiddenFromDefaultViews = hiddenFromDefaultViews
)
