package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.test.RecordingLedgerMutationService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureReviewCoordinatorTest {
    @Test fun hiddenMerchantIsNotAUserConfirmationRequirement() = runTest {
        val mutations = RecordingLedgerMutationService().apply { nextAutomaticResult = LedgerMutationResult.Created(99L) }
        val result = CaptureReviewCoordinator(FakeRepository(reviewCase(completeDraft().copy(merchant = null))), mutations).confirm("screenshot:251")
        assertEquals(CaptureReviewActionResult.Imported(99L), result)
        assertEquals("", mutations.recordedEvent?.merchant)
        assertEquals(true, mutations.recordedEvent?.manuallyConfirmed)
    }
    @Test
    fun unknownDirectionAndRemovedCategoryRequireCorrectionBeforeWrite() = runTest {
        for ((draft, field) in listOf(
            completeDraft().copy(eventType = com.nanzhufeng.expensecapture.domain.model.EventType.ABNORMAL) to "eventType",
            completeDraft().copy(l2Category = "已删除分类") to "category"
        )) {
            val mutations = RecordingLedgerMutationService()
            val result = CaptureReviewCoordinator(FakeRepository(reviewCase(draft)), mutations).confirm("screenshot:251")
            assertEquals(CaptureReviewActionResult.NeedsFields(setOf(field)), result)
            assertNull(mutations.recordedEvent)
        }
    }

    @Test
    fun nonFiniteAmountsCannotEnableConfirmationOrReachLedger() = runTest {
        for (amount in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val draft = completeDraft().copy(amount = amount)
            org.junit.Assert.assertFalse(draft.canConfirmDirectly)
            val mutations = RecordingLedgerMutationService()
            val result = CaptureReviewCoordinator(FakeRepository(reviewCase(draft)), mutations).confirm("screenshot:251")
            assertEquals(CaptureReviewActionResult.NeedsFields(setOf("amount")), result)
            assertNull(mutations.recordedEvent)
        }
    }

    @Test
    fun finalRemarkSurvivesReviewSerializationAndConfirmationWithoutReplacingProductEvidence() = runTest {
        val original = completeDraft().copy(ledgerNote = "清泉 饮用水 12.9L", userRemark = "清泉 饮用水 12.9L")
        val encoded = kotlinx.serialization.json.Json.encodeToString(CaptureReviewDraft.serializer(), original)
        val restored = kotlinx.serialization.json.Json.decodeFromString(CaptureReviewDraft.serializer(), encoded)
        val mutations = RecordingLedgerMutationService().apply { nextAutomaticResult = LedgerMutationResult.Created(99L) }
        CaptureReviewCoordinator(FakeRepository(reviewCase(restored)), mutations).confirm("screenshot:251")
        assertEquals(original.userRemark, mutations.recordedEvent?.userRemark)
        assertEquals(original.ledgerNote, mutations.recordedEvent?.ledgerNote)
        assertEquals(original.userRemark, restored.displayRemark)
    }

    @Test
    fun editingAndClearingFinalRemarkNeverChangesProductEvidenceOrRestoresFallback() = runTest {
        val original = completeDraft().copy(ledgerNote = "商品语义", userRemark = "原备注")
        val cleared = original.withUserRemark("   ")
        assertEquals("", cleared.displayRemark)
        assertEquals("商品语义", cleared.ledgerNote)
        val mutations = RecordingLedgerMutationService().apply { nextAutomaticResult = LedgerMutationResult.Created(99L) }
        CaptureReviewCoordinator(FakeRepository(reviewCase(original)), mutations).confirm("screenshot:251", cleared)
        assertEquals("", mutations.recordedEvent?.userRemark)
        assertEquals("商品语义", mutations.recordedEvent?.ledgerNote)
    }

    @Test
    fun oldReviewPayloadWithoutFinalRemarkRemainsReadable() {
        val draft = kotlinx.serialization.json.Json.decodeFromString(CaptureReviewDraft.serializer(), """{"ledgerNote":"旧备注"}""")
        assertNull(draft.userRemark)
        assertEquals("旧备注", draft.displayRemark)
    }

    @Test
    fun incompleteDraftNeverWritesLedger() = runTest {
        val mutations = RecordingLedgerMutationService()
        val repository = FakeRepository(reviewCase(draft = CaptureReviewDraft(amount = 12.0)))

        val result = CaptureReviewCoordinator(repository, mutations).confirm("screenshot:251")

        assertEquals(CaptureReviewActionResult.NeedsFields(setOf("timestamp", "category")), result)
        assertNull(mutations.recordedEvent)
        assertEquals(CaptureReviewState.PENDING, repository.case.state)
    }

    @Test
    fun confirmationWritesOnceAndRecordsEditedState() = runTest {
        val mutations = RecordingLedgerMutationService().apply { nextAutomaticResult = LedgerMutationResult.Created(88L) }
        val repository = FakeRepository(reviewCase())
        val coordinator = CaptureReviewCoordinator(repository, mutations, nowMillis = { 2_000L })

        assertEquals(CaptureReviewActionResult.Imported(88L), coordinator.confirm("screenshot:251"))
        assertEquals(CaptureReviewActionResult.Imported(88L), coordinator.confirm("screenshot:251"))
        assertEquals(1, mutations.automaticRecordCount)
        assertEquals(CaptureReviewState.IMPORTED_CONFIRMED, repository.case.state)

        val editedRepository = FakeRepository(reviewCase())
        val edited = CaptureReviewCoordinator(editedRepository, mutations, nowMillis = { 3_000L }).confirm(
            "screenshot:251", reviewCase().draft.copy(merchant = "已修改商户")
        )
        assertEquals(CaptureReviewActionResult.Imported(88L), edited)
        assertEquals(CaptureReviewState.IMPORTED_EDITED, editedRepository.case.state)
    }

    @Test
    fun confirmationPreservesModelRemarkInsteadOfClearingIt() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextAutomaticResult = LedgerMutationResult.Created(99L)
        }
        val repository = FakeRepository(
            reviewCase(draft = completeDraft().copy(ledgerNote = "云资源托管"))
        )

        val result = CaptureReviewCoordinator(repository, mutations).confirm("screenshot:251")

        assertEquals(CaptureReviewActionResult.Imported(99L), result)
        assertEquals("云资源托管", mutations.recordedEvent?.ledgerNote)
    }

    @Test
    fun rejectionResolvesTaskWithoutLedgerMutationAndDismissKeepsPending() = runTest {
        val mutations = RecordingLedgerMutationService()
        val repository = FakeRepository(reviewCase())
        val coordinator = CaptureReviewCoordinator(repository, mutations)

        coordinator.dismiss("screenshot:251")
        assertEquals(CaptureReviewState.PENDING, repository.case.state)
        assertEquals(CaptureReviewActionResult.RejectedByUser, coordinator.reject("screenshot:251"))
        assertEquals(CaptureReviewState.USER_REJECTED, repository.case.state)
        assertEquals(0, mutations.automaticRecordCount)
    }

    private fun reviewCase(draft: CaptureReviewDraft = completeDraft()) = CaptureReviewCase(
        taskKey = "screenshot:251", sourceKind = CaptureReviewSourceKind.SCREENSHOT, sourceEvidenceId = 251L,
        state = CaptureReviewState.PENDING, reasonCode = CaptureReviewIssueCode.MERCHANT_CONFLICT,
        reasonMessage = "请确认商户", draft = draft, issues = emptyList(), createdAt = 1_000L, updatedAt = 1_000L
    )

    private fun completeDraft() = CaptureReviewDraft(
        amount = 12.0, merchant = "测试商户", timestamp = 1_000L,
        l1Category = L1Category.FOOD, l2Category = "零食水果"
    )

    private class FakeRepository(initial: CaptureReviewCase) : CaptureReviewRepository {
        var case = initial
        override fun observePending(): Flow<List<CaptureReviewCase>> = flowOf(listOf(case).filter { it.state == CaptureReviewState.PENDING })
        override fun observePendingCount(): Flow<Int> = flowOf(if (case.state == CaptureReviewState.PENDING) 1 else 0)
        override suspend fun get(taskKey: String): CaptureReviewCase? = case.takeIf { it.taskKey == taskKey }
        override suspend fun createPending(case: CaptureReviewCase): Boolean = false
        override suspend fun completeImported(taskKey: String, edited: Boolean, expenseId: Long, duplicate: Boolean, reason: String, now: Long) {
            case = case.copy(state = if (edited) CaptureReviewState.IMPORTED_EDITED else CaptureReviewState.IMPORTED_CONFIRMED, linkedExpenseId = expenseId, updatedAt = now)
        }
        override suspend fun markUserRejected(taskKey: String, now: Long) { case = case.copy(state = CaptureReviewState.USER_REJECTED, updatedAt = now) }
    }
}
