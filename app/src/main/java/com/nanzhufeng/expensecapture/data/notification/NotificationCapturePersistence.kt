package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionCoordinator
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

data class NotificationLedgerWriteResult(
    val expenseId: Long,
    val inserted: Boolean,
    val matchedSubscriptionPlan: Boolean = false,
    val repairedExisting: Boolean = false,
    val requiresReview: Boolean = false,
    val reviewReason: String = ""
)

interface NotificationCapturePersistence {
    suspend fun insertEvidence(evidence: NotificationEvidenceEntity): Long
    suspend fun saveParsedEvent(event: ParsedExpenseEvent): NotificationLedgerWriteResult
}

class RoomNotificationCapturePersistence(
    private val evidenceDao: NotificationEvidenceDao,
    private val mutations: LedgerMutationService,
    private val subscriptionCoordinator: SubscriptionCoordinator? = null,
    private val mutationGate: LedgerMutationGate = LedgerMutationGate()
) : NotificationCapturePersistence {
    override suspend fun insertEvidence(evidence: NotificationEvidenceEntity): Long =
        mutationGate.withWritePermit { evidenceDao.insert(evidence) }

    override suspend fun saveParsedEvent(event: ParsedExpenseEvent): NotificationLedgerWriteResult {
        subscriptionCoordinator?.findCapturedMatch(event)?.let { expenseId ->
            return NotificationLedgerWriteResult(expenseId, inserted = false, matchedSubscriptionPlan = true)
        }
        return when (val result = mutations.recordAutomaticEvent(
            event = event,
            policy = AutomaticEventPolicy.STANDARD_WINDOW
        )) {
            is LedgerMutationResult.Created -> NotificationLedgerWriteResult(result.expenseId, inserted = true)
            is LedgerMutationResult.Duplicate -> NotificationLedgerWriteResult(result.expenseId, inserted = false)
            is LedgerMutationResult.Rejected -> error("通知流水写入被拒绝：${result.reason}")
            else -> error("通知流水写入返回了不支持的结果：$result")
        }
    }
}
