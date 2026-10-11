package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvidenceLinkIntegrityServiceTest {
    @Test
    fun `deleting a ledger row preserves linked evidence as reviewable`() = runTest {
        val screenshots = FakeIntegrityScreenshotEvidenceDao(
            mutableListOf(
                screenshot(id = 1, linkedExpenseId = 13185L),
                screenshot(id = 2, linkedExpenseId = 13186L)
            )
        )
        val notifications = FakeIntegrityNotificationEvidenceDao(
            mutableListOf(
                notification(id = 3, linkedExpenseId = 13185L),
                notification(id = 4, linkedExpenseId = 13186L)
            )
        )
        val service = EvidenceLinkIntegrityService(screenshots, notifications)

        val detached = service.detachDeletedExpense(13185L)

        assertEquals(1, detached.screenshotCount)
        assertEquals(1, detached.notificationCount)
        screenshots.rows.first().also { evidence ->
            assertNull(evidence.linkedExpenseId)
            assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, evidence.decision)
            assertTrue(evidence.decisionReason.contains("关联流水已删除"))
        }
        notifications.rows.first().also { evidence ->
            assertNull(evidence.linkedExpenseId)
            assertEquals(NotificationCaptureDecision.REQUIRES_REVIEW, evidence.decision)
            assertTrue(evidence.decisionReason.contains("关联流水已删除"))
        }
        assertEquals(13186L, screenshots.rows.last().linkedExpenseId)
        assertEquals(13186L, notifications.rows.last().linkedExpenseId)
    }

    @Test
    fun `deletion never materializes the whole evidence archive`() = runTest {
        val screenshots = FakeIntegrityScreenshotEvidenceDao(mutableListOf(screenshot(1, 42)), refuseArchiveRead = true)
        val notifications = FakeIntegrityNotificationEvidenceDao(mutableListOf(notification(2, 42)), refuseArchiveRead = true)
        assertEquals(DetachedEvidenceLinks(1, 1), EvidenceLinkIntegrityService(screenshots, notifications).detachDeletedExpense(42))
    }

    private fun screenshot(id: Long, linkedExpenseId: Long) = ScreenshotEvidenceEntity(
        id = id, mediaStoreId = id, contentUri = "content://screenshot/$id", capturedAt = 1,
        observedAt = 1, rawText = "screenshot", linkedExpenseId = linkedExpenseId,
        decision = ScreenshotCaptureDecision.IMPORTED, decisionReason = "captured"
    )

    private fun notification(id: Long, linkedExpenseId: Long) = NotificationEvidenceEntity(
        id = id, packageName = "pkg", appName = "App", title = "title", text = "text", rawText = "raw",
        parsedAmount = 12.0, parsedMerchant = "merchant", detectedSourceType = SourceType.ALIPAY,
        eventType = EventType.EXPENSE, timestamp = 1, linkedExpenseId = linkedExpenseId,
        dedupGroupId = null, confidence = 0.9, decision = NotificationCaptureDecision.IMPORTED,
        decisionReason = "captured"
    )
}

private class FakeIntegrityScreenshotEvidenceDao(
    val rows: MutableList<ScreenshotEvidenceEntity>,
    val refuseArchiveRead: Boolean = false
) : ScreenshotEvidenceDao {
    override fun observeAll(): Flow<List<ScreenshotEvidenceEntity>> = emptyFlow()
    override suspend fun findById(evidenceId: Long): ScreenshotEvidenceEntity? = listAll().firstOrNull { it.id == evidenceId }
    override suspend fun pendingWindowCaptures(): List<ScreenshotEvidenceEntity> = listAll().filter {
        it.sourceKind == com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.ONE_SHOT_WINDOW &&
        it.decision == com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.REQUIRES_REVIEW && it.decisionReason == "采集中"
    }
    override suspend fun detachExpense(expenseId: Long, reason: String): Int {
        val linked = rows.filter { it.linkedExpenseId == expenseId }
        linked.forEach { update(it.copy(linkedExpenseId = null,
            decision = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = it.decisionReason.takeIf(String::isNotBlank)?.plus("；$reason") ?: reason)) }
        return linked.size
    }
    override suspend fun listAll(): List<ScreenshotEvidenceEntity> = if (refuseArchiveRead) error("删除不应读取全量证据") else rows.toList()
    override fun observeLatest(): Flow<ScreenshotEvidenceEntity?> = emptyFlow()
    override suspend fun findByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? = rows.firstOrNull { it.mediaStoreId == mediaStoreId }
    override suspend fun importedForExpense(expenseId: Long): ScreenshotEvidenceEntity? =
        rows.lastOrNull { it.linkedExpenseId == expenseId && it.decision == ScreenshotCaptureDecision.IMPORTED }
    override suspend fun listAutomaticLedgerCandidates(limit: Int): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun linkAsset(evidenceId: Long, assetId: String): Int = 0
    override suspend fun countWithoutAsset(): Int = 0
    override suspend fun deleteAll(): Int = rows.size.also { rows.clear() }
    override suspend fun insert(evidence: ScreenshotEvidenceEntity): Long = evidence.id
    override suspend fun update(evidence: ScreenshotEvidenceEntity) {
        rows[rows.indexOfFirst { it.id == evidence.id }] = evidence
    }
}

private class FakeIntegrityNotificationEvidenceDao(
    val rows: MutableList<NotificationEvidenceEntity>,
    val refuseArchiveRead: Boolean = false
) : NotificationEvidenceDao {
    override fun observeAll(): Flow<List<NotificationEvidenceEntity>> = emptyFlow()
    override suspend fun detachExpense(expenseId: Long, reason: String): Int {
        val linked = rows.filter { it.linkedExpenseId == expenseId }
        linked.forEach { update(it.copy(linkedExpenseId = null,
            decision = com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision.REQUIRES_REVIEW,
            decisionReason = it.decisionReason.takeIf(String::isNotBlank)?.plus("；$reason") ?: reason)) }
        return linked.size
    }
    override suspend fun listAll(): List<NotificationEvidenceEntity> = if (refuseArchiveRead) error("删除不应读取全量证据") else rows.toList()
    override suspend fun deleteAll(): Int = rows.size.also { rows.clear() }
    override suspend fun insert(evidence: NotificationEvidenceEntity): Long = evidence.id
    override suspend fun update(evidence: NotificationEvidenceEntity) {
        rows[rows.indexOfFirst { it.id == evidence.id }] = evidence
    }
}
