package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao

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
        return DetachedEvidenceLinks(
            screenshotCount = screenshotEvidenceDao.detachExpense(expenseId, reason),
            notificationCount = notificationEvidenceDao.detachExpense(expenseId, reason)
        )
    }

}
