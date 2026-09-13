package com.nanzhufeng.expensecapture.test

import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImageImportMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.ledger.mutation.SubscriptionOccurrenceDraft
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

class RecordingLedgerMutationService : LedgerMutationService {
    var nextAutomaticResult: LedgerMutationResult = LedgerMutationResult.Created(1L)
    var nextRepairResult: LedgerMutationResult = LedgerMutationResult.Updated(1L)
    var nextCategoryReconciliationResult: LedgerMutationResult = LedgerMutationResult.Updated(1L)
    var nextRemarkResult: LedgerMutationResult? = null
    var recordedPolicy: AutomaticEventPolicy? = null
    var recordedEvent: ParsedExpenseEvent? = null
    var automaticRecordCount = 0
    var repairedExpenseId: Long? = null
    val remarkUpdates = mutableListOf<Pair<Long, String>>()
    val subscriptionDrafts = mutableListOf<SubscriptionOccurrenceDraft>()
    private val subscriptionExpenseIds = mutableMapOf<Pair<Long, String>, Long>()

    override suspend fun saveEditorDraft(draft: ExpenseEditorDraft): LedgerMutationResult = unsupported()
    override suspend fun duplicate(expenseId: Long): LedgerMutationResult = unsupported()
    override suspend fun markFullRefund(expenseId: Long): LedgerMutationResult = unsupported()
    override suspend fun delete(expenseId: Long): LedgerMutationResult = unsupported()
    override suspend fun correctCategory(expenseId: Long, category: L1Category): LedgerMutationResult = unsupported()
    override suspend fun recordAutomaticEvent(
        event: ParsedExpenseEvent,
        policy: AutomaticEventPolicy
    ): LedgerMutationResult {
        automaticRecordCount++
        recordedEvent = event
        recordedPolicy = policy
        return nextAutomaticResult
    }
    override suspend fun repairAutomaticExpense(
        expenseId: Long,
        event: ParsedExpenseEvent
    ): LedgerMutationResult {
        repairedExpenseId = expenseId
        recordedEvent = event
        return nextRepairResult
    }
    override suspend fun reconcileAutomaticCategory(expenseId: Long, category: CategoryChoice): LedgerMutationResult =
        nextCategoryReconciliationResult
    override suspend fun applyImportedRefund(draft: ImportedExpenseDraft): LedgerMutationResult = unsupported()
    override suspend fun importReviewedRows(rows: List<ImportedExpenseDraft>): List<LedgerMutationResult> = unsupported()
    override suspend fun replaceReviewedImageMonths(
        events: List<ParsedExpenseEvent>,
        monthKeys: Set<String>
    ): ImageImportMutationResult = error("unexpected mutation")
    override suspend fun replaceReviewedImageDays(
        events: List<ParsedExpenseEvent>,
        dayKeys: Set<String>
    ): ImageImportMutationResult = error("unexpected mutation")
    override suspend fun recordSubscriptionOccurrence(draft: SubscriptionOccurrenceDraft): LedgerMutationResult {
        subscriptionDrafts += draft
        val key = draft.planId to draft.periodKey
        val existing = subscriptionExpenseIds[key]
        if (existing != null) return LedgerMutationResult.Duplicate(existing)
        val created = subscriptionExpenseIds.size + 1L
        subscriptionExpenseIds[key] = created
        return LedgerMutationResult.Created(created)
    }
    override suspend fun updateAutomaticRemarkIfUncorrected(expenseId: Long, remark: String): LedgerMutationResult {
        remarkUpdates += expenseId to remark
        return nextRemarkResult ?: LedgerMutationResult.Updated(expenseId)
    }

    private fun unsupported(): Nothing = error("unexpected mutation")
}
