package com.nanzhufeng.expensecapture.data.review

import com.nanzhufeng.expensecapture.data.db.CaptureReviewDao
import com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class RoomCaptureReviewRepository(
    private val dao: CaptureReviewDao,
    private val screenshotEvidenceDao: ScreenshotEvidenceDao? = null,
    private val notificationEvidenceDao: NotificationEvidenceDao? = null,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val categoryCatalogs: Flow<CategoryRuntimeCatalog> = flowOf(CategoryRuntimeCatalog.defaults()),
    private val categoryCatalogSnapshot: suspend () -> CategoryRuntimeCatalog = { CategoryRuntimeCatalog.defaults() },
    private val pendingReadPolicy: (CaptureReviewCase, CategoryRuntimeCatalog) -> CaptureReviewCase = { case, _ -> case }
) : CaptureReviewRepository {
    override fun observePending(): Flow<List<CaptureReviewCase>> =
        combine(dao.observePending(), categoryCatalogs) { rows, categoryCatalog ->
            rows.map(::toCase).map { case -> pendingReadPolicy(case, categoryCatalog) }
        }

    override fun observePendingCount(): Flow<Int> =
        dao.observePending().map { it.size }

    override suspend fun get(taskKey: String): CaptureReviewCase? =
        dao.get(taskKey)?.let(::toCase)?.let { case ->
            pendingReadPolicy(case, categoryCatalogSnapshot())
        }

    override suspend fun createPending(case: CaptureReviewCase): Boolean {
        val entity = toEntity(case)
        if (dao.insertIgnore(entity) != -1L) return true
        // A retry refreshes only an unresolved case with the same task identity.
        // Preserve its creation time, evidence link and any completed user decision.
        if (case.state == CaptureReviewState.PENDING) {
            dao.refreshPending(entity.taskKey, entity.reasonCode, entity.reasonMessage,
                entity.draftJson, entity.issuesJson, entity.updatedAt)
        }
        return false
    }

    override suspend fun completeImported(
        taskKey: String,
        edited: Boolean,
        expenseId: Long,
        duplicate: Boolean,
        reason: String,
        now: Long
    ) {
        val state = if (edited) CaptureReviewState.IMPORTED_EDITED else CaptureReviewState.IMPORTED_CONFIRMED
        val message = reason.ifBlank { if (duplicate) "已关联重复流水" else "已确认录入" }
        val review = dao.get(taskKey) ?: return
        runInTransaction {
            dao.complete(taskKey, state, expenseId, message, now)
            when (review.sourceKind) {
                CaptureReviewSourceKind.SCREENSHOT -> screenshotEvidenceDao?.findById(review.sourceEvidenceId)?.let { evidence ->
                    screenshotEvidenceDao.update(
                        evidence.copy(
                            linkedExpenseId = expenseId,
                            decision = if (duplicate) ScreenshotCaptureDecision.DUPLICATE else ScreenshotCaptureDecision.IMPORTED,
                            decisionReason = message
                        )
                    )
                }
                CaptureReviewSourceKind.NOTIFICATION -> notificationEvidenceDao?.findById(review.sourceEvidenceId)?.let { evidence ->
                    notificationEvidenceDao.update(
                        evidence.copy(
                            linkedExpenseId = expenseId,
                            decision = if (duplicate) NotificationCaptureDecision.DUPLICATE else NotificationCaptureDecision.IMPORTED,
                            decisionReason = message
                        )
                    )
                }
                CaptureReviewSourceKind.MANUAL_IMAGE, CaptureReviewSourceKind.TABLE_ROW -> Unit
            }
        }
    }

    override suspend fun markUserRejected(taskKey: String, now: Long) {
        dao.reject(taskKey, now)
    }

    private fun toEntity(case: CaptureReviewCase) = CaptureReviewEntity(
        taskKey = case.taskKey,
        sourceKind = case.sourceKind,
        sourceEvidenceId = case.sourceEvidenceId,
        state = case.state,
        reasonCode = case.reasonCode,
        reasonMessage = case.reasonMessage,
        draftJson = json.encodeToString(case.draft),
        issuesJson = json.encodeToString(case.issues),
        linkedExpenseId = case.linkedExpenseId,
        createdAt = case.createdAt,
        updatedAt = case.updatedAt
    )

    private fun toCase(entity: CaptureReviewEntity) = CaptureReviewCase(
        taskKey = entity.taskKey,
        sourceKind = entity.sourceKind,
        sourceEvidenceId = entity.sourceEvidenceId,
        state = entity.state,
        reasonCode = entity.reasonCode,
        reasonMessage = entity.reasonMessage,
        draft = json.decodeFromString<CaptureReviewDraft>(entity.draftJson),
        issues = json.decodeFromString<List<CaptureReviewIssue>>(entity.issuesJson),
        linkedExpenseId = entity.linkedExpenseId,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )

    private companion object {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    }
}
