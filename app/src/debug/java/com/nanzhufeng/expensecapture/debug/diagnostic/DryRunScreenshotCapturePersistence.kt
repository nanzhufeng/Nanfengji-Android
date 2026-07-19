package com.nanzhufeng.expensecapture.debug.diagnostic

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCapturePersistence
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToLong

/**
 * Debug replay persistence that keeps all evidence and ledger writes in memory.
 * It deliberately has no DAO or Room dependency so diagnostic replays cannot alter user data.
 */
class DryRunScreenshotCapturePersistence : ScreenshotCapturePersistence {
    private val mutex = Mutex()
    private val evidenceById = linkedMapOf<Long, ScreenshotEvidenceEntity>()
    private val evidenceIdByMediaStoreId = mutableMapOf<Long, Long>()
    private val eventsById = linkedMapOf<Long, ParsedExpenseEvent>()
    private val firstEventIdByKey = mutableMapOf<EventKey, Long>()
    private var nextEvidenceId = 1L
    private var nextEventId = 1L

    override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long = mutex.withLock {
        val mediaStoreId: Long? = evidence.mediaStoreId
        if (mediaStoreId != null && evidenceIdByMediaStoreId.containsKey(mediaStoreId)) return@withLock -1L

        val id = nextEvidenceId++
        evidenceById[id] = evidence.copy(id = id)
        if (mediaStoreId != null) evidenceIdByMediaStoreId[mediaStoreId] = id
        id
    }

    override suspend fun findEvidenceByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? = mutex.withLock {
        evidenceIdByMediaStoreId[mediaStoreId]?.let(evidenceById::get)
    }

    override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) = mutex.withLock {
        val existing = evidenceById[evidence.id] ?: return@withLock
        val previousMediaStoreId: Long? = existing.mediaStoreId
        val replacementMediaStoreId: Long? = evidence.mediaStoreId
        val replacementOwner = replacementMediaStoreId?.let(evidenceIdByMediaStoreId::get)
        if (replacementOwner != null && replacementOwner != evidence.id) return@withLock

        if (previousMediaStoreId != replacementMediaStoreId) {
            previousMediaStoreId?.let(evidenceIdByMediaStoreId::remove)
            replacementMediaStoreId?.let { evidenceIdByMediaStoreId[it] = evidence.id }
        }
        evidenceById[evidence.id] = evidence
    }

    override suspend fun saveParsedEvent(
        event: ParsedExpenseEvent,
        provenDistinctOrder: Boolean,
        hasExplicitOrderTime: Boolean
    ): NotificationLedgerWriteResult = mutex.withLock {
        val key = EventKey(
            minute = event.timestamp / MILLIS_PER_MINUTE,
            normalizedMerchant = event.normalizedMerchant,
            amountCents = (event.amount * 100).roundToLong(),
            eventType = event.eventType
        )
        if (!provenDistinctOrder) {
            firstEventIdByKey[key]?.let { return@withLock NotificationLedgerWriteResult(it, inserted = false) }
        }

        val id = nextEventId++
        eventsById[id] = event
        firstEventIdByKey.putIfAbsent(key, id)
        NotificationLedgerWriteResult(id, inserted = true)
    }

    override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> = mutex.withLock {
        evidenceById.values.filter {
            it.capturedAt in start..end &&
                it.linkedExpenseId != null &&
                it.decision in RESOLVED_DECISIONS
        }
    }

    override suspend fun listAutomaticLedgerCandidates(): List<ScreenshotEvidenceEntity> = emptyList()

    override suspend fun repairLinkedAutomaticExpense(
        evidence: ScreenshotEvidenceEntity,
        event: ParsedExpenseEvent
    ): Boolean = false

    suspend fun latestEvidence(): ScreenshotEvidenceEntity? = mutex.withLock { evidenceById.values.lastOrNull() }

    suspend fun evidenceSnapshot(): List<ScreenshotEvidenceEntity> = mutex.withLock { evidenceById.values.toList() }

    suspend fun eventSnapshot(): List<ParsedExpenseEvent> = mutex.withLock { eventsById.values.toList() }

    private data class EventKey(
        val minute: Long,
        val normalizedMerchant: String,
        val amountCents: Long,
        val eventType: EventType
    )

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000L
        val RESOLVED_DECISIONS = setOf(ScreenshotCaptureDecision.IMPORTED, ScreenshotCaptureDecision.DUPLICATE)
    }
}
