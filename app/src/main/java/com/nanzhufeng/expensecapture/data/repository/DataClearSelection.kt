package com.nanzhufeng.expensecapture.data.repository

data class DataClearSelection(
    val ledger: Boolean = false,
    val learning: Boolean = false,
    val customCategories: Boolean = false,
    val importReport: Boolean = false,
    val subscriptions: Boolean = false
) {
    val hasSelection: Boolean
        get() = ledger || learning || customCategories || importReport || subscriptions
}

data class DataClearSummary(
    val ledgerRows: Int = 0,
    val learningRows: Int = 0,
    val customCategoryRows: Int = 0,
    val subscriptionRows: Int = 0
)
