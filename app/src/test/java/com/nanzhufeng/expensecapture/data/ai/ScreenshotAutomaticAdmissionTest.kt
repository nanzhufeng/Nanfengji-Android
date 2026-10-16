package com.nanzhufeng.expensecapture.data.ai

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.repository.*
import com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepository
import com.nanzhufeng.expensecapture.data.screenshot.*
import com.nanzhufeng.expensecapture.domain.ai.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScreenshotAutomaticAdmissionTest {
    @Test fun exceptionOrIncompleteFirstTwoModelsCannotBlockConfiguredLunaFallback() = runTest {
        for (mode in listOf("exception", "incomplete", "unavailable")) {
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val coordinator = enrichment(calls, order = listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER)) { id ->
                if (id == ScreenshotAiProviderId.OPEN_ROUTER) success(complete)
                else when (mode) {
                    "exception" -> throw IllegalStateException("private-fixture-value")
                    "incomplete" -> success(candidate)
                    else -> ScreenshotAiProviderResult.Failure("服务不可用", true, 503)
                }
            }
            val result = coordinator.enrichScreenshot("luna:$mode", null, emptyList()) { byteArrayOf(1).inputStream() }
            assertEquals(complete, result.modelCandidate)
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER), calls)
            assertFalse(result.toString().contains("private-fixture-value"))
        }
    }

    @Test fun timedOutPrimaryIsAuditedAsUnknownAndNextCaptureAvoidsTheSameStall() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val coordinator = enrichment(calls, RoomScreenshotAiAuditStore(db.aiUsageDao(), db.aiAnalysisDao())) { id ->
                if (id == ScreenshotAiProviderId.DEEPSEEK) kotlinx.coroutines.awaitCancellation() else success(complete)
            }
            repeat(2) { index ->
                assertEquals(complete, coordinator.enrichScreenshot("deadline:$index", null, emptyList()) { byteArrayOf(1).inputStream() }.modelCandidate)
            }
            val records = db.aiUsageDao().listForCapture("deadline:0")
            assertEquals(listOf("UNKNOWN", "SUCCESS"), records.map { it.status })
            assertNull(records.first().costAmount)
            assertNull(records.first().inputTokens)
            assertTrue(records.first().errorMessage.contains("费用未知"))
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.QWEN), calls)
        } finally { db.close() }
    }

    @Test fun lastAvailableServiceHasNormalBudgetAndUserCancellationDoesNotCallFallback() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val onlyPrimary = enrichment(calls, order = listOf(ScreenshotAiProviderId.DEEPSEEK)) {
            delay(25_000); success(complete)
        }
        assertEquals(complete, onlyPrimary.enrichScreenshot("last-service", null, emptyList()) { byteArrayOf(1).inputStream() }.modelCandidate)
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
        calls.clear()
        val cancelled = enrichment(calls) { kotlinx.coroutines.awaitCancellation() }
        assertNull(kotlinx.coroutines.withTimeoutOrNull(1_000) {
            cancelled.enrichScreenshot("user-cancel", null, emptyList()) { byteArrayOf(1).inputStream() }
        })
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
    }

    @Test fun aStalledPrimaryCannotConsumeTheWholeCaptureBudgetBeforeFallbackRuns() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val coordinator = enrichment(calls) { id ->
            if (id == ScreenshotAiProviderId.DEEPSEEK) kotlinx.coroutines.awaitCancellation()
            else success(complete)
        }
        val result = kotlinx.coroutines.withTimeoutOrNull(90_000) {
            coordinator.enrichScreenshot("stalled-body", null, emptyList()) { byteArrayOf(1).inputStream() }
        }
        assertNotNull("The existing fallback must still have time to produce a result", result)
        assertEquals(complete, result?.modelCandidate)
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN), calls)
    }

    @Test fun servicePriorityReturnsAfterCooldownAndConfigurationChangeDoesNotInheritIt() = runTest {
        var now = 0L
        var selectedModel = "fixture"
        var unavailable = true
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val coordinator = enrichment(calls, availabilityClock = { now }, model = { selectedModel }) { id ->
            if (id == ScreenshotAiProviderId.DEEPSEEK && unavailable) ScreenshotAiProviderResult.Failure("不可用", true, 503)
            else success(complete)
        }
        suspend fun capture(key: String) = coordinator.enrichScreenshot(key, null, emptyList()) { byteArrayOf(1).inputStream() }
        capture("first")
        unavailable = false
        now = 59_999
        capture("before-expiry")
        now = 60_000
        capture("expiry")
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.DEEPSEEK), calls)
        unavailable = true
        capture("outage-again")
        unavailable = false
        selectedModel = "changed-by-user"
        capture("new-config")
        assertEquals(ScreenshotAiProviderId.DEEPSEEK, calls.last())
        assertEquals(7, calls.size)
    }

    @Test fun unknownFailuresAndIncompleteFieldsDoNotSuppressLaterPrimaryCalls() = runTest {
        for (primary in listOf(ScreenshotAiProviderResult.Failure("网络结果未知", true),
            ScreenshotAiProviderResult.Failure("授权失败", false, 401), success(candidate))) {
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val coordinator = enrichment(calls) { id -> if (id == ScreenshotAiProviderId.DEEPSEEK) primary else success(complete) }
            repeat(2) { coordinator.enrichScreenshot("ordinary:$it", null, emptyList()) { byteArrayOf(1).inputStream() } }
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN), calls)
        }
    }

    @Test fun consecutiveCapturesAvoidAConfirmedUnavailableServiceWithoutChangingFallbackResult() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val coordinator = enrichment(calls) { id ->
            if (id == ScreenshotAiProviderId.DEEPSEEK) ScreenshotAiProviderResult.Failure("服务暂不可用", true, 503)
            else success(complete)
        }
        repeat(2) { index ->
            val result = coordinator.enrichScreenshot("outage:$index", null, emptyList()) { byteArrayOf(1).inputStream() }
            assertEquals(complete, result.modelCandidate)
        }
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.QWEN), calls)
    }

    @Test fun explicitModelProductFactsCanResolveCategoryForGenericBillsWithoutAnotherProvider() = runTest {
        val examples = listOf(
            ScreenshotAiFieldCandidate(merchant = null, amount = 31.0, eventType = "EXPENSE", productName = "纯净水 4.5L四瓶整箱", ledgerRemark = "纯净水 4.5L四瓶整箱") to "烟酒茶",
            ScreenshotAiFieldCandidate(merchant = "停车服务", amount = 5.6, eventType = "EXPENSE", productName = "停车费", ledgerRemark = "停车费") to "充电加油停车",
            ScreenshotAiFieldCandidate(merchant = "67933-宿迁沭阳吾悦广场店", amount = 59.0, eventType = "EXPENSE", productName = "乌龙茶、浓缩咖啡星冰乐", ledgerRemark = "乌龙茶、浓缩咖啡星冰乐") to "烟酒茶",
            ScreenshotAiFieldCandidate(merchant = "餐饮管理有限责任公司", amount = -117.0, eventType = "EXPENSE", productName = "2180-餐厅沭阳吾悦店", ledgerRemark = "沭阳吾悦店") to "早中晚餐"
        )
        val stored = mutableMapOf<Long, ScreenshotEvidenceEntity>()
        val written = mutableListOf<ParsedExpenseEvent>()
        val evidence = ScreenshotEvidenceCoordinator(object : ScreenshotCapturePersistence {
            override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long {
                val id = stored.size + 1L; stored[id] = evidence.copy(id = id); return id
            }
            override suspend fun findEvidenceById(id: Long) = stored[id]
            override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) { stored[evidence.id] = evidence }
            override suspend fun saveParsedEvent(event: ParsedExpenseEvent, provenDistinctOrder: Boolean, hasExplicitOrderTime: Boolean): com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult {
                written += event
                return com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult(written.size.toLong(), true)
            }
        }, modelRequired = true)
        for ((fields, expectedCategory) in examples) {
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val result = enrichment(calls, canResolve = evidence::canResolveModelFields) { success(fields) }
                .enrichScreenshot("generic:${fields.amount}", null, emptyList()) { byteArrayOf(1).inputStream() }
            assertNull(fields.toString(), result.failureReason)
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
            val pending = evidence.beginWindowCapture("generic:${fields.amount}", 1_789_819_200_000)
            val count = written.size
            val completed = evidence.finishWindowCapture(pending, result.candidates, result.modelCandidate, result.failureReason)
            assertEquals(ScreenshotCaptureDecision.IMPORTED, completed.decision)
            assertEquals(count + 1, written.size)
            assertEquals(expectedCategory, written.last().l2Category)
            assertEquals(kotlin.math.abs(requireNotNull(fields.amount)), written.last().amount, 0.0)
        }
    }
    @Test fun incompleteDeepSeekResponseIsAuditedWithItsFallbackReasonAndRetainsTokens() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val audit = RoomScreenshotAiAuditStore(db.aiUsageDao(), db.aiAnalysisDao())
            enrichment(calls, audit) { id ->
                success(if (id == ScreenshotAiProviderId.DEEPSEEK) candidate else complete)
                    .copy(usage = ScreenshotAiUsage(inputTokens = 100, outputTokens = 20))
            }.enrichScreenshot("incomplete-audit", null, emptyList()) { byteArrayOf(1).inputStream() }
            val records = db.aiUsageDao().listForCapture("incomplete-audit")
            assertEquals(listOf("INCOMPLETE", "SUCCESS"), records.map { it.status })
            assertTrue(records.first().errorMessage.contains("分类"))
            assertEquals(100L, records.first().inputTokens)
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN), calls)
        } finally { db.close() }
    }
    @Test fun unorderedSnapshotsUseExplicitFixturePlanAndStopAfterCompleteResult() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val result = enrichment(calls, order = listOf(ScreenshotAiProviderId.OPEN_ROUTER, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.DEEPSEEK)) { success(complete) }
            .enrichScreenshot("unordered", null, emptyList()) { byteArrayOf(1).inputStream() }
        assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
        assertEquals(complete, result.modelCandidate)
    }
    private val candidate = ScreenshotAiFieldCandidate(merchant = "Pockyt Shop", amount = 671.38,
        eventType = "EXPENSE", ledgerRemark = "账户充值", transactionTimeText = "2026-09-19 20:00:00")
    private val catalog = CategoryRuntimeCatalog.defaults()
    private val complete get() = candidate.copy(categoryHint = "会员订阅/Apple")

    @Test fun learnedCategoryStopsFallbackAndWritesRealRoomLedgerExactlyOnce() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val mutations = RoomLedgerMutationService(
                expenseDao = db.expenseDao(), merchantLearningDao = db.merchantLearningDao(),
                subscriptionDao = db.subscriptionDao(),
                transactionRunner = object : LedgerTransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
                },
                detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
                rateSnapshots = object : ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = entity
                })
            val coordinator = ScreenshotEvidenceCoordinator(
                RoomScreenshotCapturePersistence(db.screenshotEvidenceDao(), mutations),
                reviewRepository = RoomCaptureReviewRepository(db.captureReviewDao()), modelRequired = true,
                personalPreferenceFor = { requireNotNull(catalog.resolveLabel("会员订阅/Apple")) })
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val enrichment = enrichment(calls, RoomScreenshotAiAuditStore(db.aiUsageDao(), db.aiAnalysisDao()),
                coordinator::canResolveModelFields) { id ->
                if (id == ScreenshotAiProviderId.DEEPSEEK) { delay(1_000); success(candidate) }
                else { delay(20_000); error("已可录入，不应调用备用模型") }
            }
            val start = testScheduler.currentTime
            val result = enrichment.enrichScreenshot("fast", null, emptyList()) { byteArrayOf(1).inputStream() }
            assertEquals(1_000L, testScheduler.currentTime - start)
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
            assertNull(result.failureReason)
            assertEquals(candidate, result.modelCandidate) // 不伪造模型分类，最终裁决独立应用偏好。
            val evidence = coordinator.beginWindowCapture("fixture", 1_789_819_200_000)
            val feedback = coordinator.finishWindowCapture(evidence, result.candidates, result.modelCandidate, result.failureReason)
            assertEquals(feedback.toString(), ScreenshotCaptureDecision.IMPORTED, feedback.decision)
            assertEquals(1, db.expenseDao().countAll())
            assertTrue(db.captureReviewDao().listAll().isEmpty())
            val savedEvidence = requireNotNull(db.screenshotEvidenceDao().findById(evidence.id))
            val saved = requireNotNull(db.expenseDao().findById(requireNotNull(savedEvidence.linkedExpenseId)))
            assertEquals(671.38, saved.amount, 0.0)
            assertEquals("Apple", saved.l2Category)
            assertEquals("账户充值", saved.userRemark)
            coordinator.finishWindowCapture(evidence, result.candidates, result.modelCandidate, result.failureReason)
            assertEquals(1, db.expenseDao().countAll())
            // 已保存原始模型结果可复用，但每次仍重新核对当前个人偏好。
            enrichment.enrichScreenshot("fast", null, emptyList()) { error("缓存命中不应重新读取和编码原图") }
            assertEquals(1, calls.size)
            assertEquals(1, db.aiUsageDao().listForCapture("fast").size)
        } finally { db.close() }
    }

    @Test fun editingOnlyTypeLearnsAndTheNextMatchingCaptureWritesRefundToRoom() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val writer = RoomCorrectionLearningWriter(db.correctionLearningDao(), { null }, { false })
            val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                transactionRunner = object : LedgerTransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
                }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
                rateSnapshots = object : ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = entity
                }, correctionLearningDao = db.correctionLearningDao(), correctionLearningWriter = writer)
            val oldId = db.expenseDao().insert(ExpenseEntity(amount = 12.0, merchant = "测试咖啡店",
                normalizedMerchant = "测试咖啡店", rawText = "咖啡订单退款", l1Category = L1Category.FOOD,
                l2Category = "饮料咖啡", region = Region.CN, timestamp = 1000, source = SourceType.IMAGE,
                confidence = .9, eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "type-learning"))
            mutations.saveEditorDraft(com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft(
                expenseId = oldId, amount = 12.0, merchant = "测试咖啡店", userRemark = "咖啡订单退款",
                l1Category = L1Category.FOOD, l2Category = "饮料咖啡", region = Region.CN,
                timestamp = 1000, source = SourceType.IMAGE, eventType = EventType.REFUND))
            val correction = db.correctionLearningDao().listAllEvents().single()
            assertEquals(EventType.EXPENSE, correction.originalEventType)
            assertEquals(EventType.REFUND, correction.correctedEventType)
            assertFalse(requireNotNull(db.expenseDao().findById(oldId)).correctionLearningPending)
            val coordinator = ScreenshotEvidenceCoordinator(RoomScreenshotCapturePersistence(db.screenshotEvidenceDao(), mutations),
                modelRequired = true, reviewRepository = RoomCaptureReviewRepository(db.captureReviewDao()),
                personalEventTypeFor = { resolvePersonalEventTypePreference(it, db.correctionLearningDao()) })
            val raw = ScreenshotAiFieldCandidate(merchant = "测试咖啡店", amount = 20.0,
                productName = "咖啡订单退款", ledgerRemark = "咖啡订单退款", categoryHint = "饮食消费/饮料咖啡")
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val enriched = enrichment(calls, canResolve = coordinator::canResolveModelFields) { success(raw) }
                .enrichScreenshot("type-fast", null, emptyList()) { byteArrayOf(1).inputStream() }
            assertEquals(1, calls.size)
            val evidence = coordinator.beginWindowCapture("type-fixture", 1_789_819_200_000)
            val result = coordinator.finishWindowCapture(evidence, enriched.candidates, enriched.modelCandidate, enriched.failureReason)
            assertEquals(result.toString(), ScreenshotCaptureDecision.IMPORTED, result.decision)
            val savedId = requireNotNull(db.screenshotEvidenceDao().findById(evidence.id)?.linkedExpenseId)
            val saved = requireNotNull(db.expenseDao().findById(savedId))
            assertEquals(EventType.REFUND, saved.eventType)
            assertFalse(saved.includedInSpending)
            assertTrue(db.captureReviewDao().listAll().isEmpty())
            assertEquals(2, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun absentPreferenceStillCallsFallbackUntilComplete() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val result = enrichment(calls) { id -> success(if (id == ScreenshotAiProviderId.DEEPSEEK) candidate else complete) }
            .enrichScreenshot("fallback", null, emptyList()) { byteArrayOf(1).inputStream() }
        assertEquals(2, calls.size)
        assertEquals(complete, result.modelCandidate)
        assertNull(result.failureReason)
    }

    @Test fun laterIncompleteProviderCannotEraseEarlierKnownFields() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        val result = enrichment(calls) { id ->
            if (id == ScreenshotAiProviderId.DEEPSEEK) success(candidate)
            else success(ScreenshotAiFieldCandidate(merchant = "残缺结果"))
        }.enrichScreenshot("partial", null, emptyList()) { byteArrayOf(1).inputStream() }
        assertEquals(2, calls.size)
        assertEquals(candidate, result.modelCandidate)
        assertNotNull(result.failureReason)
    }

    @Test fun missingAmountCannotBeBypassedByLearnedFields() = runTest {
        val calls = mutableListOf<ScreenshotAiProviderId>()
        var categoryChecks = 0
        val result = enrichment(calls, canResolve = { _, _ -> categoryChecks++; true }) { id ->
            success(if (id == ScreenshotAiProviderId.DEEPSEEK) candidate.copy(amount = null) else complete)
        }.enrichScreenshot("direction", null, emptyList()) { byteArrayOf(1).inputStream() }
        assertEquals(2, calls.size)
        assertEquals(0, categoryChecks)
        assertEquals(complete, result.modelCandidate)
    }

    private fun success(value: ScreenshotAiFieldCandidate) = ScreenshotAiProviderResult.Success(value, "{}")

    private fun enrichment(
        calls: MutableList<ScreenshotAiProviderId>,
        audit: ScreenshotAiAuditStore = NoAudit,
        canResolve: suspend (ScreenshotAiFieldCandidate, CategoryRuntimeCatalog) -> Boolean = { _, _ -> false },
        order: List<ScreenshotAiProviderId> = listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN),
        availabilityClock: () -> Long = { System.nanoTime() / 1_000_000L },
        model: () -> String = { "fixture" },
        respond: suspend (ScreenshotAiProviderId) -> ScreenshotAiProviderResult
    ) = ScreenshotAiEnrichmentCoordinator(
        providerSnapshots = { order.map {
            ScreenshotAiProviderSnapshot(ScreenshotAiProviderConfig(it, true, "https://fixture.invalid", model()), "test")
        } },
        providerFor = { id -> object : ScreenshotAiProvider {
            override val providerId = id
            override suspend fun analyze(config: ScreenshotAiProviderConfig, apiKey: String?, request: ScreenshotAiRequest): ScreenshotAiProviderResult {
                calls += id
                return respond(id)
            }
            override suspend fun queryBalance(config: ScreenshotAiProviderConfig, apiKey: String?) = error("unused")
        } }, audit = audit, canResolveLearnedFields = canResolve, availabilityClock = availabilityClock,
        // Field/timeout fixtures intentionally control their order. The production
        // five-model route is tested separately without this injected strategy.
        capturePlan = { configs -> listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN, ScreenshotAiProviderId.OPEN_ROUTER)
            .mapNotNull { id -> configs.firstOrNull { it.providerId == id } } })

    private object NoAudit : ScreenshotAiAuditStore {
        override suspend fun recordUsage(captureKey: String, providerId: ScreenshotAiProviderId, model: String,
            analysisIdentity: String, result: ScreenshotAiProviderResult, startedAt: Long, completedAt: Long) = Unit
        override suspend fun recordAnalysis(captureKey: String, assetId: String?, providerId: ScreenshotAiProviderId,
            model: String, analysisIdentity: String, rawResponse: String, candidate: ScreenshotAiFieldCandidate, createdAt: Long) = Unit
    }
}
