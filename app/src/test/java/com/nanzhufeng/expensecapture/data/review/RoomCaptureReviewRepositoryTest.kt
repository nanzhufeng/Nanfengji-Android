package com.nanzhufeng.expensecapture.data.review

import com.nanzhufeng.expensecapture.data.db.CaptureReviewDao
import com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPendingReviewReadPolicy
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomCaptureReviewRepositoryTest {
    @Test
    fun retryRefreshesPendingResultWithoutReopeningCompletedCase() = runTest {
        val repository = RoomCaptureReviewRepository(FakeCaptureReviewDao())
        val original = reviewCase()
        repository.createPending(original)
        val updated = original.copy(reasonCode = CaptureReviewIssueCode.MODEL_NOT_TRANSACTION,
            reasonMessage = "模型判断该图片不是交易截图", draft = CaptureReviewDraft(rawText = "原始证据"),
            issues = emptyList(), createdAt = 2000L, updatedAt = 2000L)
        assertFalse(repository.createPending(updated))
        val pending = repository.observePending().first().single()
        assertEquals(updated.reasonMessage, pending.reasonMessage)
        assertEquals(updated.draft, pending.draft)
        assertEquals(original.createdAt, pending.createdAt)
        repository.markUserRejected(original.taskKey, 3000L)
        repository.createPending(original)
        assertTrue(repository.observePending().first().isEmpty())
        assertEquals(updated.reasonMessage, repository.get(original.taskKey)?.reasonMessage)
        assertEquals(3000L, repository.get(original.taskKey)?.updatedAt)
    }

    @Test
    fun sameEvidenceCreatesOnlyOnePendingReviewCase() = runTest {
        val repository = RoomCaptureReviewRepository(FakeCaptureReviewDao())
        val original = reviewCase()

        assertTrue(repository.createPending(original))
        assertFalse(repository.createPending(original.copy(taskKey = "screenshot:other-key")))

        val pending = repository.observePending().first()
        assertEquals(1, pending.size)
        assertEquals("screenshot:251", pending.single().taskKey)
        assertEquals(251L, pending.single().sourceEvidenceId)
        assertEquals(
            listOf("满佳喜超市", "查看权益"),
            pending.single().issues.single().candidateValues
        )
    }

    @Test
    fun rejectingCaseHidesItButRetainsOriginalEvidenceLink() = runTest {
        val repository = RoomCaptureReviewRepository(FakeCaptureReviewDao())
        repository.createPending(reviewCase())

        repository.markUserRejected("screenshot:251", now = 2_000L)

        assertTrue(repository.observePending().first().isEmpty())
        val retained = requireNotNull(repository.get("screenshot:251"))
        assertEquals(CaptureReviewState.USER_REJECTED, retained.state)
        assertEquals(251L, retained.sourceEvidenceId)
        assertNull(retained.linkedExpenseId)
    }

    @Test
    fun pendingReviewCountMatchesPendingReviewCases() = runTest {
        val repository = RoomCaptureReviewRepository(FakeCaptureReviewDao())
        repository.createPending(
            reviewCase().copy(
                taskKey = "screenshot:auto",
                sourceEvidenceId = 252L,
                reasonCode = CaptureReviewIssueCode.STATUS_UNCERTAIN,
                issues = listOf(
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.STATUS_UNCERTAIN,
                        "交易状态仍需确认"
                    )
                )
            )
        )

        assertEquals(1, repository.observePendingCount().first())
        assertEquals(1, repository.observePending().first().size)
    }

    @Test
    fun currentScreenshotReadPolicyIsAppliedToObservedAndDirectPendingReads() = runTest {
        val dao = FakeCaptureReviewDao()
        val repository = RoomCaptureReviewRepository(
            dao = dao,
            pendingReadPolicy = ScreenshotPendingReviewReadPolicy::apply
        )
        repository.createPending(reviewCase())

        val observed = repository.observePending().first().single()
        val direct = requireNotNull(repository.get("screenshot:251"))
        val stored = dao.listAll().single()

        assertEquals("满佳喜超市", observed.draft.merchant)
        assertEquals(CaptureReviewIssueCode.STATUS_UNCERTAIN, observed.reasonCode)
        assertEquals("零食水果", observed.draft.l2Category)
        assertEquals(observed, direct)
        assertTrue(stored.issuesJson.contains("查看权益"))
    }

    private fun reviewCase() = CaptureReviewCase(
        taskKey = "screenshot:251",
        sourceKind = CaptureReviewSourceKind.SCREENSHOT,
        sourceEvidenceId = 251L,
        state = CaptureReviewState.PENDING,
        reasonCode = CaptureReviewIssueCode.MERCHANT_CONFLICT,
        reasonMessage = "商户候选不一致，请确认商家后再录入。",
        draft = CaptureReviewDraft(amount = 27.25, rawText = "订单实付款 27.25"),
        issues = listOf(
            CaptureReviewIssue(
                code = CaptureReviewIssueCode.MERCHANT_CONFLICT,
                message = "识别到多个商户名称。",
                candidateValues = listOf("满佳喜超市", "查看权益")
            )
        ),
        createdAt = 1_000L,
        updatedAt = 1_000L
    )

    private class FakeCaptureReviewDao : CaptureReviewDao {
        private val rows = linkedMapOf<String, CaptureReviewEntity>()

        override suspend fun listAll(): List<CaptureReviewEntity> = rows.values.toList()

        override suspend fun deleteAll(): Int = rows.size.also { rows.clear() }
        private val updates = MutableStateFlow(emptyList<CaptureReviewEntity>())

        override fun observePending(): Flow<List<CaptureReviewEntity>> = updates.map { rows ->
            rows.filter { it.state == CaptureReviewState.PENDING }
                .sortedWith(compareByDescending<CaptureReviewEntity> { it.createdAt }.thenByDescending { it.taskKey })
        }

        override fun observePendingCount(): Flow<Int> = observePending().map { it.size }

        override suspend fun get(taskKey: String): CaptureReviewEntity? = rows[taskKey]

        override suspend fun insertIgnore(entity: CaptureReviewEntity): Long {
            if (rows.containsKey(entity.taskKey) || rows.values.any {
                    it.sourceKind == entity.sourceKind && it.sourceEvidenceId == entity.sourceEvidenceId
                }) return -1L
            rows[entity.taskKey] = entity
            publish()
            return rows.size.toLong()
        }

        override suspend fun refreshPending(taskKey: String, reasonCode: CaptureReviewIssueCode,
            reason: String, draftJson: String, issuesJson: String, now: Long): Int {
            val existing = rows[taskKey]?.takeIf { it.state == CaptureReviewState.PENDING } ?: return 0
            rows[taskKey] = existing.copy(reasonCode = reasonCode, reasonMessage = reason,
                draftJson = draftJson, issuesJson = issuesJson, updatedAt = now)
            publish()
            return 1
        }

        override suspend fun complete(
            taskKey: String,
            state: CaptureReviewState,
            expenseId: Long,
            reason: String,
            now: Long
        ): Int {
            val existing = rows[taskKey] ?: return 0
            rows[taskKey] = existing.copy(
                state = state,
                linkedExpenseId = expenseId,
                reasonMessage = reason,
                updatedAt = now
            )
            publish()
            return 1
        }

        override suspend fun reject(taskKey: String, now: Long): Int {
            val existing = rows[taskKey] ?: return 0
            rows[taskKey] = existing.copy(state = CaptureReviewState.USER_REJECTED, updatedAt = now)
            publish()
            return 1
        }

        private fun publish() {
            updates.value = rows.values.toList()
        }
    }
}
