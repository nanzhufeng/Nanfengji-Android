package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeRecentExpenses(limit: Int = 50): Flow<List<ExpenseEntity>>
    suspend fun listAll(): List<ExpenseEntity>
    suspend fun findExpense(id: Long): ExpenseEntity?
}
