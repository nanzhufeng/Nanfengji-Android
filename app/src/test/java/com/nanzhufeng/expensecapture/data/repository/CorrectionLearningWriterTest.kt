package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionLearningWriterTest {
    @Test
    fun `missing screenshot evidence still persists an immediately applicable local correction`() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, importedEvidenceForExpense = { null }, aiLearningEnabled = { false }, nowMillis = { 100L })

        assertTrue(writer.recordSavedAutomaticCorrection(expense("星巴克咖啡", "拿铁咖啡"), expense("星巴克咖啡", "拿铁咖啡").copy(l1Category = L1Category.FOOD, l2Category = "饮料咖啡")))

        val event = dao.events.single()
        assertEquals("MISSING", event.evidenceState)
        assertEquals("BLOCKED_LEARNING_OFF", event.status)
        assertTrue(event.localApplied)
        assertEquals(1, dao.memories.size)
        assertEquals("拿铁咖啡", dao.memories.single().productFingerprint)
    }

    @Test
    fun `later correction supersedes only the previous unconsumed event and contribution`() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, importedEvidenceForExpense = { null }, aiLearningEnabled = { true }, nowMillis = { 100L })
        val before = expense("便利店", "海盐薯片")

        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l1Category = L1Category.FOOD, l2Category = "零食水果")))
        assertTrue(writer.recordSavedAutomaticCorrection(before.copy(userCorrected = true, l1Category = L1Category.FOOD, l2Category = "零食水果"), before.copy(userCorrected = true, l1Category = L1Category.SHOPPING, l2Category = "日用百货")))

        assertEquals(listOf("SUPERSEDED", "QUEUED"), dao.events.map { it.status })
        assertEquals(listOf(false, true), dao.memories.map { it.enabled })
        assertEquals(listOf(1, 2), dao.events.map { it.revision })
    }

    @Test
    fun `aggregate merchant uses product keywords instead of being categorically excluded`() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, importedEvidenceForExpense = { null }, aiLearningEnabled = { true }, nowMillis = { 100L })
        val before = expense("微信支付", "鲜花店订单")

        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l1Category = L1Category.FOOD, l2Category = "零食水果")))

        assertEquals("QUEUED", dao.events.single().status)
        assertTrue(dao.events.single().localApplied)
        assertEquals(1, dao.memories.size)
    }

    @Test
    fun `two shared keywords apply a similar product without exact OCR equality`() {
        val memories = listOf(memory("冰拿铁咖啡", L1Category.FOOD, "饮料咖啡"))

        val hit = resolvePersonalCategoryMemory("热拿铁咖啡", memories)

        assertEquals(CategoryCatalog.normalizeStoredChoice(L1Category.FOOD, "饮料咖啡"), hit?.choice)
        assertTrue(hit?.matchedKeywords.orEmpty().size >= 2)
    }

    @Test
    fun `equally supported conflicting categories remain untouched`() {
        val memories = listOf(
            memory("鲜花花束礼物", L1Category.SOCIAL, "礼物"),
            memory("鲜花花束礼物", L1Category.SHOPPING, "日用百货")
        )

        assertEquals(null, resolvePersonalCategoryMemory("鲜花花束礼物", memories))
    }

    @Test
    fun `disabling local memory does not suppress explicitly enabled AI learning`() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(
            dao, importedEvidenceForExpense = { null }, aiLearningEnabled = { true },
            personalMemoryEnabled = { false }, nowMillis = { 100L }
        )
        val before = expense("便利店", "海盐薯片")

        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l1Category = L1Category.FOOD, l2Category = "零食水果")))

        assertEquals("QUEUED", dao.events.single().status)
        assertFalse(dao.events.single().localApplied)
        assertTrue(dao.memories.isEmpty())
    }

    private fun expense(merchant: String, rawText: String) = ExpenseEntity(
        id = 7L, amount = 12.0, merchant = merchant, normalizedMerchant = merchant, rawText = rawText,
        l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费", region = Region.CN,
        timestamp = 9L, source = SourceType.WECHAT_PAY, confidence = 0.8, eventType = EventType.EXPENSE,
        includedInSpending = true, dedupGroupId = "event:7"
    )

    private fun memory(semantic: String, l1: L1Category, l2: String) = PersonalCategoryMemoryEntity(
        id = semantic.hashCode().toLong(),
        eventId = semantic.hashCode().toLong(),
        expenseId = 7L,
        normalizedMerchant = "测试商户",
        productFingerprint = semantic,
        l1Category = l1,
        l2Category = l2,
        specificity = "MERCHANT_PRODUCT",
        createdAt = 10L,
        updatedAt = 10L
    )

    private class FakeCorrectionLearningDao : CorrectionLearningDao {
        val events = mutableListOf<CorrectionLearningEventEntity>()
        val memories = mutableListOf<PersonalCategoryMemoryEntity>()
        override suspend fun listAllEvents(): List<CorrectionLearningEventEntity> = events
        override suspend fun listAllMemories(): List<PersonalCategoryMemoryEntity> = memories
        override suspend fun listAllJobs(): List<LearningJobEntity> = emptyList()
        override fun observeRecentEvents(limit: Int): Flow<List<CorrectionLearningEventEntity>> = flowOf(events.take(limit))
        override suspend fun latestRevision(expenseId: Long): Int = events.filter { it.expenseId == expenseId }.maxOfOrNull { it.revision } ?: 0
        override suspend fun hasEventForExpense(expenseId: Long): Boolean = events.any { it.expenseId == expenseId }
        override suspend fun insertEvent(event: CorrectionLearningEventEntity): Long {
            val saved = event.copy(id = events.size + 1L); events += saved; return saved.id
        }
        override suspend fun supersedeUnconsumedEvents(expenseId: Long, reason: String, now: Long): Int {
            var count = 0
            events.replaceAll { event ->
                if (event.expenseId == expenseId && event.status in setOf("LOCAL_APPLIED", "QUEUED", "LOCAL_MEMORY_DISABLED", "BLOCKED_LEARNING_OFF", "BLOCKED_NO_MODEL", "BLOCKED_NEEDS_SEMANTIC", "BLOCKED_PENDING_CONSENT")) {
                    count++; event.copy(status = "SUPERSEDED", statusReason = reason, updatedAt = now)
                } else event
            }
            return count
        }
        override suspend fun insertMemory(memory: PersonalCategoryMemoryEntity): Long {
            val saved = memory.copy(id = memories.size + 1L); memories += saved; return saved.id
        }
        override suspend fun disableMemoriesForExpense(expenseId: Long, now: Long): Int {
            var count = 0
            memories.replaceAll { memory -> if (memory.expenseId == expenseId && memory.enabled) { count++; memory.copy(enabled = false, updatedAt = now) } else memory }
            return count
        }
        override suspend fun activeSpecificMemories(merchant: String, fingerprint: String): List<PersonalCategoryMemoryEntity> = memories.filter { it.normalizedMerchant == merchant && it.productFingerprint == fingerprint && it.enabled }
        override suspend fun markMemoryApplied(id: Long, now: Long): Int = 0
        override suspend fun countActiveEvents(): Int = events.count { it.status != "SUPERSEDED" }
        override suspend fun listAiRunnableEvents(limit: Int): List<CorrectionLearningEventEntity> =
            events.filter { it.status == "QUEUED" }.take(limit)
        override suspend fun listAllAiRuleEvidence(): List<CorrectionLearningEventEntity> =
            events.filter { it.status in setOf("QUEUED", "RETAINED_FOR_MORE_EVIDENCE") }
        override suspend fun countQueuedAiEvents(): Int = events.count { it.status == "QUEUED" }
        override suspend fun updateEventsForRun(ids: List<Long>, status: String, reason: String, usageId: Long?, now: Long): Int = 0
        override suspend fun requeueModelBlockedEvents(now: Long): Int = 0
        override suspend fun recoverExpiredJobLeases(now: Long): Int = 0
        override suspend fun claimJob(jobId: Long, now: Long, leaseUntil: Long): Int = 1
        override suspend fun finishJobs(ids: List<Long>, status: String, reason: String, nextRunAt: Long?, usageId: Long?, errorCategory: String, now: Long): Int = ids.size
        override suspend fun insertJob(job: LearningJobEntity): Long = 0L
        override suspend fun linkEventJob(eventId: Long, jobId: Long, now: Long): Int = 0
        override suspend fun eventById(id: Long): CorrectionLearningEventEntity? = events.firstOrNull { it.id == id }
        override suspend fun eventByExpenseAndRevision(expenseId: Long, revision: Int): CorrectionLearningEventEntity? =
            events.firstOrNull { it.expenseId == expenseId && it.revision == revision }
        override suspend fun updateEventStatus(id: Long, status: String, reason: String, now: Long): Int = 0
        override suspend fun memoryById(id: Long): PersonalCategoryMemoryEntity? = memories.firstOrNull { it.id == id }
        override suspend fun memoryByEventId(eventId: Long): PersonalCategoryMemoryEntity? = memories.firstOrNull { it.eventId == eventId }
        override suspend fun activeCategoryCountForMerchant(merchant: String): Int = 0
        override suspend fun activeMemoriesForMerchant(merchant: String): List<PersonalCategoryMemoryEntity> = memories.filter { it.normalizedMerchant == merchant && it.enabled }
        override suspend fun updateEventCategory(id: Long, l1: L1Category, l2: String): Int = 0
        override suspend fun deleteEvents(): Int = 0
        override suspend fun deleteMemories(): Int = 0
        override suspend fun deleteJobs(): Int = 0
    }
}
