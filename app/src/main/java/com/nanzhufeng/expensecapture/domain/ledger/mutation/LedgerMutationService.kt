package com.nanzhufeng.expensecapture.domain.ledger.mutation

import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

interface LedgerMutationService {
    /** Only generic IMAGE rows with exclusive, original one-shot evidence; preserve user corrections. */
    suspend fun reconcileOneShotCaptureSources(): Int = 0

    suspend fun repairCategoryMigration(batch: CategoryMigrationRecoveryBatch): CategoryMigrationRecoveryResult =
        CategoryMigrationRecoveryResult.Rejected("分类迁移恢复尚未就绪")
    suspend fun undoCategoryMigrationRepair(batchId: String): CategoryMigrationRecoveryResult =
        CategoryMigrationRecoveryResult.Rejected("分类迁移恢复撤销尚未就绪")

    suspend fun changeCategories(expenseIds: Set<Long>, category: CategoryChoice): BatchCategoryResult =
        BatchCategoryResult.Rejected("批量分类尚未就绪")

    suspend fun saveEditorDraft(draft: ExpenseEditorDraft): LedgerMutationResult
    suspend fun duplicate(expenseId: Long): LedgerMutationResult
    suspend fun markFullRefund(expenseId: Long): LedgerMutationResult
    suspend fun delete(expenseId: Long): LedgerMutationResult
    suspend fun correctCategory(expenseId: Long, category: L1Category): LedgerMutationResult
    suspend fun recordAutomaticEvent(
        event: ParsedExpenseEvent,
        policy: AutomaticEventPolicy
    ): LedgerMutationResult
    suspend fun repairAutomaticExpense(
        expenseId: Long,
        event: ParsedExpenseEvent
    ): LedgerMutationResult
    /** 只回填未人工编辑的自动流水分类；不得改写任何交易事实。 */
    suspend fun reconcileAutomaticCategory(
        expenseId: Long,
        category: CategoryChoice
    ): LedgerMutationResult
    suspend fun applyImportedRefund(draft: ImportedExpenseDraft): LedgerMutationResult
    suspend fun importReviewedRows(rows: List<ImportedExpenseDraft>): List<LedgerMutationResult>
    suspend fun replaceReviewedImageMonths(
        events: List<ParsedExpenseEvent>,
        monthKeys: Set<String>
    ): ImageImportMutationResult
    suspend fun replaceReviewedImageDays(
        events: List<ParsedExpenseEvent>,
        dayKeys: Set<String>
    ): ImageImportMutationResult
    suspend fun recordSubscriptionOccurrence(draft: SubscriptionOccurrenceDraft): LedgerMutationResult
    suspend fun updateAutomaticRemarkIfUncorrected(
        expenseId: Long,
        remark: String
    ): LedgerMutationResult
}
