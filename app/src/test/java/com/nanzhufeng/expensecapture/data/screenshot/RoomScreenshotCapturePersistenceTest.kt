package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.test.RecordingLedgerMutationService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomScreenshotCapturePersistenceTest {
    @Test fun receiptReadsSavedFieldsAndNeverExposesHiddenLedgerRows() = runTest {
        val saved = com.nanzhufeng.expensecapture.data.db.ExpenseEntity(id = 9L, amount = 28.5,
            merchant = "最终商户", normalizedMerchant = "最终商户", rawText = "私有原始证据",
            l1Category = L1Category.FOOD, l2Category = "早中晚餐", region = Region.CN,
            timestamp = 1000, source = SourceType.MANUAL, confidence = 1.0,
            eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "receipt")
        var private = false
        val persistence = RoomScreenshotCapturePersistence(FakeScreenshotEvidenceDao(), RecordingLedgerMutationService(),
            readExpense = { id -> if (id == 9L) saved.copy(hiddenFromDefaultViews = private) else null })
        val receipt = persistence.recordedReceipt(9)!!
        assertEquals("最终商户", receipt.merchant)
        assertEquals("饮食消费 / 早中晚餐", receipt.category)
        assertEquals(28.5, receipt.amount, 0.0)
        private = true
        assertEquals(null, persistence.recordedReceipt(9))
        assertEquals(null, persistence.recordedReceipt(99))
    }

    @Test
    fun duplicateResultUsesMutationServiceExpenseIdWithoutDaoFallback() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextAutomaticResult = LedgerMutationResult.Duplicate(13_230L)
        }
        val persistence = RoomScreenshotCapturePersistence(
            evidenceDao = FakeScreenshotEvidenceDao(),
            mutations = mutations
        )

        val result = persistence.saveParsedEvent(event(), provenDistinctOrder = false)

        assertEquals(13_230L, result.expenseId)
        assertFalse(result.inserted)
        assertEquals(AutomaticEventPolicy.SCREENSHOT_WINDOW, mutations.recordedPolicy)
    }

    @Test
    fun explicitOrderTimeUsesCrossSourceReconciliationPolicy() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextAutomaticResult = LedgerMutationResult.Updated(14_622L)
        }
        val persistence = RoomScreenshotCapturePersistence(
            evidenceDao = FakeScreenshotEvidenceDao(),
            mutations = mutations
        )

        val result = persistence.saveParsedEvent(
            event = event(),
            provenDistinctOrder = false,
            hasExplicitOrderTime = true
        )

        assertEquals(14_622L, result.expenseId)
        assertFalse(result.inserted)
        assertTrue(result.repairedExisting)
        assertEquals(AutomaticEventPolicy.SCREENSHOT_ORDER_TIME, mutations.recordedPolicy)
    }

    @Test
    fun ambiguousOrderTimeMatchReturnsReviewInsteadOfThrowingOrWriting() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextAutomaticResult = LedgerMutationResult.Rejected("同额同时间存在两条候选")
        }
        val persistence = RoomScreenshotCapturePersistence(
            evidenceDao = FakeScreenshotEvidenceDao(),
            mutations = mutations
        )

        val result = persistence.saveParsedEvent(
            event = event(),
            provenDistinctOrder = false,
            hasExplicitOrderTime = true
        )

        assertTrue(result.requiresReview)
        assertEquals("同额同时间存在两条候选", result.reviewReason)
    }

    @Test
    fun automaticRepairDelegatesLinkedExpenseToMutationService() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextRepairResult = LedgerMutationResult.Updated(7L)
        }
        val persistence = RoomScreenshotCapturePersistence(
            evidenceDao = FakeScreenshotEvidenceDao(),
            mutations = mutations
        )

        val repaired = persistence.repairLinkedAutomaticExpense(evidence(7L), event())

        assertTrue(repaired)
        assertEquals(7L, mutations.repairedExpenseId)
    }

    private class FakeScreenshotEvidenceDao : ScreenshotEvidenceDao {
        override fun observeAll(): Flow<List<ScreenshotEvidenceEntity>> = flowOf(emptyList())
        override suspend fun findById(evidenceId: Long): ScreenshotEvidenceEntity? = listAll().firstOrNull { it.id == evidenceId }
    override suspend fun pendingWindowCaptures(): List<ScreenshotEvidenceEntity> = listAll().filter {
        it.sourceKind == com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.ONE_SHOT_WINDOW &&
        it.decision == com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.REQUIRES_REVIEW && it.decisionReason == "采集中"
    }
    override suspend fun detachExpense(expenseId: Long, reason: String): Int = 0
    override suspend fun listAll(): List<ScreenshotEvidenceEntity> = emptyList()
        override fun observeLatest(): Flow<ScreenshotEvidenceEntity?> = flowOf(null)
        override suspend fun findByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? = null
        override suspend fun importedForExpense(expenseId: Long): ScreenshotEvidenceEntity? = null
        override suspend fun listAutomaticLedgerCandidates(limit: Int): List<ScreenshotEvidenceEntity> = emptyList()
        override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> = emptyList()
        override suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> = emptyList()
        override suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity> = emptyList()
        override suspend fun linkAsset(evidenceId: Long, assetId: String): Int = 0
        override suspend fun countWithoutAsset(): Int = 0
        override suspend fun deleteAll(): Int = 0
        override suspend fun insert(evidence: ScreenshotEvidenceEntity): Long = 1L
        override suspend fun update(evidence: ScreenshotEvidenceEntity) = Unit
    }

    private companion object {
        fun event() = ParsedExpenseEvent(
            amount = 34.1,
            merchant = "艾炒酸奶",
            normalizedMerchant = "艾炒酸奶",
            rawText = "艾炒酸奶 ¥34.10",
            ledgerNote = "艾炒酸奶",
            l1Category = L1Category.FOOD,
            l2Category = "外卖聚餐",
            region = Region.CN,
            timestamp = 1_000L,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.9
        )

        fun evidence(expenseId: Long) = ScreenshotEvidenceEntity(
            id = 8L,
            mediaStoreId = 100L,
            contentUri = "content://screenshot/100",
            capturedAt = 1_000L,
            observedAt = 1_001L,
            rawText = "艾炒酸奶 ¥34.10",
            linkedExpenseId = expenseId,
            decision = ScreenshotCaptureDecision.IMPORTED,
            decisionReason = "已取得金额和商户",
            sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
        )
    }
}
