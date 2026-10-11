package com.nanzhufeng.expensecapture.data.recovery

import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.LedgerTransactionRunner
import com.nanzhufeng.expensecapture.data.screenshot.categoryRecoveryIdentity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.*

/** 只由账本写入所有者在写入门内调用；无分类器、汇率重算、学习或整库恢复。 */
internal class VerifiedCategoryRecovery(
    private val dao: ExpenseDao,
    private val transaction: LedgerTransactionRunner,
    private val undoLog: CategoryRecoveryUndoLog
) {
    suspend fun apply(batch: CategoryMigrationRecoveryBatch): CategoryMigrationRecoveryResult = try {
        validate(batch)
        transaction.run {
            val rows = batch.patches.map { patch ->
                val row = dao.findById(patch.expenseId) ?: error("流水不存在")
                requireCurrent(row, patch)
                require(row.l2Category == patch.expectedCategory.l2 || row.l2Category == patch.restoredCategory.l2) { "流水分类已变化" }
                row
            }
            // 原子保存小型分类撤销记录后才开始更新；事务失败时账单保持原值。
            undoLog.prepare(batch.batchId, batch.patches)
            var changed = 0
            rows.zip(batch.patches).forEach { (row, patch) ->
                if (row.l2Category != patch.restoredCategory.l2) {
                    dao.update(row.copy(l2Category = patch.restoredCategory.l2)); changed++
                }
            }
            CategoryMigrationRecoveryResult.Applied(changed, rows.size - changed)
        }
    } catch (_: Exception) { CategoryMigrationRecoveryResult.Rejected("分类恢复已停止：记录已变化、依据无效或写入失败；本批次未改动") }

    suspend fun undo(batchId: String): CategoryMigrationRecoveryResult = try {
        val patches = undoLog.load(batchId) ?: error("没有该批次的撤销记录")
        transaction.run {
            val rows = patches.map { patch ->
                val row = dao.findById(patch.expenseId) ?: error("流水不存在")
                requireCurrent(row, patch)
                require(row.l2Category == patch.expectedCategory.l2 || row.l2Category == patch.restoredCategory.l2) { "流水分类已变化" }
                row
            }
            var changed = 0
            rows.zip(patches).forEach { (row, patch) ->
                if (row.l2Category != patch.expectedCategory.l2) { dao.update(row.copy(l2Category = patch.expectedCategory.l2)); changed++ }
            }
            CategoryMigrationRecoveryResult.Applied(changed, rows.size - changed)
        }
    } catch (_: Exception) { CategoryMigrationRecoveryResult.Rejected("撤销已停止：记录已变化或撤销依据缺失；本批次未改动") }

    private fun requireCurrent(row: ExpenseEntity, patch: CategoryMigrationRecoveryPatch) {
        require(row.l1Category == patch.expectedCategory.l1 && row.updatedAt == patch.expectedUpdatedAt &&
            row.categoryRecoveryIdentity() == patch.expectedIdentity) { "记录核验不匹配" }
    }
    private fun validate(batch: CategoryMigrationRecoveryBatch) {
        require(batch.batchId.matches(Regex("[a-z0-9-]{1,80}")))
        require(batch.patches.size in 1..500 && batch.patches.map { it.expenseId }.distinct().size == batch.patches.size)
        require(batch.patches.all { it.expenseId > 0 && it.expectedIdentity.matches(Regex("[a-f0-9]{64}")) &&
            it.expectedCategory.l1 == it.restoredCategory.l1 && it.expectedCategory.l2.isNotBlank() &&
            it.restoredCategory.l2.isNotBlank() && it.restoredCategory.l2.length <= 200 })
    }
}
