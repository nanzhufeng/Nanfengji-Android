package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NotificationCaptureCoordinatorTest {
    @Test
    fun `capture keeps one write permit from ledger write through evidence write`() = runTest {
        val gate = LedgerMutationGate()
        val persistence = BlockingNotificationCapturePersistence()
        val coordinator = NotificationCaptureCoordinator(persistence, gate)

        val capture = async { coordinator.capture(completedPayload()) }
        persistence.ledgerWritten.await()

        val pause = async { gate.pauseAndAwaitIdle() }
        yield()
        assertFalse("恢复不得在旧通知尚未写入 evidence 时取得 lease", pause.isCompleted)

        persistence.allowEvidence.complete(Unit)
        assertEquals(NotificationCaptureDecision.IMPORTED, capture.await())
        val lease = pause.await()
        assertEquals(1, persistence.evidenceRows.size)
        lease.close()
    }

    @Test
    fun duplicateNotificationWritesEvidenceButOnlyOneLedgerRow() = runTest {
        val store = FakeNotificationCapturePersistence(ids = mutableListOf(10L, null))
        val coordinator = NotificationCaptureCoordinator(store)
        val payload = completedPayload(notificationKey = "same-key")

        assertEquals(NotificationCaptureDecision.IMPORTED, coordinator.capture(payload))
        assertEquals(NotificationCaptureDecision.DUPLICATE, coordinator.capture(payload))

        assertEquals(2, store.evidenceRows.size)
        assertEquals(NotificationCaptureDecision.IMPORTED, store.evidenceRows[0].decision)
        assertEquals(10L, store.evidenceRows[0].linkedExpenseId)
        assertEquals(NotificationCaptureDecision.DUPLICATE, store.evidenceRows[1].decision)
        assertEquals(10L, store.evidenceRows[1].linkedExpenseId)
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun pendingNotificationWritesEvidenceWithoutLedgerEvent() = runTest {
        val store = FakeNotificationCapturePersistence()
        val coordinator = NotificationCaptureCoordinator(store)

        val decision = coordinator.capture(
            completedPayload(text = "缴费机构处理中，预计48小时内到账成功，金额¥100.00")
        )

        assertEquals(NotificationCaptureDecision.REJECTED_PENDING, decision)
        assertEquals(1, store.evidenceRows.size)
        assertEquals(NotificationCaptureDecision.REJECTED_PENDING, store.evidenceRows.single().decision)
        assertEquals(0, store.savedEvents.size)
    }

    @Test
    fun goldenPlatformSamplesKeepExpectedEvidenceAndLedgerEffects() = runTest {
        NotificationGoldenSamples.all.forEach { sample ->
            val store = FakeNotificationCapturePersistence(sample.persistedEventIds.toMutableList())
            val coordinator = NotificationCaptureCoordinator(store)

            val decisions = sample.payloads.map { coordinator.capture(it) }

            assertEquals(sample.expectedDecisions, decisions)
            assertEquals(sample.expectedLedgerWrites, store.savedEvents.size)
            assertEquals(sample.payloads.size, store.evidenceRows.size)
        }
    }

    private fun completedPayload(
        notificationKey: String = "payment-key",
        text: String = "付款成功 ￥43.80，商家：鸭喜香轻柠茶"
    ) = NotificationCapturePayload(
        packageName = "com.eg.android.AlipayGphone",
        appName = "支付宝",
        notificationKey = notificationKey,
        channelId = "payment",
        channelName = "支付通知",
        title = "支付宝",
        text = text,
        timestamp = 1_000L
    )

    private class FakeNotificationCapturePersistence(
        private val ids: MutableList<Long?> = mutableListOf()
    ) : NotificationCapturePersistence {
        val evidenceRows = mutableListOf<NotificationEvidenceEntity>()
        val savedEvents = mutableListOf<ParsedExpenseEvent>()
        private var lastLedgerId = 0L

        override suspend fun insertEvidence(evidence: NotificationEvidenceEntity): Long {
            evidenceRows += evidence
            return evidenceRows.size.toLong()
        }

        override suspend fun saveParsedEvent(event: ParsedExpenseEvent): NotificationLedgerWriteResult {
            val id = if (ids.isEmpty()) 1L else ids.removeAt(0)
            if (id != null) {
                savedEvents += event
                lastLedgerId = id
            }
            return NotificationLedgerWriteResult(
                expenseId = id ?: lastLedgerId,
                inserted = id != null
            )
        }
    }

    private class BlockingNotificationCapturePersistence : NotificationCapturePersistence {
        val ledgerWritten = CompletableDeferred<Unit>()
        val allowEvidence = CompletableDeferred<Unit>()
        val evidenceRows = mutableListOf<NotificationEvidenceEntity>()

        override suspend fun saveParsedEvent(event: ParsedExpenseEvent): NotificationLedgerWriteResult {
            ledgerWritten.complete(Unit)
            return NotificationLedgerWriteResult(expenseId = 7L, inserted = true)
        }

        override suspend fun insertEvidence(evidence: NotificationEvidenceEntity): Long {
            allowEvidence.await()
            evidenceRows += evidence
            return evidenceRows.size.toLong()
        }
    }
}
