package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService

/** 一次确认前的历史自动截图备注预览项。 */
data class AutomaticLedgerRemarkCandidate(
    val expenseId: Long,
    val oldNote: String,
    val newNote: String,
    val merchant: String,
    val evidenceId: Long
)

/** 将 Room 访问抽出，使预览和确认写入可独立验证。 */
interface AutomaticLedgerRemarkCleanupStore {
    suspend fun listAutomaticLedgerEvidence(): List<ScreenshotEvidenceEntity>
    suspend fun findExpense(id: Long): ExpenseEntity?
}

class RoomAutomaticLedgerRemarkCleanupStore(
    private val database: AppDatabase
) : AutomaticLedgerRemarkCleanupStore {
    override suspend fun listAutomaticLedgerEvidence(): List<ScreenshotEvidenceEntity> =
        database.screenshotEvidenceDao().listAutomaticLedgerCandidates(limit = 500)

    override suspend fun findExpense(id: Long): ExpenseEntity? = database.expenseDao().findById(id)
}

/** 只处理已关联、自动截图且未人工修改过的历史流水。 */
class AutomaticLedgerRemarkCleanup(
    private val store: AutomaticLedgerRemarkCleanupStore,
    private val mutations: LedgerMutationService
) {
    suspend fun preview(): List<AutomaticLedgerRemarkCandidate> {
        val candidates = mutableListOf<AutomaticLedgerRemarkCandidate>()
        val evidenceRows = store.listAutomaticLedgerEvidence()
            .filter { it.sourceKind == EvidenceAssetSource.AUTO_SCREENSHOT && it.linkedExpenseId != null }
            .distinctBy { it.linkedExpenseId }
        for (evidence in evidenceRows) {
            val expense = store.findExpense(checkNotNull(evidence.linkedExpenseId)) ?: continue
            if (expense.userCorrected) continue
            val newNote = LedgerRemarkComposer.fromOcrEvidence(evidence.rawText)
            if (newNote == expense.rawText) continue
            candidates += AutomaticLedgerRemarkCandidate(
                expenseId = expense.id,
                oldNote = expense.rawText,
                newNote = newNote,
                merchant = expense.merchant,
                evidenceId = evidence.id
            )
        }
        return candidates
    }

    suspend fun apply(expenseIds: Set<Long>): Int = preview()
        .filter { it.expenseId in expenseIds }
        .count { candidate ->
            mutations.updateAutomaticRemarkIfUncorrected(candidate.expenseId, candidate.newNote) is
                LedgerMutationResult.Updated
        }
}
