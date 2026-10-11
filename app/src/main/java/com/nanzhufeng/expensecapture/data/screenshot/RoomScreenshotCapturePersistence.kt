package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionCoordinator
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice

class RoomScreenshotCapturePersistence(
    private val evidenceDao: ScreenshotEvidenceDao,
    private val mutations: LedgerMutationService,
    private val subscriptionCoordinator: SubscriptionCoordinator? = null,
    private val mutationGate: LedgerMutationGate = LedgerMutationGate(),
    private val readExpense: suspend (Long) -> com.nanzhufeng.expensecapture.data.db.ExpenseEntity? = { null }
) : ScreenshotCapturePersistence {
    override suspend fun recordedReceipt(expenseId: Long): CaptureReceipt? = readExpense(expenseId)?.takeUnless { it.hiddenFromDefaultViews }?.let {
        CaptureReceipt(it.id, it.amount, it.currencyCode, it.merchant,
            "${it.l1Category.label} / ${it.l2Category}", it.timestamp)
    }
    override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long = mutationGate.withWritePermit { evidenceDao.insert(evidence) }
    override suspend fun findEvidenceByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? =
        evidenceDao.findByMediaStoreId(mediaStoreId)
    override suspend fun findEvidenceById(id: Long) = evidenceDao.findById(id)
    override suspend fun pendingWindowCaptures() = evidenceDao.pendingWindowCaptures()
    override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) = mutationGate.withWritePermit { evidenceDao.update(evidence) }
    override suspend fun saveParsedEvent(
        event: ParsedExpenseEvent,
        provenDistinctOrder: Boolean,
        hasExplicitOrderTime: Boolean
    ): NotificationLedgerWriteResult {
        subscriptionCoordinator?.findCapturedMatch(event)?.let { expenseId ->
            return NotificationLedgerWriteResult(expenseId, inserted = false, matchedSubscriptionPlan = true)
        }
        return when (val result = mutations.recordAutomaticEvent(
            event = event,
            policy = if (provenDistinctOrder) {
                AutomaticEventPolicy.PROVEN_DISTINCT_ORDER
            } else if (hasExplicitOrderTime) {
                AutomaticEventPolicy.SCREENSHOT_ORDER_TIME
            } else {
                AutomaticEventPolicy.SCREENSHOT_WINDOW
            }
        )) {
            is LedgerMutationResult.Created -> NotificationLedgerWriteResult(result.expenseId, true)
            is LedgerMutationResult.Duplicate -> NotificationLedgerWriteResult(result.expenseId, false)
            is LedgerMutationResult.Updated -> NotificationLedgerWriteResult(
                expenseId = result.expenseId,
                inserted = false,
                repairedExisting = true
            )
            is LedgerMutationResult.Rejected -> NotificationLedgerWriteResult(
                expenseId = 0L,
                inserted = false,
                requiresReview = true,
                reviewReason = result.reason
            )
            else -> error("截图流水写入返回了不支持的结果：$result")
        }
    }

    override suspend fun listAutomaticLedgerCandidates(): List<ScreenshotEvidenceEntity> =
        evidenceDao.listAutomaticLedgerCandidates(limit = 24)

    override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> =
        evidenceDao.listRecentResolvedEvidence(start, end)

    override suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> =
        evidenceDao.listDedupHistory()

    override suspend fun repairLinkedAutomaticExpense(
        evidence: ScreenshotEvidenceEntity,
        event: ParsedExpenseEvent
    ): Boolean {
        val expenseId = evidence.linkedExpenseId ?: return false
        if (evidence.sourceKind !in setOf(com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.AUTO_SCREENSHOT, com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.ONE_SHOT_WINDOW)) return false
        return when (mutations.repairAutomaticExpense(expenseId, event)) {
            is LedgerMutationResult.Updated -> true
            is LedgerMutationResult.Rejected -> false
            else -> false
        }
    }

    override suspend fun reconcileLinkedAutomaticCategory(
        evidence: ScreenshotEvidenceEntity,
        category: CategoryChoice
    ): Boolean {
        val expenseId = evidence.linkedExpenseId ?: return false
        if (evidence.sourceKind !in setOf(com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.AUTO_SCREENSHOT, com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.ONE_SHOT_WINDOW)) return false
        return mutations.reconcileAutomaticCategory(expenseId, category) is LedgerMutationResult.Updated
    }
}
