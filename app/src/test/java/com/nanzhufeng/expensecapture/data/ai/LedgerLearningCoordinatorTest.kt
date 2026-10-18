package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.AiUsageDao
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.repository.applyPersonalCategoryRules
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiProposal
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProvider
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiUsage
import com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerLearningCoordinatorTest {
    @Test fun `current custom drinks and tea corrections do not merge into one local rule`() = runBlocking {
        val legacy = FakeLearningDao(emptyList())
        val durable = FakeDurableLearningDao(mutableListOf(durableEvent().copy(correctedL2 = "饮料"),
            durableEvent().copy(id = 72, expenseId = 11, correctedL2 = "烟酒茶")))
        val catalog = CategoryRuntimeCatalog.from(listOf(
            com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption("tea", com.nanzhufeng.expensecapture.domain.model.CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("饮料")),
            com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption("custom", com.nanzhufeng.expensecapture.domain.model.CategoryChoice(L1Category.FOOD, "饮料"))))
        val runner = coordinator(FakeSettings(hasModel = false), legacy, FakeUsageDao(), emptyList(), durable = durable, catalog = catalog)
        runner.processPending()
        assertTrue(legacy.rules.isEmpty())
    }

    @Test
    fun `learning follows updated model in saved provider configuration`() = runBlocking {
        val settings = FakeSettings()
        for (model in listOf("chosen-model-v1", "chosen-model-v2")) {
            settings.configs.value = settings.configs.value.mapValues { (_, config) -> config.copy(model = model) }
            val usage = FakeUsageDao()
            coordinator(settings, FakeLearningDao(listOf(correction())), usage, emptyList()).processPending()
            assertEquals(model, usage.records.single().model)
        }
    }

    @Test
    fun `one source proposal records a real call but remains a non-applying shadow rule`() = runBlocking {
        val corrections = FakeLearningDao(listOf(correction()))
        val usage = FakeUsageDao()
        val settings = FakeSettings()
        val coordinator = coordinator(
            settings = settings,
            corrections = corrections,
            usage = usage,
            proposals = listOf(
                LedgerLearningAiProposal(
                    sourceCorrectionIds = listOf(1),
                    merchant = "测试外卖",
                    requiredKeywords = listOf("牛肉"),
                    categoryHint = "饮食消费/正餐",
                    rationale = "商品语义命中"
                )
            )
        )

        assertEquals(LedgerLearningRunResult.Applied(1), coordinator.processPending())
        assertEquals(listOf("ANALYZED"), corrections.states)
        assertEquals(1, corrections.rules.size)
        assertEquals("SUCCESS", usage.records.single().status)
        assertEquals(LedgerLearningStatusKind.APPLIED, settings.statuses.last().kind)
        val recategorized = applyPersonalCategoryRules(
            ParsedExpenseEvent(
                amount = 22.0,
                merchant = "测试外卖",
                normalizedMerchant = MerchantNormalizer.normalize("测试外卖"),
                rawText = "牛肉面",
                ledgerNote = "午餐牛肉面",
                l1Category = L1Category.OTHER_ABNORMAL,
                l2Category = "其他消费",
                region = Region.CN,
                timestamp = 2_000L,
                sourceType = SourceType.WECHAT_PAY,
                eventType = EventType.EXPENSE,
                confidence = 0.9
            ),
            corrections.rules
        )
        // 一条 AI 归纳样本只可作为 SHADOW 记录；截图路径仍由已保存的直接修正学习
        // 决定分类，不能让单条模型归纳越过该门槛。
        assertEquals(L1Category.OTHER_ABNORMAL, recategorized.l1Category)
        assertEquals("其他消费", recategorized.l2Category)
    }

    @Test
    fun `empty model proposal is recorded but its correction remains pending for later evidence`() = runBlocking {
        val corrections = FakeLearningDao(listOf(correction()))
        val usage = FakeUsageDao()
        val settings = FakeSettings()
        val coordinator = coordinator(settings, corrections, usage, emptyList())

        assertEquals(LedgerLearningRunResult.RetainedForMoreEvidence, coordinator.processPending())
        assertEquals(listOf("PENDING"), corrections.states)
        assertTrue(corrections.rules.isEmpty())
        assertEquals("NO_APPLICABLE_RULE", usage.records.single().status)
        assertEquals(LedgerLearningStatusKind.RETAINED_FOR_MORE_EVIDENCE, settings.statuses.last().kind)
    }

    @Test
    fun `no configured model has an actionable status but does not fabricate a call history row`() = runBlocking {
        val corrections = FakeLearningDao(listOf(correction()))
        val usage = FakeUsageDao()
        val settings = FakeSettings(hasModel = false)
        val coordinator = coordinator(settings, corrections, usage, emptyList())

        assertEquals(LedgerLearningRunResult.WaitingForConfiguredModel, coordinator.processPending())
        assertTrue(usage.records.isEmpty())
        assertEquals(LedgerLearningStatusKind.WAITING_FOR_MODEL, settings.statuses.last().kind)
    }

    @Test
    fun `durable local event becomes an audited AI run without relying on the legacy first-correction table`() = runBlocking {
        val legacy = FakeLearningDao(emptyList())
        val durable = FakeDurableLearningDao(mutableListOf(durableEvent()))
        val usage = FakeUsageDao()
        val coordinator = coordinator(
            settings = FakeSettings(),
            corrections = legacy,
            usage = usage,
            proposals = listOf(LedgerLearningAiProposal(listOf(71), "测试外卖", listOf("牛肉"), "饮食消费/正餐", "商品语义命中")),
            durable = durable
        )

        assertEquals(LedgerLearningRunResult.Applied(1), coordinator.processPending())
        assertEquals("ANALYZED", durable.events.single().status)
        assertEquals(1L, durable.events.single().usageId)
        assertEquals("SUCCESS", usage.records.single().status)
        assertEquals(1, legacy.rules.size)
    }

    @Test
    fun `learning response token metadata is preserved in the usage ledger`() = runBlocking {
        val usage = FakeUsageDao()
        val coordinator = coordinator(
            settings = FakeSettings(),
            corrections = FakeLearningDao(listOf(correction())),
            usage = usage,
            proposals = emptyList(),
            tokenUsage = ScreenshotAiUsage(inputTokens = 1_200, outputTokens = 80)
        )

        assertEquals(LedgerLearningRunResult.RetainedForMoreEvidence, coordinator.processPending())
        assertEquals(1_200L, usage.records.single().inputTokens)
        assertEquals(80L, usage.records.single().outputTokens)
    }

    @Test
    fun `two matching durable corrections become an active local rule when the model returns no proposal`() = runBlocking {
        val legacy = FakeLearningDao(emptyList())
        val durable = FakeDurableLearningDao(
            mutableListOf(
                durableEvent(),
                durableEvent().copy(id = 72, expenseId = 11, revision = 1, createdAt = 200, updatedAt = 200)
            )
        )
        val coordinator = coordinator(
            settings = FakeSettings(),
            corrections = legacy,
            usage = FakeUsageDao(),
            proposals = emptyList(),
            durable = durable
        )

        assertEquals(LedgerLearningRunResult.Applied(1), coordinator.processPending())
        assertEquals(1, legacy.rules.size)
        assertEquals("ACTIVE", legacy.rules.single().status)
        assertEquals(2, legacy.rules.single().evidenceCount)
        assertEquals(listOf("ANALYZED", "ANALYZED"), durable.events.map { it.status })
        assertTrue(durable.events.all { it.statusReason == "两条同商户同目标分类已生成本地规则" })
    }

    @Test
    fun `type only corrections generate a narrow rule without another model call`() = runBlocking {
        val legacy = FakeLearningDao(emptyList())
        val original = durableEvent().copy(originalL1 = L1Category.FOOD, correctedL1 = L1Category.FOOD,
            originalL2 = "饮料咖啡", correctedL2 = "饮料咖啡", safeProductSemantic = "咖啡订单退款",
            originalEventType = EventType.EXPENSE, correctedEventType = EventType.REFUND)
        val durable = FakeDurableLearningDao(mutableListOf(original, original.copy(id = 72, expenseId = 11)))
        val runner = coordinator(FakeSettings(), legacy, FakeUsageDao(), emptyList(), durable = durable)
        assertEquals(LedgerLearningRunResult.Applied(1), runner.processPending())
        val rule = legacy.rules.single()
        assertEquals(EventType.EXPENSE, rule.originalEventType)
        assertEquals(EventType.REFUND, rule.correctedEventType)
        assertTrue(rule.requiredKeywords.contains("退款"))
    }

    @Test
    fun `platform currency and remark corrections form a usable scoped rule locally`() = runBlocking {
        val legacy = FakeLearningDao(emptyList())
        val original = durableEvent().copy(originalL1 = L1Category.FOOD, correctedL1 = L1Category.FOOD,
            originalL2 = "饮料咖啡", correctedL2 = "饮料咖啡", safeProductSemantic = "咖啡月卡会员",
            originalSource = SourceType.IMAGE, correctedSource = SourceType.TAOBAO,
            originalCurrencyCode = "CNY", correctedCurrencyCode = "USD",
            originalRemark = "咖啡月卡会员", correctedRemark = "咖啡订阅")
        val durable = FakeDurableLearningDao(mutableListOf(original, original.copy(id = 72, expenseId = 11)))
        val usage = FakeUsageDao()
        val runner = coordinator(FakeSettings(), legacy, usage, emptyList(), durable = durable)
        assertEquals(LedgerLearningRunResult.Applied(1), runner.processPending())
        val rule = legacy.rules.single()
        val incoming = com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent(
            20.0, original.normalizedMerchant, original.normalizedMerchant, "咖啡月卡会员",
            L1Category.FOOD, "饮料咖啡", com.nanzhufeng.expensecapture.domain.model.Region.CN,
            1234, SourceType.IMAGE, EventType.EXPENSE, .9, userRemark = "咖啡月卡会员")
        val result = com.nanzhufeng.expensecapture.data.repository.applyPersonalCategoryRules(incoming, listOf(rule))
        assertEquals(SourceType.TAOBAO, result.sourceType)
        assertEquals("USD", result.currencyCode)
        assertEquals("咖啡订阅", result.userRemark)
        val other = incoming.copy(sourceType = SourceType.ALIPAY)
        assertEquals(other, com.nanzhufeng.expensecapture.data.repository.applyPersonalCategoryRules(other, listOf(rule)))
        assertTrue(usage.records.isEmpty())
    }

    @Test
    fun `two matching corrections are not starved by twelve retained historical samples`() = runBlocking {
        val historicalSamples = (1L..12L).map { index ->
            durableEvent().copy(
                id = index,
                expenseId = 100 + index,
                normalizedMerchant = "历史商户$index",
                safeProductSemantic = "历史商品$index",
                status = "RETAINED_FOR_MORE_EVIDENCE",
                createdAt = index,
                updatedAt = index
            )
        }
        val matchingSamples = listOf(
            durableEvent().copy(
                id = 71,
                expenseId = 171,
                normalizedMerchant = "闪购",
                safeProductSemantic = "闪购星马快送超市(相城店 超市商品共 件",
                correctedL2 = "零食水果",
                excludedFromAi = true,
                createdAt = 71,
                updatedAt = 71
            ),
            durableEvent().copy(
                id = 72,
                expenseId = 172,
                normalizedMerchant = "闪购相城店",
                safeProductSemantic = "闪购星马块送超市(相城店 金黄大香蕉等 件商品",
                correctedL2 = "零食水果",
                createdAt = 72,
                updatedAt = 72
            )
        )
        val durable = FakeDurableLearningDao((historicalSamples + matchingSamples).toMutableList())
        val usage = FakeUsageDao()
        val legacy = FakeLearningDao(emptyList())
        val coordinator = coordinator(
            settings = FakeSettings(),
            corrections = legacy,
            usage = usage,
            proposals = emptyList(),
            durable = durable
        )

        assertEquals(LedgerLearningRunResult.Applied(1), coordinator.processPending())
        assertEquals("星马快送超市", legacy.rules.single().normalizedMerchant)
        assertEquals(listOf("ANALYZED", "ANALYZED"), durable.events.takeLast(2).map { it.status })
        assertTrue(usage.records.isEmpty())
    }

    @Test
    fun `automatic learning falls through all three models in order after failures`() = runBlocking {
        val attempts = mutableListOf<ScreenshotAiProviderId>()
        val usage = FakeUsageDao()
        val settings = object : LedgerLearningSettings {
            override val configs = MutableStateFlow(
                ScreenshotAiProviderId.entries
                    .filter { it != ScreenshotAiProviderId.NANFENG_AI }
                    .associateWith { providerId ->
                        ScreenshotAiProviderConfig(providerId, true, "https://example.invalid", providerId.name)
                    }
            )
            override fun isLedgerLearningEnabled() = true
            override fun isPersonalCategoryMemoryEnabled() = true
            override fun ledgerLearningConsentSince() = 0L
            override fun modelSelection() = ScreenshotAiModelSelection.Automatic
            override fun hasApiKey(providerId: ScreenshotAiProviderId) = true
            override fun apiKey(providerId: ScreenshotAiProviderId) = "test-key"
            override fun updateLedgerLearningStatus(status: LedgerLearningStatus) = Unit
        }
        val coordinator = LedgerLearningCoordinator(
            settings = settings,
            registry = ScreenshotAiProviderRegistry(),
            dao = FakeLearningDao(listOf(correction())),
            categoryCatalog = { CategoryRuntimeCatalog.defaults() },
            usageDao = usage,
            providerFor = { routedProviderId ->
                object : ScreenshotAiProvider {
                    override val providerId = routedProviderId
                    override suspend fun analyze(config: ScreenshotAiProviderConfig, apiKey: String?, request: ScreenshotAiRequest) =
                        ScreenshotAiProviderResult.Failure("不应调用截图分析", retryable = false)
                    override suspend fun queryBalance(config: ScreenshotAiProviderConfig, apiKey: String?) =
                        ScreenshotAiProviderResult.Failure("不应查询余额", retryable = false)
                    override suspend fun summarizeLedgerCorrections(
                        config: ScreenshotAiProviderConfig,
                        apiKey: String?,
                        request: LedgerLearningAiRequest
                    ): Result<LedgerLearningAiResult> {
                        attempts += routedProviderId
                        return if (routedProviderId == ScreenshotAiProviderId.OPEN_ROUTER) {
                            Result.success(
                                LedgerLearningAiResult(
                                    listOf(LedgerLearningAiProposal(listOf(1), "测试外卖", listOf("牛肉"), "饮食消费/正餐", "兜底成功"))
                                )
                            )
                        } else {
                            Result.failure(IllegalStateException("服务暂不可用"))
                        }
                    }
                }
            },
            nowMillis = { 1_000L }
        )

        assertEquals(LedgerLearningRunResult.Applied(1), coordinator.processPending())
        assertEquals(
            listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER),
            attempts
        )
        assertEquals(listOf("FAILURE", "FAILURE", "SUCCESS"), usage.records.map(AiUsageEntity::status))
        assertEquals(listOf("DEEPSEEK", "QWEN", "OPEN_ROUTER"), usage.records.map(AiUsageEntity::model))
    }

    private fun coordinator(
        settings: FakeSettings,
        corrections: FakeLearningDao,
        usage: FakeUsageDao,
        proposals: List<LedgerLearningAiProposal>,
        durable: CorrectionLearningDao? = null,
        tokenUsage: ScreenshotAiUsage = ScreenshotAiUsage(),
        catalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
    ): LedgerLearningCoordinator = LedgerLearningCoordinator(
        settings = settings,
        registry = ScreenshotAiProviderRegistry(),
        dao = corrections,
        categoryCatalog = { catalog },
        usageDao = usage,
        correctionLearningDao = durable,
        providerFor = { FakeProvider(proposals, tokenUsage) },
        nowMillis = { 1_000L }
    )

    private fun correction() = LedgerLearningCorrectionEntity(
        id = 1,
        expenseId = 10,
        evidenceId = 20,
        originalL1 = L1Category.OTHER_ABNORMAL,
        originalL2 = "其他消费",
        correctedL1 = L1Category.FOOD,
        correctedL2 = "正餐",
        normalizedMerchant = MerchantNormalizer.normalize("测试外卖"),
        merchantSemantic = "测试外卖",
        productSemantic = "牛肉面",
        changedFields = "CATEGORY",
        createdAt = 100
    )

    private fun durableEvent() = CorrectionLearningEventEntity(
        id = 71, expenseId = 10, revision = 1, sourceType = SourceType.WECHAT_PAY,
        originalL1 = L1Category.OTHER_ABNORMAL, originalL2 = "其他消费",
        correctedL1 = L1Category.FOOD, correctedL2 = "正餐", decisionSource = "AUTOMATIC",
        normalizedMerchant = MerchantNormalizer.normalize("测试外卖"), safeProductSemantic = "牛肉面",
        evidenceState = "MISSING", consentAtCreation = true, localApplied = true,
        status = "QUEUED", createdAt = 100, updatedAt = 100
    )

    private class FakeSettings(hasModel: Boolean = true) : LedgerLearningSettings {
        private val config = ScreenshotAiProviderConfig(
            providerId = ScreenshotAiProviderId.QWEN,
            enabled = hasModel,
            baseUrl = "https://example.invalid",
            model = "glm-5.3-flash",
            inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
        )
        override val configs = MutableStateFlow(mapOf(ScreenshotAiProviderId.QWEN to config))
        val statuses = mutableListOf<LedgerLearningStatus>()

        override fun isLedgerLearningEnabled() = true
        override fun isPersonalCategoryMemoryEnabled() = true
        override fun ledgerLearningConsentSince() = 0L
        override fun modelSelection() = ScreenshotAiModelSelection.Specific("glm-5-3-flash")
        override fun hasApiKey(providerId: ScreenshotAiProviderId) = providerId == ScreenshotAiProviderId.QWEN
        override fun apiKey(providerId: ScreenshotAiProviderId) = "test-key"
        override fun updateLedgerLearningStatus(status: LedgerLearningStatus) {
            statuses += status
        }
    }

    private class FakeLearningDao(seed: List<LedgerLearningCorrectionEntity>) : LedgerLearningDao {
        private val corrections = seed.toMutableList()
        val rules = mutableListOf<PersonalCategoryRuleEntity>()
        val states: List<String> get() = corrections.map(LedgerLearningCorrectionEntity::state)

        override suspend fun listAllCorrections(): List<LedgerLearningCorrectionEntity> = corrections
        override suspend fun listAllRules(): List<PersonalCategoryRuleEntity> = rules
        override suspend fun insertCorrection(correction: LedgerLearningCorrectionEntity): Long = 0
        override suspend fun listPendingSince(consentSince: Long, limit: Int) = corrections.filter {
            it.state == "PENDING" && it.createdAt >= consentSince
        }.take(limit)
        override suspend fun excludePendingBefore(consentSince: Long, processedAt: Long) = 0
        override suspend fun markProcessed(ids: List<Long>, state: String, processedAt: Long): Int {
            var changed = 0
            corrections.replaceAll { correction ->
                if (correction.id in ids) {
                    changed += 1
                    correction.copy(state = state, processedAt = processedAt)
                } else correction
            }
            return changed
        }
        override suspend fun deleteCorrections() = 0
        override suspend fun enabledRulesForMerchant(normalizedMerchant: String) = rules.filter { it.normalizedMerchant == normalizedMerchant && it.enabled }
        override suspend fun insertRule(rule: PersonalCategoryRuleEntity): Long {
            rules += rule
            return rules.size.toLong()
        }
        override suspend fun markRuleApplied(ruleId: Long, now: Long): Int = 0
        override suspend fun registerUserOverride(ruleId: Long, now: Long): Int = 0
        override suspend fun deleteRules() = 0
    }

    private class FakeUsageDao : AiUsageDao {
        val records = mutableListOf<AiUsageEntity>()
        override suspend fun insert(record: AiUsageEntity): Long {
            records += record
            return records.size.toLong()
        }
        override fun observeCount(): Flow<Int> = flowOf(records.size)
        override fun observeAll(): Flow<List<AiUsageEntity>> = flowOf(records)
        override suspend fun listForCapture(captureKey: String) = records.filter { it.captureKey == captureKey }
        override suspend fun attemptCount(captureKey: String, analysisIdentity: String) = records.count {
            it.captureKey == captureKey && it.analysisIdentity == analysisIdentity
        }
    }

    private class FakeDurableLearningDao(val events: MutableList<CorrectionLearningEventEntity>) : CorrectionLearningDao {
        override suspend fun eventsForExpense(expenseId: Long): List<CorrectionLearningEventEntity> = events.filter { it.expenseId == expenseId }
        override suspend fun listAllEvents(): List<CorrectionLearningEventEntity> = events
        override suspend fun eventsForMerchant(merchant: String) = events.filter { it.normalizedMerchant == merchant && it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }
        override suspend fun listAllMemories(): List<PersonalCategoryMemoryEntity> = emptyList()
        override suspend fun listAllJobs(): List<LearningJobEntity> = emptyList()
        override fun observeRecentEvents(limit: Int): Flow<List<CorrectionLearningEventEntity>> = flowOf(events.take(limit))
        override suspend fun latestRevision(expenseId: Long): Int = 0
        override suspend fun hasEventForExpense(expenseId: Long): Boolean = events.any { it.expenseId == expenseId }
        override suspend fun insertEvent(event: CorrectionLearningEventEntity): Long = 0L
        override suspend fun supersedeUnconsumedEvents(expenseId: Long, reason: String, now: Long): Int = 0
        override suspend fun insertMemory(memory: PersonalCategoryMemoryEntity): Long = 0L
        override suspend fun disableMemoriesForExpense(expenseId: Long, now: Long): Int = 0
        override suspend fun activeSpecificMemories(merchant: String, fingerprint: String): List<PersonalCategoryMemoryEntity> = emptyList()
        override suspend fun markMemoryApplied(id: Long, now: Long): Int = 0
        override suspend fun countActiveEvents(): Int = events.count { it.status != "SUPERSEDED" }
        override suspend fun listAiRunnableEvents(limit: Int): List<CorrectionLearningEventEntity> =
            events.filter { it.status == "QUEUED" }.take(limit)
        override suspend fun listAllAiRuleEvidence(): List<CorrectionLearningEventEntity> =
            events.filter { it.status in setOf("QUEUED", "RETAINED_FOR_MORE_EVIDENCE") }
        override suspend fun countQueuedAiEvents(): Int = events.count { it.status == "QUEUED" }
        override suspend fun updateEventsForRun(ids: List<Long>, status: String, reason: String, usageId: Long?, now: Long): Int {
            events.replaceAll { event -> if (event.id in ids) event.copy(status = status, statusReason = reason, usageId = usageId, updatedAt = now) else event }
            return ids.size
        }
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
        override suspend fun memoryById(id: Long): PersonalCategoryMemoryEntity? = null
        override suspend fun memoryByEventId(eventId: Long): PersonalCategoryMemoryEntity? = null
        override suspend fun activeCategoryCountForMerchant(merchant: String): Int = 0
        override suspend fun activeMemoriesForMerchant(merchant: String): List<PersonalCategoryMemoryEntity> = emptyList()
        override suspend fun updateEventCategory(id: Long, l1: L1Category, l2: String): Int = 0
        override suspend fun deleteEvents(): Int = 0
        override suspend fun deleteMemories(): Int = 0
        override suspend fun deleteJobs(): Int = 0
    }

    private class FakeProvider(
        private val proposals: List<LedgerLearningAiProposal>,
        private val usage: ScreenshotAiUsage
    ) : ScreenshotAiProvider {
        override val providerId = ScreenshotAiProviderId.QWEN
        override suspend fun analyze(config: ScreenshotAiProviderConfig, apiKey: String?, request: ScreenshotAiRequest): ScreenshotAiProviderResult =
            ScreenshotAiProviderResult.Failure("不应调用截图分析", retryable = false)
        override suspend fun queryBalance(config: ScreenshotAiProviderConfig, apiKey: String?): ScreenshotAiProviderResult =
            ScreenshotAiProviderResult.Failure("不应查询余额", retryable = false)
        override suspend fun summarizeLedgerCorrections(
            config: ScreenshotAiProviderConfig,
            apiKey: String?,
            request: LedgerLearningAiRequest
        ): Result<LedgerLearningAiResult> = Result.success(LedgerLearningAiResult(proposals, usage))
    }
}
