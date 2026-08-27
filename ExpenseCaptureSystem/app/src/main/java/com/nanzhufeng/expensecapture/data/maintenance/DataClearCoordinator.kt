package com.nanzhufeng.expensecapture.data.maintenance

import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.data.repository.DataClearSummary

/** 管理型清空入口：与全部常规流水写入共享门闸，并在单一事务内执行已确认的清理项。 */
class DataClearCoordinator(
    private val mutationGate: LedgerMutationGate,
    private val transactionRunner: suspend (suspend () -> DataClearSummary) -> DataClearSummary,
    private val clearLedger: suspend () -> Int,
    private val clearLearning: suspend () -> Int,
    private val clearCustomCategories: suspend () -> Int,
    private val clearSubscriptions: suspend () -> Int
) {
    suspend fun clear(selection: DataClearSelection): DataClearSummary {
        require(selection.hasSelection) { "请至少选择一类数据" }
        return mutationGate.withWritePermit {
            transactionRunner {
                DataClearSummary(
                    ledgerRows = if (selection.ledger) clearLedger() else 0,
                    learningRows = if (selection.learning) clearLearning() else 0,
                    customCategoryRows = if (selection.customCategories) clearCustomCategories() else 0,
                    subscriptionRows = if (selection.subscriptions) clearSubscriptions() else 0
                )
            }
        }
    }
}
