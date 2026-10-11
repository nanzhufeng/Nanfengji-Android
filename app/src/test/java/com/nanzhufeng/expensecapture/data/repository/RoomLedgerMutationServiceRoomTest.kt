package com.nanzhufeng.expensecapture.data.repository

import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.MerchantLearningDao
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * 红灯回归：8 月的旧实现把学习写入塞进编辑流水同一事务。学习表失败时，真实 SQLite 会连同
 * 用户选定的分类一起回滚；Fake DAO 无法证明这一点。这里必须使用 Room 生成的 DAO 与事务。
 */
@org.robolectric.annotation.Config(application = android.app.Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class RoomLedgerMutationServiceRoomTest {
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun equalAmountsInDifferentCurrenciesAreIndependentAutomaticBills() = runTest {
        val original = screenshotExpense(L1Category.FOOD, "饮料咖啡")
        val id = database.expenseDao().insert(original)
        val service = auditService()
        val event = automaticEvent(currency = "USD", merchant = original.merchant)
        val result = service.recordAutomaticEvent(event, com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.STANDARD_WINDOW)
        assertTrue("CNY and USD must not deduplicate: $result", result is LedgerMutationResult.Created)
        assertEquals(2, database.expenseDao().listAll().size)
        assertEquals("CNY", database.expenseDao().findById(id)?.currencyCode)
        assertTrue(service.recordAutomaticEvent(event, com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.STANDARD_WINDOW) is LedgerMutationResult.Duplicate)
    }

    @Test
    fun orderTimeFallbackCannotOverwriteDifferentCurrencyOrEventType() = runTest {
        val original = screenshotExpense(L1Category.FOOD, "饮料咖啡")
        val id = database.expenseDao().insert(original)
        val service = auditService()
        val result = service.recordAutomaticEvent(automaticEvent("USD", "另一店"),
            com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.SCREENSHOT_ORDER_TIME)
        assertTrue("different currency must be new: $result", result is LedgerMutationResult.Created)
        assertEquals(original.copy(id = id), database.expenseDao().findById(id))
        val income = service.recordAutomaticEvent(automaticEvent("CNY", "收入方").copy(eventType = EventType.INCOME),
            com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.SCREENSHOT_ORDER_TIME)
        assertTrue("income must not rewrite expense: $income", income is LedgerMutationResult.Created)
        assertEquals(original.copy(id = id), database.expenseDao().findById(id))
    }

    private fun automaticEvent(currency: String, merchant: String) = com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent(
        amount = 18.0, merchant = merchant, normalizedMerchant = merchant, rawText = "测试",
        l1Category = L1Category.FOOD, l2Category = "饮料咖啡", region = Region.CN,
        currencyCode = currency, timestamp = 1_000L, sourceType = SourceType.IMAGE,
        eventType = EventType.EXPENSE, confidence = 0.9)

    private fun auditService() = RoomLedgerMutationService(
        expenseDao = database.expenseDao(), merchantLearningDao = database.merchantLearningDao(),
        subscriptionDao = database.subscriptionDao(),
        transactionRunner = object : LedgerTransactionRunner {
            override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
        }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
        rateSnapshots = IdentityRateSnapshotPreparer)

    @Test
    fun reviewedImageBatchKeepsDifferentCurrencyAndDirectionWithSameAmount() = runTest {
        val day = java.time.Instant.ofEpochMilli(1_000).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        val expense = automaticEvent("CNY", "测试店")
        val events = listOf(expense, expense.copy(currencyCode = "USD"), expense.copy(eventType = EventType.INCOME))
        val result = auditService().replaceReviewedImageDays(events, setOf(day))
        assertEquals(3, result.insertedCount)
        assertEquals(3, result.insertedEventKeys.distinct().size)
        assertEquals(3, database.expenseDao().listAll().size)
    }

    @Test
    fun screenshotCategoryIsPersistedWhenCorrectionLearningWriteFails() = runTest {
        val expenseId = database.expenseDao().insert(
            screenshotExpense(
                l1Category = L1Category.FOOD,
                l2Category = "饮料咖啡"
            )
        )
        var recoveryRequests = 0
        val service = RoomLedgerMutationService(
            expenseDao = database.expenseDao(),
            merchantLearningDao = database.merchantLearningDao(),
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            },
            detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
            rateSnapshots = IdentityRateSnapshotPreparer,
            correctionLearningWriter = CorrectionLearningWriter { _, _ ->
                error("模拟学习表写入失败")
            },
            onAutomaticCorrectionRecoveryNeeded = { recoveryRequests += 1 },
            nowMillis = { 9_000L }
        )

        val result = service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = expenseId,
                amount = 18.0,
                merchant = "测试咖啡店",
                userRemark = "水果零食",
                l1Category = L1Category.FOOD,
                l2Category = "零食水果",
                region = Region.CN,
                timestamp = 1_000L,
                source = SourceType.IMAGE,
                eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(expenseId), result)
        val persisted = requireNotNull(database.expenseDao().findById(expenseId))
        assertEquals(L1Category.FOOD, persisted.l1Category)
        assertEquals("零食水果", persisted.l2Category)
        assertTrue(persisted.correctionLearningPending)
        assertEquals(L1Category.FOOD, persisted.correctionLearningOriginalL1)
        assertEquals("饮料咖啡", persisted.correctionLearningOriginalL2)
        assertEquals(1, recoveryRequests)
    }

    @Test
    fun quickCategoryChangeIsPersistedWhenLegacyLearningFails() = runTest {
        val expenseId = database.expenseDao().insert(
            screenshotExpense(
                l1Category = L1Category.SHOPPING,
                l2Category = "日用百货"
            )
        )
        val brokenLegacyLearning = object : MerchantLearningDao by database.merchantLearningDao() {
            override suspend fun weightsForMerchant(normalizedMerchant: String) =
                error("模拟旧商户学习表写入前读取失败")
        }
        val service = RoomLedgerMutationService(
            expenseDao = database.expenseDao(),
            merchantLearningDao = brokenLegacyLearning,
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            },
            detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
            rateSnapshots = IdentityRateSnapshotPreparer,
            correctionLearningWriter = NoopCorrectionLearningWriter,
            nowMillis = { 9_000L }
        )

        val result = service.correctCategory(expenseId, L1Category.FOOD)

        assertEquals(LedgerMutationResult.Updated(expenseId), result)
        val persisted = requireNotNull(database.expenseDao().findById(expenseId))
        assertEquals(L1Category.FOOD, persisted.l1Category)
        assertTrue(persisted.correctionLearningPending)
    }

    @Test
    fun migrationFromVersion26AddsTheRecoveryColumnsInRealSqlite() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(26) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )
        try {
            val sqlite = helper.writableDatabase
            AppDatabase.MIGRATION_26_27.migrate(sqlite)
            val columns = buildSet {
                sqlite.query("PRAGMA table_info(expenses)").use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) add(cursor.getString(nameIndex))
                }
            }

            assertTrue("correctionLearningPending" in columns)
            assertTrue("correctionLearningOriginalL1" in columns)
            assertTrue("correctionLearningOriginalL2" in columns)
            assertTrue("correctionLearningOriginalSource" in columns)
        } finally {
            helper.close()
        }
    }

    @Test
    fun deletionUsesTargetedSqlAndPreservesUnrelatedEvidence() = runTest {
        val id = database.expenseDao().insert(screenshotExpense(L1Category.FOOD, "烟酒茶"))
        val screenshotDao = database.screenshotEvidenceDao()
        val notificationDao = database.notificationEvidenceDao()
        val raw = "原始证据".repeat(1000)
        val linked = com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity(
            mediaStoreId = 700, contentUri = "content://test/700", capturedAt = 1, observedAt = 1,
            rawText = raw, linkedExpenseId = id,
            decision = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.DUPLICATE,
            decisionReason = "原原因")
        val evidenceId = screenshotDao.insert(linked)
        val unrelatedId = screenshotDao.insert(linked.copy(mediaStoreId = 701, linkedExpenseId = id + 100))
        val notificationId = notificationDao.insert(com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity(
            packageName = "test", appName = "test", title = "", text = "", rawText = raw,
            parsedAmount = 18.0, parsedMerchant = "", detectedSourceType = SourceType.ALIPAY,
            eventType = EventType.EXPENSE, timestamp = 1, linkedExpenseId = id,
            dedupGroupId = null, confidence = 1.0,
            decision = com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision.IMPORTED,
            decisionReason = ""))
        val integrity = com.nanzhufeng.expensecapture.data.evidence.EvidenceLinkIntegrityService(screenshotDao, notificationDao)
        fun service(failAfterWrite: Boolean) = RoomLedgerMutationService(
            expenseDao = database.expenseDao(), merchantLearningDao = database.merchantLearningDao(),
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction {
                    val result = block()
                    if (failAfterWrite) error("模拟提交失败")
                    result
                }
            }, detachDeletedEvidence = integrity::detachDeletedExpense,
            rateSnapshots = IdentityRateSnapshotPreparer)
        try { service(true).delete(id); org.junit.Assert.fail("应回滚") }
        catch (_: IllegalStateException) { }
        org.junit.Assert.assertNotNull(database.expenseDao().findById(id))
        assertEquals(id, screenshotDao.findById(evidenceId)?.linkedExpenseId)
        assertEquals(id, notificationDao.findById(notificationId)?.linkedExpenseId)
        assertEquals(LedgerMutationResult.Deleted(id, 1, 1), service(false).delete(id))
        org.junit.Assert.assertNull(database.expenseDao().findById(id))
        org.junit.Assert.assertNull(screenshotDao.findById(evidenceId)?.linkedExpenseId)
        assertEquals(raw, screenshotDao.findById(evidenceId)?.rawText)
        assertEquals("原原因；关联流水已删除，需重新核对", screenshotDao.findById(evidenceId)?.decisionReason)
        assertEquals(id + 100, screenshotDao.findById(unrelatedId)?.linkedExpenseId)
        org.junit.Assert.assertNull(notificationDao.findById(notificationId)?.linkedExpenseId)
        assertEquals("关联流水已删除，需重新核对", notificationDao.findById(notificationId)?.decisionReason)
    }

    @Test
    fun editorCommitUpdatesLiveVisibleWindowWithoutReopeningOrRefreshing() = kotlinx.coroutines.runBlocking {
        val id = database.expenseDao().insert(screenshotExpense(L1Category.FOOD, "烟酒茶"))
        val repository = RoomLedgerQueryRepository(database.expenseDao())
        val pages = kotlinx.coroutines.channels.Channel<LedgerPage>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val reader = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            repository.observeWindow(com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery(), LedgerWindowRequest())
                .collect { pages.send(it) }
        }
        val service = RoomLedgerMutationService(
            expenseDao = database.expenseDao(), merchantLearningDao = database.merchantLearningDao(),
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
            rateSnapshots = IdentityRateSnapshotPreparer)
        try {
            kotlinx.coroutines.withTimeout(10_000) { pages.receive() }
            val result = service.saveEditorDraft(ExpenseEditorDraft(
                expenseId = id, amount = 25.0, merchant = "测试咖啡店", userRemark = "刚保存的新备注",
                l1Category = L1Category.SHOPPING, l2Category = "日用百货", region = Region.CN,
                timestamp = 1_000, source = SourceType.IMAGE, eventType = EventType.EXPENSE))
            assertEquals(LedgerMutationResult.Updated(id), result)
            val visible = kotlinx.coroutines.withTimeout(10_000) {
                var page = pages.receive()
                while (page.items.singleOrNull()?.userRemark != "刚保存的新备注") page = pages.receive()
                page.items.single()
            }
            assertEquals(25.0, visible.amount, 0.0)
            assertEquals(L1Category.SHOPPING, visible.l1Category)
            assertEquals("日用百货", visible.l2Category)
        } finally { reader.cancel(); pages.close() }
    }

    private fun screenshotExpense(
        l1Category: L1Category,
        l2Category: String
    ) = ExpenseEntity(
        amount = 18.0,
        merchant = "测试咖啡店",
        normalizedMerchant = "测试咖啡店",
        rawText = "测试咖啡店 水果零食",
        l1Category = l1Category,
        l2Category = l2Category,
        region = Region.CN,
        timestamp = 1_000L,
        source = SourceType.IMAGE,
        confidence = 0.9,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "room-regression"
    )

    private object IdentityRateSnapshotPreparer : ExpenseRateSnapshotPreparer {
        override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity = entity
    }
}
