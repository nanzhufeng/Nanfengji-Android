package com.nanzhufeng.expensecapture.data.capture

import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiEnrichmentResult
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.*
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.data.screenshot.*
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.capture.review.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OneShotCaptureProcessorTest {
    @Test fun stageDisplayFailureCannotPreventNormalRecording() = runTest {
        val fixture = Fixture()
        val result = fixture.processor(StandardTestDispatcher(testScheduler)) { model() }
            .process(byteArrayOf(1), capturedAt, onStage = { error("显示不可用") }) { true }
        assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
        assertEquals(1, fixture.saved.size)
    }
    private val capturedAt = 1_789_191_980_000L
    private fun model() = ScreenshotAiEnrichmentResult(emptyList(), ScreenshotAiFieldCandidate(
        merchant = "测试便利店", amount = 12.5, categoryHint = "饮食消费/零食水果",
        platform = "淘宝", transactionTimeText = "2026-09-12 12:19:40", eventType = "EXPENSE"))

    @Test fun `active image uses private evidence model and the existing ledger decision`() = runTest {
        val fixture = Fixture()
        val processor = fixture.processor(StandardTestDispatcher(testScheduler)) {
            assertEquals("采集中", fixture.rows.values.single().decisionReason)
            assertNull(fixture.rows.values.single().mediaStoreId)
            model()
        }
        val stages = mutableListOf<CaptureProcessingStage>()
        val result = processor.process(byteArrayOf(1, 2, 3), capturedAt, onStage = { stages += it }) { true }
        assertEquals(listOf(CaptureProcessingStage.SAVING_EVIDENCE, CaptureProcessingStage.RECOGNIZING, CaptureProcessingStage.RECORDING), stages)
        assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
        assertEquals(12.5, fixture.saved.single().amount, 0.0)
        assertEquals(EvidenceAssetSource.ONE_SHOT_WINDOW, fixture.inputs.single().source)
        assertEquals(EvidenceAssetSource.ONE_SHOT_WINDOW, fixture.rows.values.single().sourceKind)
        assertEquals("", fixture.rows.values.single().contentUri)
        assertEquals(1L, fixture.rows.values.single().linkedExpenseId)
    }

    @Test fun `model timeout preserves a clickable review and never fabricates a ledger entry`() = runTest {
        val fixture = Fixture()
        val result = fixture.processor(StandardTestDispatcher(testScheduler)) { delay(5_000); model() }
            .process(byteArrayOf(1), capturedAt) { true }
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
        assertEquals("screenshot:1", result.reviewTaskKey)
        assertTrue(fixture.saved.isEmpty())
        assertNotNull(fixture.reviews[result.reviewTaskKey])
        assertNotNull(fixture.rows.values.single().assetId)
    }

    @Test fun `missing final model remark still requires review even when other fields exist`() = runTest {
        val fixture = Fixture()
        val result = fixture.processor(StandardTestDispatcher(testScheduler)) { model().copy(failureReason = "模型结果校验失败") }
            .process(byteArrayOf(1), capturedAt) { true }
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
        assertTrue(fixture.saved.isEmpty())
        assertEquals(12.5, fixture.reviews[result.reviewTaskKey]?.draft?.amount ?: 0.0, 0.0)
        assertEquals(CaptureReviewIssueCode.MODEL_FAILURE, fixture.reviews[result.reviewTaskKey]?.reasonCode)
    }

    @Test fun `historical provider failure cannot block complete model result from being recorded`() = runTest {
        val fixture = Fixture()
        val ready = model().let { it.copy(modelCandidate = it.modelCandidate?.copy(ledgerRemark = "购买零食"),
            failureReason = "前一个模型识别不完整") }
        val result = fixture.processor(StandardTestDispatcher(testScheduler)) { ready }
            .process(byteArrayOf(1), capturedAt) { true }
        assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
        assertEquals(1, fixture.saved.size)
        assertEquals("购买零食", fixture.saved.single().userRemark)
        assertTrue(fixture.reviews.isEmpty())
    }

    @Test fun `cancellation during model IO persists review without writing a transaction`() = runTest {
        val fixture = Fixture()
        val started = CompletableDeferred<Unit>()
        val processor = fixture.processor(StandardTestDispatcher(testScheduler)) {
            started.complete(Unit); awaitCancellation()
        }
        val job = launch { processor.process(byteArrayOf(1), capturedAt) { true } }
        started.await(); job.cancelAndJoin()
        assertTrue(fixture.saved.isEmpty())
        assertEquals(CaptureReviewState.PENDING, fixture.reviews["screenshot:1"]?.state)
        assertTrue(fixture.rows.values.single().decisionReason.contains("中断"))
    }

    @Test fun `revoked consent after model response blocks commit and retains review`() = runTest {
        val fixture = Fixture()
        var enabled = true
        val result = fixture.processor(StandardTestDispatcher(testScheduler)) { enabled = false; model() }
            .process(byteArrayOf(1), capturedAt) { enabled }
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
        assertTrue(fixture.saved.isEmpty())
    }

    @Test fun `completed evidence cannot be committed twice`() = runTest {
        val fixture = Fixture()
        val processor = fixture.processor(StandardTestDispatcher(testScheduler)) { model() }
        processor.process(byteArrayOf(1), capturedAt) { true }
        val evidence = fixture.rows.values.single()
        fixture.coordinator.finishWindowCapture(evidence, emptyList(), model().modelCandidate, null)
        assertEquals(1, fixture.saved.size)
    }

    @Test fun `process restart recovers pending image without invoking model or ledger`() = runTest {
        val fixture = Fixture()
        fixture.coordinator.beginWindowCapture("private-image", capturedAt)
        fixture.coordinator.recoverInterruptedWindowCaptures()
        assertTrue(fixture.saved.isEmpty())
        assertEquals(1, fixture.reviews.size)
        fixture.coordinator.recoverInterruptedWindowCaptures()
        assertEquals(1, fixture.reviews.size)
    }

    private class Fixture : ScreenshotCapturePersistence, CaptureReviewRepository, ImageEvidenceStore {
        val rows = linkedMapOf<Long, ScreenshotEvidenceEntity>()
        val saved = mutableListOf<ParsedExpenseEvent>()
        val reviews = linkedMapOf<String, CaptureReviewCase>()
        val inputs = mutableListOf<EvidenceInput>()
        val coordinator = ScreenshotEvidenceCoordinator(this, reviewRepository = this, modelRequired = true)
        fun processor(dispatcher: CoroutineDispatcher, model: suspend (EvidenceAssetEntity) -> ScreenshotAiEnrichmentResult) =
            OneShotCaptureProcessor(this, coordinator, model, dispatcher, timeoutMillis = 1_000)
        override suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult {
            inputs += input
            assertTrue(input.open().use { it.readBytes() }.isNotEmpty())
            return EvidenceImportResult.Stored(EvidenceAssetEntity("private-image", "a".repeat(64), "originals/private.png",
                "image/png", "png", 3, 100, 100, EvidenceAssetSource.ONE_SHOT_WINDOW,
                EvidenceAssetStatus.AVAILABLE, createdAt = 1, updatedAt = 1), false)
        }
        override fun open(asset: EvidenceAssetEntity) = byteArrayOf(1).inputStream()
        override suspend fun discardIfUnreferenced(assetId: String) = false
        override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long {
            val id = rows.size + 1L; rows[id] = evidence.copy(id = id); return id
        }
        override suspend fun findEvidenceById(id: Long) = rows[id]
        override suspend fun pendingWindowCaptures() = rows.values.filter { it.decisionReason == "采集中" }
        override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) { rows[evidence.id] = evidence }
        override suspend fun saveParsedEvent(event: ParsedExpenseEvent, provenDistinctOrder: Boolean,
            hasExplicitOrderTime: Boolean): NotificationLedgerWriteResult {
            saved += event; return NotificationLedgerWriteResult(saved.size.toLong(), true)
        }
        override fun observePending() = flowOf(reviews.values.toList())
        override fun observePendingCount() = flowOf(reviews.size)
        override suspend fun get(taskKey: String) = reviews[taskKey]
        override suspend fun createPending(case: CaptureReviewCase): Boolean { reviews[case.taskKey] = case; return true }
        override suspend fun completeImported(taskKey: String, edited: Boolean, expenseId: Long,
            duplicate: Boolean, reason: String, now: Long) = Unit
        override suspend fun markUserRejected(taskKey: String, now: Long) = Unit
    }
}
