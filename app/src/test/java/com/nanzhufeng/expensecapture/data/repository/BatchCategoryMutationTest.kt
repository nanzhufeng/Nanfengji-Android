package com.nanzhufeng.expensecapture.data.repository

import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@org.robolectric.annotation.Config(application = android.app.Application::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class BatchCategoryMutationTest {
    private lateinit var db: AppDatabase
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build() }
    @After fun close() { db.close() }
    private fun row(amount: Double = 18.0) = ExpenseEntity(
        amount = amount, merchant = "测试商户", normalizedMerchant = "测试商户", rawText = "保留证据",
        userRemark = "保留备注", l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费",
        region = Region.CN, timestamp = 1000, source = SourceType.IMAGE, confidence = .8,
        eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "test:$amount", createdAt = 1000, updatedAt = 1000
    )
    private fun service(scope: CoroutineScope? = null, writer: CorrectionLearningWriter = NoopCorrectionLearningWriter) = RoomLedgerMutationService(
        db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
        object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
        { DetachedEvidenceLinks(0, 0) }, ExpenseRateSnapshotPreparer { entity, _ -> entity },
        correctionLearningWriter = writer, correctionScope = scope, nowMillis = { 9000 }
    )
    @Test fun batchChangesOnlySelectedCategoriesAndPreservesTransactionFacts() = runTest {
        val a = db.expenseDao().insert(row()); val b = db.expenseDao().insert(row(39.9)); val untouched = db.expenseDao().insert(row(200.0))
        val original = db.expenseDao().findById(b)!!
        assertEquals(BatchCategoryResult.Saved(2), service().changeCategories(setOf(a,b), CategoryChoice(L1Category.FOOD, "零食水果")))
        val saved = db.expenseDao().findById(b)!!
        assertEquals(original.copy(l1Category = L1Category.FOOD, l2Category = "零食水果", userCorrected = true, updatedAt = 9000,
            correctionLearningPending = true, correctionLearningOriginalL1 = L1Category.OTHER_ABNORMAL,
            correctionLearningOriginalL2 = "其他消费", correctionLearningOriginalSource = SourceType.IMAGE,
            correctionLearningOriginalEventType = EventType.EXPENSE, correctionLearningOriginalCurrencyCode = "CNY",
            correctionLearningOriginalRemark = "保留备注"), saved)
        assertEquals(L1Category.OTHER_ABNORMAL, db.expenseDao().findById(untouched)!!.l1Category)
        val queries = RoomLedgerQueryRepository(db.expenseDao())
        assertEquals(1, queries.observeSummary(LedgerQuery(effectiveCategory = L1Category.OTHER_ABNORMAL)).first().recordCount)
        assertEquals(2, queries.observeSummary(LedgerQuery(effectiveCategory = L1Category.FOOD)).first().recordCount)
    }
    @Test fun missingSelectionRejectsWholeBatchWithoutPartialWrites() = runTest {
        val id = db.expenseDao().insert(row())
        assertTrue(service().changeCategories(setOf(id, 999), CategoryChoice(L1Category.FOOD, "零食水果")) is BatchCategoryResult.Rejected)
        assertEquals(L1Category.OTHER_ABNORMAL, db.expenseDao().findById(id)!!.l1Category)
    }
    @Test fun writeFailureRollsBackEverySelectedRow() = runTest {
        val a = db.expenseDao().insert(row()); val b = db.expenseDao().insert(row(39.9))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_batch BEFORE UPDATE ON expenses WHEN NEW.id = $b BEGIN SELECT RAISE(ABORT, 'test write failure'); END")
        assertTrue(runCatching { service().changeCategories(linkedSetOf(a,b), CategoryChoice(L1Category.FOOD,"早餐")) }.isFailure)
        assertEquals("其他消费", db.expenseDao().findById(a)!!.l2Category)
        assertEquals("其他消费", db.expenseDao().findById(b)!!.l2Category)
    }
    @Test fun applyingSameCategoryTwiceIsIdempotent() = runTest {
        val id = db.expenseDao().insert(row())
        val service = service()
        assertEquals(BatchCategoryResult.Saved(1), service.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD,"早餐")))
        val saved = db.expenseDao().findById(id)
        assertEquals(BatchCategoryResult.Saved(0), service.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD,"早餐")))
        assertEquals(saved, db.expenseDao().findById(id))
    }
    @Test fun anotherEditWhileLearningIsPendingKeepsTheOriginalModelCategory() = runTest {
        val id = db.expenseDao().insert(row())
        val attempts = mutableListOf<Pair<L1Category, L1Category>>()
        val mutations = service(writer = CorrectionLearningWriter { before, after ->
            attempts += before.l1Category to after.l1Category
            false // Learning has not committed; the recovery snapshot remains necessary.
        })
        mutations.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD, "早餐"))
        mutations.changeCategories(setOf(id), CategoryChoice(L1Category.TRANSPORT, "公交地铁"))
        val saved = db.expenseDao().findById(id)!!
        assertEquals(L1Category.TRANSPORT, saved.l1Category)
        assertEquals("不能把用户上一次选择冒充模型原分类", L1Category.OTHER_ABNORMAL, saved.correctionLearningOriginalL1)
        assertEquals("其他消费", saved.correctionLearningOriginalL2)
        assertEquals(L1Category.OTHER_ABNORMAL to L1Category.TRANSPORT, attempts.last())
    }
    @Test fun committedEditorSaveDoesNotWaitForSlowLearning() = runTest {
        val id = db.expenseDao().insert(row())
        val learnerStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writer = CorrectionLearningWriter { _, _ -> learnerStarted.complete(Unit); release.await(); true }
        val task = async { service(backgroundScope, writer).saveEditorDraft(ExpenseEditorDraft(id,18.0,"测试商户","保留备注",L1Category.FOOD,"零食水果",Region.CN,1000,SourceType.IMAGE,EventType.EXPENSE)) }
        // Wait for the ledger commit and learning to start, then inspect save completion.
        learnerStarted.await()
        runCurrent()
        val returnedBeforeLearning = task.isCompleted
        release.complete(Unit)
        assertEquals(LedgerMutationResult.Updated(id), task.await())
        assertTrue("账单已提交，保存不应等待分类学习", returnedBeforeLearning)
    }
    @Test fun returningToOriginalCategoryCancelsUncommittedLearning() = runTest {
        val id = db.expenseDao().insert(row())
        val mutations = service()
        mutations.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD, "早餐"))
        mutations.changeCategories(setOf(id), CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费"))
        val saved = db.expenseDao().findById(id)!!
        assertFalse(saved.correctionLearningPending)
        assertNull(saved.correctionLearningOriginalL1)
    }
    @Test fun pendingRecoveryWorksEvenWhenOlderLearningEventsExist() = runTest {
        val id = db.expenseDao().insert(row().copy(rawText = "公交月票服务", userRemark = "公交月票"))
        val dao = db.correctionLearningDao()
        val writer = RoomCorrectionLearningWriter(dao, { null }, { false })
        service(writer = writer).changeCategories(setOf(id), CategoryChoice(L1Category.FOOD, "早餐"))
        val recovery = CorrectionLearningHistoricalBackfill(db.expenseDao(), dao,
            object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } })
        for (choice in listOf(CategoryChoice(L1Category.TRANSPORT, "公交地铁"), CategoryChoice(L1Category.LIVING, "物业费用"))) {
            service().changeCategories(setOf(id), choice)
            assertTrue(db.expenseDao().findById(id)!!.correctionLearningPending)
            recovery.processNextBatch()
            assertFalse("已有旧事件不能阻断最新人工修正恢复", db.expenseDao().findById(id)!!.correctionLearningPending)
            assertEquals(choice.l1, dao.listAllEvents().last().correctedL1)
        }
        assertEquals(3, dao.listAllEvents().size)
        assertTrue(dao.listAllEvents().dropLast(1).all { it.status == "SUPERSEDED" })
        assertEquals(L1Category.LIVING, dao.listAllMemories().single { it.enabled }.l1Category)
    }
}
