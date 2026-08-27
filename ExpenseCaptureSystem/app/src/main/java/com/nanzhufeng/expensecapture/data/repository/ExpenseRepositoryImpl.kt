package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseRepositoryImpl(
    private val expenseDao: ExpenseDao,
    private val visibility: StateFlow<LedgerVisibility> = MutableStateFlow(LedgerVisibility.DEFAULT)
) : ExpenseRepository {
    override fun observeRecentExpenses(limit: Int): Flow<List<ExpenseEntity>> =
        expenseDao.observeRecent(limit).let { rows ->
            visibility.flatMapLatest { activeVisibility ->
                rows.map { values -> values.visibleFor(activeVisibility) }
            }
        }

    override suspend fun listAll(): List<ExpenseEntity> = expenseDao.listAll().visibleFor(visibility.value)

    override suspend fun findExpense(id: Long): ExpenseEntity? = expenseDao.findById(id)?.takeIf {
        visibility.value == LedgerVisibility.FULL || !it.hiddenFromDefaultViews
    }

    private fun List<ExpenseEntity>.visibleFor(activeVisibility: LedgerVisibility): List<ExpenseEntity> =
        if (activeVisibility == LedgerVisibility.FULL) this else filterNot(ExpenseEntity::hiddenFromDefaultViews)
}
