package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.test.RecordingLedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticLedgerRemarkCleanupTest {
    @Test
    fun previewContainsOnlyLinkedAutomaticUncorrectedScreenshotExpenses() = runTest {
        val store = FakeStore(
            evidence = listOf(
                evidence(id = 8L, expenseId = 12L, rawText = "苏州供电公司\n支付成功\n水费"),
                evidence(id = 9L, expenseId = 13L, sourceKind = EvidenceAssetSource.MANUAL_IMPORT),
                evidence(id = 10L, expenseId = 14L)
            ),
            expenses = listOf(
                expense(12L, rawText = "账单详情\n支付方式"),
                expense(13L, rawText = "整段 OCR"),
                expense(14L, rawText = "用户备注", userCorrected = true)
            )
        )
        val cleanup = AutomaticLedgerRemarkCleanup(store, RecordingLedgerMutationService())

        assertEquals(
            listOf(AutomaticLedgerRemarkCandidate(12L, "账单详情\n支付方式", "水电缴费", "苏州供电公司", 8L)),
            cleanup.preview()
        )
    }

    @Test
    fun applyRecomputesPreviewAndOnlyUpdatesEligibleExpenseRemarks() = runTest {
        val store = FakeStore(
            evidence = listOf(evidence(id = 8L, expenseId = 12L, rawText = "苏州供电公司\n支付成功\n水费")),
            expenses = listOf(expense(12L, rawText = "平台：支付宝 · 内容：水电"))
        )
        val mutations = RecordingLedgerMutationService()
        val cleanup = AutomaticLedgerRemarkCleanup(store, mutations)

        assertEquals(1, cleanup.apply(setOf(12L)))
        assertEquals(listOf(12L to "水电缴费"), mutations.remarkUpdates)
        assertEquals("苏州供电公司\n支付成功\n水费", store.evidence.single().rawText)
    }

    @Test
    fun genericOcrIsPreviewedAsBlankRemarkWithoutChangingEvidence() = runTest {
        val store = FakeStore(
            evidence = listOf(evidence(id = 8L, expenseId = 12L, rawText = "美团\n商品费用\n订单信息\n合计¥41.10")),
            expenses = listOf(expense(12L, rawText = "平台：美团 · 内容：商品费用"))
        )
        val cleanup = AutomaticLedgerRemarkCleanup(store, RecordingLedgerMutationService())

        assertEquals("", cleanup.preview().single().newNote)
        assertTrue(store.evidence.single().rawText.contains("商品费用"))
    }

    private fun evidence(
        id: Long,
        expenseId: Long,
        rawText: String = "水费",
        sourceKind: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT
    ) = ScreenshotEvidenceEntity(
        id = id,
        mediaStoreId = id,
        contentUri = "content://test/$id",
        capturedAt = id,
        observedAt = id,
        rawText = rawText,
        linkedExpenseId = expenseId,
        decision = ScreenshotCaptureDecision.IMPORTED,
        decisionReason = "test",
        sourceKind = sourceKind
    )

    private fun expense(id: Long, rawText: String, userCorrected: Boolean = false) = ExpenseEntity(
        id = id,
        amount = 18.5,
        merchant = "苏州供电公司",
        normalizedMerchant = "苏州供电公司",
        rawText = rawText,
        l1Category = L1Category.LIVING,
        l2Category = "水电燃气",
        region = Region.CN,
        timestamp = id,
        source = SourceType.IMAGE,
        confidence = 0.9,
        userCorrected = userCorrected,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "cleanup:$id"
    )

    private class FakeStore(
        val evidence: List<ScreenshotEvidenceEntity>,
        expenses: List<ExpenseEntity>
    ) : AutomaticLedgerRemarkCleanupStore {
        val expenses = expenses.toMutableList()

        override suspend fun listAutomaticLedgerEvidence(): List<ScreenshotEvidenceEntity> = evidence

        override suspend fun findExpense(id: Long): ExpenseEntity? = expenses.firstOrNull { it.id == id }

    }
}
