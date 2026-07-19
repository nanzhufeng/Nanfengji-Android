package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision

data class DetachedEvidenceLinks(
    val screenshotCount: Int,
    val notificationCount: Int
)

/** Keeps original evidence after its ledger row is intentionally deleted. */
class EvidenceLinkIntegrityService(
    private val screenshotEvidenceDao: ScreenshotEvidenceDao,
    private val notificationEvidenceDao: NotificationEvidenceDao
) {
    suspend fun detachDeletedExpense(expenseId: Long): DetachedEvidenceLinks {
        val reason = "关联流水已删除，需重新核对"
        val screenshots = screenshotEvidenceDao.listAll()
            .filter { it.linkedExpenseId == expenseId }
            .onEach { evidence ->
                screenshotEvidenceDao.update(
                    evidence.copy(
                        linkedExpenseId = null,
                        decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                        decisionReason = evidence.decisionReason.appendIntegrityReason(reason)
                    )
                )
            }
        val notifications = notificationEvidenceDao.listAll()
            .filter { it.linkedExpenseId == expenseId }
            .onEach { evidence ->
                notificationEvidenceDao.update(
                    evidence.copy(
                        linkedExpenseId = null,
                        decision = NotificationCaptureDecision.REQUIRES_REVIEW,
                        decisionReason = evidence.decisionReason.appendIntegrityReason(reason)
                    )
                )
            }
        return DetachedEvidenceLinks(
            screenshotCount = screenshots.size,
            notificationCount = notifications.size
        )
    }

    private fun String.appendIntegrityReason(reason: String): String =
        takeIf(String::isNotBlank)?.plus("；$reason") ?: reason
}
