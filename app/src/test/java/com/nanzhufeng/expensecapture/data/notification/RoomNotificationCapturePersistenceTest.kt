package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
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
import org.junit.Test

class RoomNotificationCapturePersistenceTest {
    @Test
    fun duplicateResultUsesMutationServiceExpenseIdWithoutDaoFallback() = runTest {
        val mutations = RecordingLedgerMutationService().apply {
            nextAutomaticResult = LedgerMutationResult.Duplicate(88L)
        }
        val persistence = RoomNotificationCapturePersistence(
            evidenceDao = FakeNotificationEvidenceDao(),
            mutations = mutations
        )

        val result = persistence.saveParsedEvent(event())

        assertEquals(88L, result.expenseId)
        assertFalse(result.inserted)
        assertEquals(AutomaticEventPolicy.STANDARD_WINDOW, mutations.recordedPolicy)
    }

    private class FakeNotificationEvidenceDao : NotificationEvidenceDao {
        override fun observeAll(): Flow<List<NotificationEvidenceEntity>> = flowOf(emptyList())
        override suspend fun detachExpense(expenseId: Long, reason: String): Int = 0
        override suspend fun listAll(): List<NotificationEvidenceEntity> = emptyList()
        override suspend fun deleteAll(): Int = 0
        override suspend fun insert(evidence: NotificationEvidenceEntity): Long = 1L
        override suspend fun update(evidence: NotificationEvidenceEntity) = Unit
    }

    private companion object {
        fun event() = ParsedExpenseEvent(
            amount = 18.0,
            merchant = "测试商户",
            normalizedMerchant = "测试商户",
            rawText = "测试商户 ¥18.00",
            ledgerNote = "测试商户",
            l1Category = L1Category.FOOD,
            l2Category = "正餐",
            region = Region.CN,
            timestamp = 1_000L,
            sourceType = SourceType.WECHAT_PAY,
            eventType = EventType.EXPENSE,
            confidence = 0.9
        )
    }
}
