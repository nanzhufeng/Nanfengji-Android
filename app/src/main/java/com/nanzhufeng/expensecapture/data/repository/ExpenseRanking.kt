package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity

enum class ExpenseRankingSort(val label: String) {
    HIGHEST_FIRST("高到低"), LOWEST_FIRST("低到高")
}

data class ExpenseRankingRequest(
    val sort: ExpenseRankingSort = ExpenseRankingSort.HIGHEST_FIRST,
    val offset: Int = 0,
    val limit: Int = 50
) {
    init {
        require(offset >= 0)
        require(limit in 1..50)
    }
}

data class ExpenseRankingPage(val items: List<ExpenseEntity>, val hasNext: Boolean)
