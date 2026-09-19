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
