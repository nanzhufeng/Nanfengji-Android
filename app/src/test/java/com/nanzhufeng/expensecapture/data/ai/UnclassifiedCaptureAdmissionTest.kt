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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UnclassifiedCaptureAdmissionTest {
    private val capturedAt = 1_792_808_000_000L
    private val candidate = ScreenshotAiFieldCandidate(merchant = "测试主体甲", amount = 8.0,
        ledgerRemark = "测试交易", transactionTimeText = "2026-10-24 14:49:36",
        eventType = "EXPENSE", platform = "银行卡", orderId = "FIXTURE00000001")

    private fun database() = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
        .allowMainThreadQueries().build()

    private fun coordinator(db: AppDatabase, catalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults(),
        learned: CategoryChoice? = null): ScreenshotEvidenceCoordinator {
        val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
            }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
            rateSnapshots = object : ExpenseRateSnapshotPreparer {
                override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = entity
            })
        return ScreenshotEvidenceCoordinator(RoomScreenshotCapturePersistence(db.screenshotEvidenceDao(), mutations),
            reviewRepository = RoomCaptureReviewRepository(db.captureReviewDao()), modelRequired = true,
            categoryCatalogProvider = { catalog }, personalPreferenceFor = { learned })
    }

    @Test fun reliableUnknownCategoryAcrossFourteenPlatformLabelsPersistsOnceAndRetainsEvidence() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val platforms = listOf("支付宝", "淘宝", "京东", "抖音", "微信", "中国银行", "工商银行", "招商银行",
                "滴滴", "高德", "去哪儿", "携程", "拼多多", "美团")
            platforms.forEachIndexed { index, platform ->
                val raw = candidate.copy(platform = platform, amount = 8.0 + index, orderId = "FIXTURE00000%03d".format(index))
                val pending = core.beginWindowCapture("fixture-$index", capturedAt)
                val result = core.finishWindowCapture(pending, emptyList(), raw, "此前备用模型未确认分类")
                assertEquals(platform + ": " + result, ScreenshotCaptureDecision.IMPORTED, result.decision)
                val evidence = requireNotNull(db.screenshotEvidenceDao().findById(pending.id))
                val row = requireNotNull(db.expenseDao().findById(requireNotNull(evidence.linkedExpenseId)))
                assertEquals(L1Category.OTHER_ABNORMAL, row.l1Category)
                assertEquals("其他消费", row.l2Category)
                assertEquals(8.0 + index, row.amount, 0.0)
                assertEquals("测试交易", row.userRemark)
                val expectedSource = when (platform) {
                    "支付宝" -> "ALIPAY"
                    "淘宝" -> "TAOBAO"
                    "京东" -> "JD_BAITIAO"
                    "微信" -> "WECHAT_PAY"
                    "拼多多" -> "PINDUODUO"
                    "美团" -> "MEITUAN_MONTHLY_PAY"
                    else -> "ONE_SHOT_CAPTURE"
                }
                assertEquals("主动采集来源：$platform", expectedSource, row.source.name)
                assertEquals("fixture-$index", evidence.assetId)
                assertTrue(evidence.analysisSummary.orEmpty().contains("unclassified-category"))
                assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW,
                    core.finishWindowCapture(pending, emptyList(), raw, null).decision)
                val repeated = core.beginWindowCapture("fixture-repeat-$index", capturedAt + 1_000)
                assertEquals(ScreenshotCaptureDecision.DUPLICATE,
                    core.finishWindowCapture(repeated, emptyList(), raw, null).decision)
            }
            assertEquals(14, db.expenseDao().countAll())
            assertTrue(db.captureReviewDao().listAll().isEmpty())
        } finally { db.close() }
    }

    @Test fun manualImageImportKeepsImageSourceAlongsideGenericAndKnownPlatformCaptures() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val pending = core.beginWindowCapture("generic-active", capturedAt)
            assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(pending, emptyList(),
                candidate.copy(platform = "滴滴"), null).decision)
            val generic = db.expenseDao().findById(requireNotNull(db.screenshotEvidenceDao().findById(pending.id)?.linkedExpenseId))
            assertEquals("ONE_SHOT_CAPTURE", generic?.source?.name)
            val image = core.captureWithFeedback(ScreenshotMediaCandidate(91, "content://fixture/manual", "", capturedAt),
                emptyList(), assetId = "manual-image", sourceKind = EvidenceAssetSource.MANUAL_IMPORT,
                aiCandidate = candidate.copy(platform = "滴滴", amount = 9.0, orderId = "MANUAL00000002"))
            assertEquals(ScreenshotCaptureDecision.IMPORTED, image.decision)
            val imported = db.screenshotEvidenceDao().findByMediaStoreId(91)
            assertEquals(SourceType.IMAGE, db.expenseDao().findById(requireNotNull(imported?.linkedExpenseId))?.source)
            val known = core.beginWindowCapture("known-active", capturedAt)
            assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(known, emptyList(),
                candidate.copy(amount = 10.0, orderId = "BANK000000003"), null).decision)
            assertEquals(SourceType.BANK_CARD, db.expenseDao().findById(requireNotNull(
                db.screenshotEvidenceDao().findById(known.id)?.linkedExpenseId))?.source)
            assertEquals(3, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun completeTransactionStopsAfterFirstModelEvenWhenOnlyCategoryIsMissing() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val calls = mutableListOf<ScreenshotAiProviderId>()
            val audit = RoomScreenshotAiAuditStore(db.aiUsageDao(), db.aiAnalysisDao())
            val enrichment = ScreenshotAiEnrichmentCoordinator(
                providerSnapshots = { listOf(ScreenshotAiProviderId.DEEPSEEK, ScreenshotAiProviderId.QWEN).map {
                    ScreenshotAiProviderSnapshot(ScreenshotAiProviderConfig(it, true, "https://fixture.invalid", "fixture"), "test")
                } },
                providerFor = { id -> object : ScreenshotAiProvider {
                    override val providerId = id
                    override suspend fun analyze(config: ScreenshotAiProviderConfig, apiKey: String?, request: ScreenshotAiRequest): ScreenshotAiProviderResult {
                        calls += id
                        return ScreenshotAiProviderResult.Success(candidate, "{}")
                    }
                    override suspend fun queryBalance(config: ScreenshotAiProviderConfig, apiKey: String?) = error("unused")
                } }, audit = audit, canResolveLearnedFields = core::canResolveModelFields)
            val result = enrichment.enrichScreenshot("uncategorized", "fixture", emptyList()) { byteArrayOf(1).inputStream() }
            assertEquals(listOf(ScreenshotAiProviderId.DEEPSEEK), calls)
            assertEquals(candidate, result.modelCandidate)
            assertNull(result.failureReason)
            assertEquals("SUCCESS", db.aiUsageDao().listForCapture("uncategorized").single().status)
        } finally { db.close() }
    }

    @Test fun unknownCategoryCannotBypassMissingMoneyTimeDirectionOrRemark() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            listOf(candidate.copy(amount = null), candidate.copy(amount = 0.0), candidate.copy(amount = Double.NaN),
                candidate.copy(transactionTimeText = null), candidate.copy(transactionTimeText = "2026-02-30 12:00:00"),
                candidate.copy(eventType = null), candidate.copy(ledgerRemark = null)).forEachIndexed { index, raw ->
                val evidence = core.beginWindowCapture("invalid-$index", capturedAt)
                assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW,
                    core.finishWindowCapture(evidence, emptyList(), raw, null).decision)
            }
            assertEquals(0, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun explicitLearningStillOverridesFallbackAndModelCategory() = runTest {
        val db = database()
        try {
            val choice = CategoryChoice(L1Category.MEMBERSHIP, "Apple")
            val core = coordinator(db, learned = choice)
            val evidence = core.beginWindowCapture("learned", capturedAt)
            assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(evidence, emptyList(), candidate, null).decision)
            val row = requireNotNull(db.expenseDao().findById(requireNotNull(db.screenshotEvidenceDao().findById(evidence.id)?.linkedExpenseId)))
            assertEquals(choice.l1, row.l1Category)
            assertEquals(choice.l2, row.l2Category)
        } finally { db.close() }
    }

    @Test fun fallbackUsesRenamedEnabledCategoryAndNeverResurrectsDisabledCategory() = runTest {
        for (enabled in listOf(true, false)) {
            val db = database()
            try {
                val catalog = listOf(ManagedCategoryGroup(L1Category.OTHER_ABNORMAL, "其他", listOf(
                    ManagedL2Category(ManagedCategoryEntity.defaultL2Key(L1Category.OTHER_ABNORMAL, 0),
                        "稍后分类", true, enabled)
                ))).toRuntimeCategoryCatalog()
                val core = coordinator(db, catalog)
                val evidence = core.beginWindowCapture("renamed-$enabled", capturedAt)
                val result = core.finishWindowCapture(evidence, emptyList(), candidate, null)
                if (enabled) {
                    assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
                    val row = requireNotNull(db.expenseDao().findById(requireNotNull(
                        db.screenshotEvidenceDao().findById(evidence.id)?.linkedExpenseId)))
                    assertEquals("稍后分类", row.l2Category)
                } else {
                    assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
                    assertEquals(0, db.expenseDao().countAll())
                }
            } finally { db.close() }
        }
    }

    @Test fun knownModelCategoryAndNonTransactionsNeverUseUnclassifiedFallback() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val evidence = core.beginWindowCapture("known", capturedAt)
            assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(evidence, emptyList(),
                candidate.copy(categoryHint = "会员订阅/Apple"), null).decision)
            val saved = requireNotNull(db.screenshotEvidenceDao().findById(evidence.id))
            assertEquals("Apple", db.expenseDao().findById(requireNotNull(saved.linkedExpenseId))?.l2Category)
            assertFalse(saved.analysisSummary.orEmpty().contains("unclassified-category"))
            val nonTransaction = core.beginWindowCapture("non-transaction", capturedAt)
            assertEquals(ScreenshotCaptureDecision.IGNORED, core.finishWindowCapture(nonTransaction, emptyList(),
                candidate.copy(eventType = "NOT_TRANSACTION"), null).decision)
            assertEquals(1, db.expenseDao().countAll())
        } finally { db.close() }
    }
    @Test fun dateOnlyBankTransactionPreservesDateAndUsesCaptureClockWithOrWithoutCategory() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val recordingAt = capturedAt + 86_400_000L
            val clock = java.time.Instant.ofEpochMilli(recordingAt).atZone(java.time.ZoneId.systemDefault())
            val expected = java.time.LocalDate.of(2026, 10, 24).atTime(clock.toLocalTime().withNano(0))
                .atZone(clock.zone).toInstant().toEpochMilli()
            for ((index, category) in listOf(null, "会员订阅/Apple").withIndex()) {
                val raw = candidate.copy(transactionTimeText = "2026-10-24", categoryHint = category,
                    orderId = "DATEONLY0000$index", amount = 10.0 + index)
                val evidence = core.beginWindowCapture("date-only-$index", recordingAt)
                val result = core.finishWindowCapture(evidence, emptyList(), raw, null)
                assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
                val saved = requireNotNull(db.screenshotEvidenceDao().findById(evidence.id))
                assertEquals(expected, db.expenseDao().findById(requireNotNull(saved.linkedExpenseId))?.timestamp)
                assertTrue(saved.analysisSummary.orEmpty().contains("ORDER_DATE"))
                val second = core.beginWindowCapture("date-again-$index", recordingAt + 60_000)
                assertEquals(ScreenshotCaptureDecision.DUPLICATE, core.finishWindowCapture(second, emptyList(), raw, null).decision)
            }
            assertEquals(2, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun providedInvalidDateCannotWriteAtCaptureTimeEvenWhenCategoryIsKnown() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val evidence = core.beginWindowCapture("invalid-known-date", capturedAt)
            assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, core.finishWindowCapture(evidence, emptyList(),
                candidate.copy(transactionTimeText = "2026-02-30", categoryHint = "会员订阅/Apple"), null).decision)
            assertEquals(0, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun sameOrderDateOnlyRepairsOldCaptureDateWithoutDuplicatingOrOverwritingUserCorrection() = runTest {
        for (userCorrected in listOf(false, true)) {
            val db = database()
            try {
                val core = coordinator(db)
                val raw = candidate.copy(transactionTimeText = null, categoryHint = "会员订阅/Apple")
                val oldEvidence = core.beginWindowCapture("old-clock", capturedAt)
                assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(oldEvidence, emptyList(), raw, null).decision)
                val id = requireNotNull(db.screenshotEvidenceDao().findById(oldEvidence.id)?.linkedExpenseId)
                val oldRow = requireNotNull(db.expenseDao().findById(id))
                if (userCorrected) db.expenseDao().update(oldRow.copy(userCorrected = true))
                val retried = core.beginWindowCapture("date-retry", capturedAt + 60_000)
                assertEquals(ScreenshotCaptureDecision.DUPLICATE, core.finishWindowCapture(retried, emptyList(),
                    raw.copy(transactionTimeText = "2026-10-20"), null).decision)
                val clock = java.time.Instant.ofEpochMilli(capturedAt + 60_000).atZone(java.time.ZoneId.systemDefault())
                val expected = java.time.LocalDate.of(2026, 10, 20).atTime(clock.toLocalTime().withNano(0))
                    .atZone(clock.zone).toInstant().toEpochMilli()
                assertEquals(if (userCorrected) oldRow.timestamp else expected, db.expenseDao().findById(id)?.timestamp)
                assertEquals(1, db.expenseDao().countAll())
            } finally { db.close() }
        }
    }

    @Test fun modelInventedYearIsIgnoredButVisibleHistoricalYearIsPreservedInRealLedger() = runTest {
        val db = database()
        try {
            val core = coordinator(db)
            val zone = java.time.ZoneId.systemDefault()
            val recording = java.time.LocalDateTime.of(2026, 10, 25, 11, 45).atZone(zone).toInstant().toEpochMilli()
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            for ((index, visible) in listOf(false, true).withIndex()) {
                val value = candidate.copy(transactionTimeText = "2024-10-24 11:01:05", categoryHint = "出行交通/打车公交",
                    amount = 11.9 + index, orderId = "YEARFIX0000$index")
                val fields = (json.encodeToJsonElement(ScreenshotAiFieldCandidate.serializer(), value) as kotlinx.serialization.json.JsonObject).toMutableMap()
                fields["transactionYearVisible"] = kotlinx.serialization.json.JsonPrimitive(visible)
                val raw = json.decodeFromJsonElement(ScreenshotAiFieldCandidate.serializer(), kotlinx.serialization.json.JsonObject(fields))
                val evidence = core.beginWindowCapture("year-$visible", recording)
                assertEquals(ScreenshotCaptureDecision.IMPORTED, core.finishWindowCapture(evidence, emptyList(), raw, null).decision)
                val saved = requireNotNull(db.screenshotEvidenceDao().findById(evidence.id))
                val expected = java.time.LocalDateTime.of(if (visible) 2024 else 2026, 10, 24, 11, 1, 5)
                    .atZone(zone).toInstant().toEpochMilli()
                assertEquals(expected, db.expenseDao().findById(requireNotNull(saved.linkedExpenseId))?.timestamp)
            }
        } finally { db.close() }
    }

}
