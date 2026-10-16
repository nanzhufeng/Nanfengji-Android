package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionLearningWriterTest {
    @Test fun legacyMissingProductSemanticCanUseTheConfirmedRemarkCategoryContext() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("旧入口", "外卖", "").copy(originalL2 = "早中晚餐",
                originalRemark = "", correctedRemark = "虚构鲜汤餐馆", status = "BLOCKED_NEEDS_SEMANTIC", localApplied = false)
        }
        val incoming = ParsedExpenseEvent(18.0, "", "", "虚构鲜汤餐馆", L1Category.FOOD,
            "早中晚餐", Region.CN, 200, SourceType.IMAGE, EventType.EXPENSE, .9, ledgerNote = "虚构鲜汤餐馆")
        assertEquals(CategoryChoice(L1Category.FOOD, "外卖"), resolvePersonalCategoryPreference(incoming, dao)?.choice)
        assertEquals("", dao.events.single().originalRemark)
        assertEquals("BLOCKED_NEEDS_SEMANTIC", dao.events.single().status)
    }

    @Test fun exactRemarkCategoryDoesNotRequireTheOldTransactionObjectIdentity() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("旧入口名称", "外卖", "虚构鲜汤餐馆").copy(originalL2 = "早中晚餐")
        }
        val incoming = ParsedExpenseEvent(18.0, "", "", "虚构鲜汤餐馆", L1Category.FOOD,
            "早中晚餐", Region.CN, 200, SourceType.IMAGE, EventType.EXPENSE, .9, ledgerNote = "虚构鲜汤餐馆")
        assertEquals(CategoryChoice(L1Category.FOOD, "外卖"), resolvePersonalCategoryPreference(incoming, dao)?.choice)
    }

    @Test fun contradictoryExactRemarkTargetsDoNotFallBackToTransactionObjectMajority() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("餐馆", "外卖", "虚构鲜汤餐馆").copy(originalL2 = "早中晚餐", expenseId = 1)
            events += correctionEvent("餐馆", "外卖", "虚构鲜汤餐馆").copy(originalL2 = "早中晚餐", expenseId = 2)
            events += correctionEvent("餐馆", "早中晚餐", "虚构鲜汤餐馆").copy(originalL2 = "外卖", expenseId = 3)
        }
        val incoming = ParsedExpenseEvent(18.0, "餐馆", "餐馆", "虚构鲜汤餐馆", L1Category.FOOD,
            "零食水果", Region.CN, 200, SourceType.IMAGE, EventType.EXPENSE, .9, ledgerNote = "虚构鲜汤餐馆")
        assertEquals(null, resolvePersonalCategoryPreference(incoming, dao))
    }

    @Test fun unchangedVisibleLegacyRemarkIsNotAUserRemarkCorrection() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, { null }, { false })
        val before = expense("虚构餐馆", "虚构餐馆鲜汤").copy(l1Category = L1Category.FOOD, l2Category = "早中晚餐")
        val visible = com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy.resolve(before)
        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l2Category = "外卖", userRemark = visible)))
        assertEquals(visible, dao.events.single().originalRemark)
        assertEquals(visible, dao.events.single().correctedRemark)
    }

    @Test fun savedRemarkFeedsCategoryLearningInsteadOfPrivateRawEvidence() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, { null }, { true })
        val before = expense("虚构餐馆", "订单号 12345678 地址 测试小区").copy(
            userRemark = "虚构餐馆鲜汤", l1Category = L1Category.FOOD, l2Category = "早中晚餐")
        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l2Category = "外卖")))
        assertEquals("虚构餐馆鲜汤", dao.events.single().safeProductSemantic)
        assertTrue(dao.events.single().localApplied)
        assertEquals("QUEUED", dao.events.single().status)
        assertEquals(dao.events.single().originalRemark, dao.events.single().correctedRemark)
    }

    @Test fun materializingAnUnchangedLegacyRemarkAloneDoesNotCreateLearning() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, { null }, { false })
        val before = expense("虚构餐馆", "虚构餐馆鲜汤")
        val visible = com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy.resolve(before)
        assertFalse(writer.recordSavedAutomaticCorrection(before, before.copy(userRemark = visible)))
        assertTrue(dao.events.isEmpty())
    }

    @Test fun correctingOneMerchantDoesNotDisableAnUnrelatedRuleWithACollidingLegacyId() = runTest {
        val before = expense("餐厅", "午饭餐食")
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("餐厅", "零食水果", "午饭餐食").copy(id = 1, expenseId = before.id)
        }
        val unrelated = PersonalCategoryRuleEntity(id = 9, normalizedMerchant = "其他店", requiredKeywords = "咖啡",
            l1Category = L1Category.FOOD, l2Category = "烟酒茶", rationale = "旧表来源", sourceCorrectionIds = "1", createdAt = 1, updatedAt = 1)
        val changed = mutableListOf<PersonalCategoryRuleEntity>()
        val rules = java.lang.reflect.Proxy.newProxyInstance(com.nanzhufeng.expensecapture.data.db.LedgerLearningDao::class.java.classLoader,
            arrayOf(com.nanzhufeng.expensecapture.data.db.LedgerLearningDao::class.java)) { _, method, args ->
            when (method.name) { "listAllRules" -> listOf(unrelated); "insertRule" -> { changed += args[0] as PersonalCategoryRuleEntity; 1L }
                else -> error("Unexpected rule DAO call: ${method.name}") }
        } as com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
        val writer = RoomCorrectionLearningWriter(dao, importedEvidenceForExpense = { null }, aiLearningEnabled = { false },
            ruleDao = rules, nowMillis = { 100L })
        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(l1Category = L1Category.FOOD, l2Category = "外卖")))
        assertTrue(changed.isEmpty())
    }

    @Test
    fun `editing one expense never loads the complete correction archive`() = runTest {
        val dao = FakeCorrectionLearningDao(refuseArchiveRead = true)
        val writer = RoomCorrectionLearningWriter(dao, { null }, { false })
        val before = expense("测试商店", "咖啡订单")
        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(userRemark = "新的备注")))
        assertEquals("新的备注", dao.events.single().correctedRemark)
    }

    @Test
    fun `type only correction is recorded without changing category`() = runTest {
        val dao = FakeCorrectionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, { null }, { false })
        val before = expense("测试商店", "咖啡订单退款")
        assertTrue(writer.recordSavedAutomaticCorrection(before, before.copy(eventType = EventType.REFUND)))
        assertEquals(1, dao.events.size)
        assertEquals(EventType.EXPENSE, dao.events.single().originalEventType)
        assertEquals(EventType.REFUND, dao.events.single().correctedEventType)
        fun incoming(note: String, type: EventType = EventType.EXPENSE) = ParsedExpenseEvent(
            amount = 12.0, merchant = "测试商店", normalizedMerchant = "测试商店", rawText = note,
            l1Category = L1Category.FOOD, l2Category = "饮料咖啡", region = Region.CN,
            timestamp = 100L, sourceType = SourceType.WECHAT_PAY, eventType = type, confidence = .9,
            ledgerNote = note)
        assertEquals(EventType.REFUND, resolvePersonalEventTypePreference(incoming("咖啡订单退款"), dao))
        assertEquals(null, resolvePersonalEventTypePreference(incoming("咖啡订单购买"), dao))
        assertEquals(null, resolvePersonalEventTypePreference(incoming(""), dao))
        assertEquals(null, resolvePersonalEventTypePreference(incoming("咖啡订单退款", EventType.INCOME), dao))
        dao.events[0] = dao.events[0].copy(status = "SUPERSEDED")
        assertEquals(null, resolvePersonalEventTypePreference(incoming("咖啡订单退款"), dao))
    }

    @Test
    fun `collapsed product list still applies unanimous merchant memory`() {
        val memories = listOf(memory("鱼香肉丝米饭", L1Category.FOOD, "外卖聚餐"))
        assertEquals("外卖", resolvePersonalCategoryMemory("", memories)?.choice?.l2)
        assertEquals(null, resolvePersonalCategoryMemory("", memories + memory("奶茶饮料", L1Category.FOOD, "饮料咖啡")))
        assertEquals(null, resolvePersonalCategoryMemory("", memories.map { it.copy(enabled = false) }))
        assertEquals(null, resolvePersonalCategoryMemory("", memories.map { it.copy(normalizedMerchant = "支付宝") }))
    }

    @Test
    fun `food default is not determined by historical breakfast sort order`() {
        val group = ManagedCategoryGroup(L1Category.FOOD, "饮食消费", listOf(
            ManagedL2Category("breakfast", "早餐", true, true),
            ManagedL2Category("takeaway", "外卖聚餐", true, true)))
        assertEquals("外卖", group.defaultL2Name())
    }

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
    fun `noisy snack wording uses overlapping product keywords instead of exact text`() {
        val memories = listOf(memory("海盐薯片", L1Category.FOOD, "零食水果"))

        val hit = resolvePersonalCategoryMemory("商品 海盐味薯片大包装 共两件", memories)

        assertEquals("零食水果", hit?.choice?.l2)
        assertTrue(hit?.matchedKeywords.orEmpty().contains("薯片"))
    }

    @Test
    fun `different remark cannot inherit a transaction object category without semantic evidence`() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent(
                merchant = "测试便利店",
                correctedL2 = "零食水果",
                semantic = "海盐薯片"
            )
        }
        val modelEvent = ParsedExpenseEvent(
            amount = 12.0,
            merchant = "测试便利店",
            normalizedMerchant = "测试便利店",
            rawText = "芝士玉米脆片",
            ledgerNote = "芝士玉米脆片",
            l1Category = L1Category.FOOD,
            l2Category = "饮料咖啡",
            region = Region.CN,
            timestamp = 10L,
            sourceType = SourceType.TAOBAO,
            eventType = EventType.EXPENSE,
            confidence = 0.9,
            modelAuthoritative = true
        )

        val preference = resolvePersonalCategoryPreference(modelEvent, dao)

        assertEquals(null, preference)
        assertEquals("零食水果", resolvePersonalCategoryPreference(modelEvent.copy(ledgerNote = "海盐薯片"), dao)?.choice?.l2)
    }

    @Test
    fun `storefront suffix is only auxiliary to a matching remark`() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("湘当有饭", "零食水果", "海盐薯片")
        }
        val modelEvent = ParsedExpenseEvent(
            amount = 12.0, merchant = "湘当有饭湖南下饭菜", normalizedMerchant = "湘当有饭湖南下饭菜",
            rawText = "芝士脆片", ledgerNote = "芝士脆片",
            l1Category = L1Category.FOOD, l2Category = "饮料咖啡", region = Region.CN,
            timestamp = 10L, sourceType = SourceType.TAOBAO, eventType = EventType.EXPENSE,
            confidence = 0.9, modelAuthoritative = true
        )

        assertEquals(null, resolvePersonalCategoryPreference(modelEvent, dao))
        assertEquals("零食水果", resolvePersonalCategoryPreference(modelEvent.copy(ledgerNote = "海盐薯片"), dao)?.choice?.l2)
        assertEquals(null, resolveLearningMerchantIdentity("客服", dao.events))
    }

    @Test
    fun `transaction aliases cannot substitute for the remark context`() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("湘当有饭", "外卖聚餐", "湘菜盖饭")
        }
        val event = ParsedExpenseEvent(
            amount = 35.6, merchant = "湖南下饭菜", normalizedMerchant = "湖南下饭菜",
            rawText = "米饭套餐", ledgerNote = "米饭套餐", l1Category = L1Category.FOOD, l2Category = "饮料咖啡",
            region = Region.CN, timestamp = 1L, sourceType = SourceType.TAOBAO, eventType = EventType.EXPENSE,
            confidence = 0.9, modelAuthoritative = true, merchantAliases = listOf("湘当有饭", "湖南下饭菜")
        )

        assertEquals(null, resolvePersonalCategoryPreference(event, dao))
        assertEquals("外卖", resolvePersonalCategoryPreference(event.copy(ledgerNote = "湘菜盖饭"), dao)?.choice?.l2)
    }

    @Test
    fun `AI learned rule uses the same merchant identity matching as direct corrections`() {
        val rule = PersonalCategoryRuleEntity(
            normalizedMerchant = "湘当有饭", requiredKeywords = "下饭菜",
            l1Category = L1Category.FOOD, l2Category = "外卖聚餐", rationale = "", sourceCorrectionIds = "1",
            createdAt = 1L, updatedAt = 1L
        )

        assertEquals(listOf(rule), matchingLearningRules("湘当有饭湖南下饭菜", listOf(rule)))
        assertTrue(matchingLearningRules("客服", listOf(rule)).isEmpty())
    }

    @Test
    fun `one learned merchant category applies despite added storefront text and unrelated product wording`() {
        val rule = PersonalCategoryRuleEntity(
            normalizedMerchant = "湘当有饭", requiredKeywords = "下饭菜\u001F辣椒",
            l1Category = L1Category.FOOD, l2Category = "外卖聚餐", rationale = "", sourceCorrectionIds = "1",
            createdAt = 1L, updatedAt = 1L
        )
        val event = ParsedExpenseEvent(
            amount = 35.6, merchant = "湘当有饭湖南下饭菜高铁吾悦店", normalizedMerchant = "湘当有饭湖南下饭菜高铁吾悦店",
            rawText = "米饭套餐", ledgerNote = "米饭套餐", l1Category = L1Category.FOOD, l2Category = "饮料咖啡",
            region = Region.CN, timestamp = 1L, sourceType = SourceType.TAOBAO, eventType = EventType.EXPENSE,
            confidence = 0.9, modelAuthoritative = true
        )

        assertEquals("外卖", applyPersonalCategoryRuleHit(event, listOf(rule))?.event?.l2Category)
    }

    @Test
    fun `product only distinguishes categories after the merchant has conflicting history`() = runTest {
        val dao = FakeCorrectionLearningDao().apply {
            events += correctionEvent("测试便利店", "零食水果", "海盐薯片")
            events += correctionEvent("测试便利店", "饮料咖啡", "冰拿铁").copy(expenseId = 102L)
            memories += memory("海盐薯片", L1Category.FOOD, "零食水果").copy(normalizedMerchant = "测试便利店")
        }
        val event = ParsedExpenseEvent(
            amount = 12.0, merchant = "测试便利店", normalizedMerchant = "测试便利店",
            rawText = "海盐味薯片大包装", ledgerNote = "海盐味薯片大包装",
            l1Category = L1Category.FOOD, l2Category = "饮料咖啡", region = Region.CN,
            timestamp = 10L, sourceType = SourceType.TAOBAO, eventType = EventType.EXPENSE,
            confidence = 0.9, modelAuthoritative = true
        )

        assertEquals("零食水果", resolvePersonalCategoryPreference(event, dao)?.choice?.l2)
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

    private fun correctionEvent(
        merchant: String,
        correctedL2: String,
        semantic: String
    ) = CorrectionLearningEventEntity(
        expenseId = 101L,
        revision = 1,
        sourceType = SourceType.TAOBAO,
        originalL1 = L1Category.FOOD,
        originalL2 = "饮料咖啡",
        correctedL1 = L1Category.FOOD,
        correctedL2 = correctedL2,
        decisionSource = "SCREENSHOT_MODEL",
        normalizedMerchant = merchant,
        safeProductSemantic = semantic,
        evidenceState = "PRESENT",
        consentAtCreation = true,
        localApplied = true,
        status = "QUEUED",
        createdAt = 10L,
        updatedAt = 10L
    )

    private class FakeCorrectionLearningDao(val refuseArchiveRead: Boolean = false) : CorrectionLearningDao {
        val events = mutableListOf<CorrectionLearningEventEntity>()
        val memories = mutableListOf<PersonalCategoryMemoryEntity>()
        override suspend fun eventsForExpense(expenseId: Long): List<CorrectionLearningEventEntity> = events.filter { it.expenseId == expenseId }
        override suspend fun listAllEvents(): List<CorrectionLearningEventEntity> = if (refuseArchiveRead) error("编辑不应读取全部修正历史") else events
        override suspend fun eventsForMerchant(merchant: String) = events.filter { it.normalizedMerchant == merchant && it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }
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
