package com.nanzhufeng.expensecapture.data.repository

import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer

/** 仪器测试复用生产流水变更边界，不再复活旧 Repository 写接口。 */
internal fun AppDatabase.createInstrumentedLedgerMutations(
    expenseDao: ExpenseDao = expenseDao()
): RoomLedgerMutationService = RoomLedgerMutationService(
    expenseDao = expenseDao,
    merchantLearningDao = merchantLearningDao(),
    subscriptionDao = subscriptionDao(),
    transactionRunner = object : LedgerTransactionRunner {
        override suspend fun <T> run(block: suspend () -> T): T =
            withTransaction { block() }
    },
    detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
    rateSnapshots = ExpenseRateSnapshotPreparer { entity, _ -> entity }
)
