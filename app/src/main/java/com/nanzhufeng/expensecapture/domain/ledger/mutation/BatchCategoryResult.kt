package com.nanzhufeng.expensecapture.domain.ledger.mutation

sealed interface BatchCategoryResult {
    data class Saved(val changedCount: Int) : BatchCategoryResult
    data class Rejected(val reason: String) : BatchCategoryResult
}
