package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import kotlinx.coroutines.flow.Flow

class ExpenseRepositoryImpl(
    private val expenseDao: ExpenseDao
) : ExpenseRepository {
    override fun observeRecentExpenses(limit: Int): Flow<List<ExpenseEntity>> =
        expenseDao.observeRecent(limit)

    override suspend fun listAll(): List<ExpenseEntity> = expenseDao.listAll()

    override suspend fun findExpense(id: Long): ExpenseEntity? = expenseDao.findById(id)
}
