package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity

/**
 * 旧版本已经被用户改过的自动流水没有原始事件明细，不能凭空补造“原分类”。本回填只沉淀
 * 用户最终分类为本地近似记忆，且永不把历史记录自动外发给 AI。
 */
class CorrectionLearningHistoricalBackfill(
    private val expenseDao: ExpenseDao,
    private val correctionDao: CorrectionLearningDao,
    private val transactionRunner: LedgerTransactionRunner,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun processNextBatch(): Boolean {
        val expenses = expenseDao.listHistoricalAutomaticCorrectionsWithoutLearning(BATCH_SIZE)
        expenses.forEach { candidate ->
            transactionRunner.run {
                // Selection can race another edit or deletion; only recover the current committed row.
                val expense = expenseDao.findById(candidate.id) ?: return@run
                if (!expense.correctionLearningPending && correctionDao.hasEventForExpense(expense.id)) return@run
                val now = nowMillis()
                if (expense.correctionLearningPending) {
                    correctionDao.supersedeUnconsumedEvents(expense.id, "NEWER_REVISION_RECOVERED", now)
                    correctionDao.disableMemoriesForExpense(expense.id, now)
                }
                val semantic = expense.rawText.toExternalProductSemantic().toFingerprint()
                val applicable = semantic.hasEnoughLearningKeywords() && expense.normalizedMerchant.isNotBlank()
                val recoveredAfterSave = expense.correctionLearningPending
                val originalL1 = expense.correctionLearningOriginalL1 ?: expense.l1Category
                val originalL2 = expense.correctionLearningOriginalL2
                    .takeIf { recoveredAfterSave }
                    ?: expense.l2Category
                val originalSource = expense.correctionLearningOriginalSource ?: expense.source
                val eventId = correctionDao.insertEvent(
                    CorrectionLearningEventEntity(
                        expenseId = expense.id,
                        revision = correctionDao.latestRevision(expense.id) + 1,
                        sourceType = originalSource,
                        // 保存后恢复会使用持久的原分类快照；纯历史记录没有该事实，才明确降级。
                        originalEventType = expense.correctionLearningOriginalEventType,
                        correctedEventType = expense.eventType.takeIf { expense.correctionLearningOriginalEventType != null },
                        originalSource = originalSource.takeIf { recoveredAfterSave && expense.correctionLearningOriginalCurrencyCode != null },
                        correctedSource = expense.source.takeIf { recoveredAfterSave && expense.correctionLearningOriginalCurrencyCode != null },
                        originalCurrencyCode = expense.correctionLearningOriginalCurrencyCode,
                        correctedCurrencyCode = expense.currencyCode.takeIf { expense.correctionLearningOriginalCurrencyCode != null },
                        originalRemark = expense.correctionLearningOriginalRemark,
                        correctedRemark = expense.userRemark.orEmpty().takeIf { expense.correctionLearningOriginalRemark != null },
                        originalL1 = originalL1,
                        originalL2 = originalL2,
                        correctedL1 = expense.l1Category,
                        correctedL2 = expense.l2Category,
                        decisionSource = if (recoveredAfterSave) "SAVE_RECOVERY" else "HISTORICAL_BACKFILL",
                        correctedRuleId = expense.appliedRuleId,
                        normalizedMerchant = expense.normalizedMerchant,
                        safeProductSemantic = semantic,
                        evidenceState = "HISTORICAL",
                        consentAtCreation = false,
                        localApplied = applicable,
                        status = when {
                            recoveredAfterSave && applicable -> "RECOVERED_AFTER_SAVE"
                            recoveredAfterSave -> "RECOVERED_NEEDS_SEMANTIC"
                            applicable -> "BACKFILLED_LOCAL"
                            else -> "BACKFILLED_NEEDS_SEMANTIC"
                        },
                        statusReason = if (applicable) {
                            if (recoveredAfterSave) {
                                "账单已先保存；学习事件已从本地恢复快照补齐，不会自动外发给 AI"
                            } else {
                                "已从历史人工分类建立本地记忆；不会自动外发给 AI"
                            }
                        } else {
                            if (recoveredAfterSave) {
                                "账单已先保存；学习事件已恢复，但可用商品语义不足，未自动应用"
                            } else {
                                "历史修正已登记，但可用商品语义不足，未自动应用"
                            }
                        },
                        createdAt = now,
                        updatedAt = now
                    )
                )
                if (applicable) {
                    correctionDao.insertMemory(
                        PersonalCategoryMemoryEntity(
                            eventId = eventId,
                            expenseId = expense.id,
                            normalizedMerchant = expense.normalizedMerchant,
                            productFingerprint = semantic,
                            l1Category = expense.l1Category,
                            l2Category = expense.l2Category,
                            specificity = "MERCHANT_PRODUCT",
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                if (recoveredAfterSave) {
                    expenseDao.clearCorrectionLearningRecovery(expense.id)
                }
            }
        }
        return expenses.size == BATCH_SIZE
    }

    private companion object {
        const val BATCH_SIZE = 50
    }
}
