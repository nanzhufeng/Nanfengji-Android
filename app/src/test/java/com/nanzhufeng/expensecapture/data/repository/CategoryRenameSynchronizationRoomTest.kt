package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CategoryRenameSynchronizationRoomTest {
    @Test fun explicitPortableCategoriesArePreservedWhileUnknownAutomaticCategoriesAreRejected() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val mutations = service(db, repo)
            val event = ParsedExpenseEvent(amount = 32.70, merchant = "饭店", normalizedMerchant = "饭店",
                rawText = "用户明确导入的分类", l1Category = L1Category.FOOD, l2Category = "公司午餐", region = Region.CN,
                timestamp = 1_000L, sourceType = SourceType.CSV, confidence = 1.0, eventType = EventType.EXPENSE)
            val policy = com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.STANDARD_WINDOW
            assertTrue(mutations.recordAutomaticEvent(event, policy)
                is com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult.Created)
            assertEquals("公司午餐", db.expenseDao().listAll().single().l2Category)
            assertTrue(mutations.recordAutomaticEvent(event.copy(sourceType = SourceType.IMAGE, merchant = "另一店", normalizedMerchant = "另一店"), policy)
                is com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult.Rejected)
        } finally { db.close() }
    }

    @Test fun batchEditsResolveLatestNameAndDoNotAcceptDisabledCategories() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            repo.renameL2(key, "配送餐食")
            val id = db.expenseDao().insert(expense("早中晚餐"))
            val mutations = service(db, repo)
            assertTrue(mutations.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD, "外卖聚餐"))
                is com.nanzhufeng.expensecapture.domain.ledger.mutation.BatchCategoryResult.Saved)
            assertEquals("配送餐食", db.expenseDao().findById(id)!!.l2Category)
            repo.disableL2(key)
            assertTrue(mutations.changeCategories(setOf(id), CategoryChoice(L1Category.FOOD, "配送餐食"))
                is com.nanzhufeng.expensecapture.domain.ledger.mutation.BatchCategoryResult.Rejected)
        } finally { db.close() }
    }

    @Test fun failedReferenceUpdateRollsBackTheDirectoryAndTheLedgerTogether() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            val before = db.categoryDao().findByKey(key)!!
            val id = db.expenseDao().insert(expense(before.name))
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_category_update BEFORE UPDATE OF l2Category ON expenses BEGIN SELECT RAISE(ABORT, 'fixture rollback'); END")
            assertTrue(runCatching { repo.renameL2(key, "配送餐食") }.isFailure)
            assertEquals(before, db.categoryDao().findByKey(key))
            assertEquals(before.name, db.expenseDao().findById(id)!!.l2Category)
            assertEquals(32.70, db.expenseDao().findById(id)!!.amount, 0.0)
        } finally { db.close() }
    }

    @Test fun renamedPlanAndLearningMemoryFollowDirectoryWithoutRewritingAuditFacts() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            val old = db.categoryDao().findByKey(key)!!.name
            val id = db.expenseDao().insert(expense(old))
            val event = CorrectionLearningEventEntity(expenseId = id, revision = 1, sourceType = SourceType.IMAGE,
                originalL1 = L1Category.FOOD, originalL2 = old, correctedL1 = L1Category.FOOD, correctedL2 = old,
                decisionSource = "AUTOMATIC", normalizedMerchant = "饭店", safeProductSemantic = "下饭菜",
                evidenceState = "MISSING", consentAtCreation = false, localApplied = true,
                status = "BLOCKED_LEARNING_OFF", createdAt = 1, updatedAt = 2)
            val eventId = db.correctionLearningDao().insertEvent(event)
            db.correctionLearningDao().insertMemory(PersonalCategoryMemoryEntity(eventId = eventId, expenseId = id,
                normalizedMerchant = "饭店", productFingerprint = "下饭菜", l1Category = L1Category.FOOD,
                l2Category = old, specificity = "MERCHANT_PRODUCT", createdAt = 1, updatedAt = 2))
            db.subscriptionDao().insertPlan(SubscriptionPlanEntity(planKey = "fixture", displayName = "餐食",
                merchant = "饭店", normalizedMerchant = "饭店", amount = 32.70, l1Category = L1Category.FOOD,
                region = Region.CN, currencyCode = "CNY", accountName = "", l2Category = old, note = "",
                cadence = com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence.MONTHLY,
                billingMonth = null, billingDay = 1, effectiveStartEpochDay = 1))
            repo.renameL2(key, "配送餐食")
            assertEquals("配送餐食", db.correctionLearningDao().listAllMemories().single().l2Category)
            assertEquals("配送餐食", db.subscriptionDao().allPlans().single().l2Category)
            assertEquals(event.copy(id = eventId), db.correctionLearningDao().listAllEvents().single())
        } finally { db.close() }
    }

    @Test fun automaticWritesFollowRenamedDirectoryAndRejectDisabledTargets() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            repo.renameL2(key, "配送餐食")
            val service = service(db, repo)
            val event = ParsedExpenseEvent(amount = 32.70, merchant = "饭店", normalizedMerchant = "饭店",
                rawText = "原始证据", l1Category = L1Category.FOOD, l2Category = "外卖聚餐", region = Region.CN,
                timestamp = 1_000L, sourceType = SourceType.IMAGE, confidence = 1.0, eventType = EventType.EXPENSE)
            val policy = com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy.STANDARD_WINDOW
            assertTrue(service.recordAutomaticEvent(event, policy) is com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult.Created)
            assertEquals("配送餐食", db.expenseDao().listAll().single().l2Category)
            repo.disableL2(key)
            assertTrue(service.recordAutomaticEvent(event.copy(merchant = "另一饭店", normalizedMerchant = "另一饭店"), policy)
                is com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult.Rejected)
            assertEquals(1, db.expenseDao().countAll())
        } finally { db.close() }
    }

    @Test fun renamingAStableCategoryUpdatesExistingBillsAndExportWithoutChangingMoney() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            val old = db.categoryDao().findByKey(key)!!.name
            val id = db.expenseDao().insert(expense(old))
            repo.renameL2(key, "配送餐食")
            val saved = db.expenseDao().findById(id)!!
            assertEquals("配送餐食", saved.l2Category)
            assertEquals(32.70, saved.amount, 0.0)
            assertEquals(1, db.expenseDao().countAll())
            val catalog = repo.currentRuntimeCatalog()
            assertEquals(CategoryChoice(L1Category.FOOD, "配送餐食"), catalog.resolveLabel("外卖聚餐"))
            val exported = com.nanzhufeng.expensecapture.data.importexport.PortableLedgerFormat.row(saved)
            assertEquals("配送餐食", exported[11])
        } finally { db.close() }
    }

    @Test fun upgradeSynchronizesExplicitRetiredNamesWithCurrentDirectory() = runTest {
        val context = RuntimeEnvironment.getApplication(); val name = "latest-categories-${java.util.UUID.randomUUID()}.db"
        var db: AppDatabase? = null
        try {
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)
            db.categoryDao().upsert(db.categoryDao().findByKey(key)!!.copy(name = "外卖"))
            val id = db.expenseDao().insert(expense("外卖聚餐"))
            val mealKey = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 0)
            db.categoryDao().upsert(db.categoryDao().findByKey(mealKey)!!.copy(name = "早餐"))
            val mealId = db.expenseDao().insert(expense("正餐").copy(amount = 12.5))
            db.close(); db = null
            context.openOrCreateDatabase(name, 0, null).use { it.version = 31 }
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries()
                .addMigrations(*AppDatabase.MIGRATIONS).build()
            assertEquals("外卖", db.expenseDao().findById(id)!!.l2Category)
            assertEquals(32.70, db.expenseDao().findById(id)!!.amount, 0.0)
            assertEquals("外卖", db.categoryDao().findByKey(key)!!.name)
            assertEquals("早中晚餐", db.categoryDao().findByKey(mealKey)!!.name)
            assertEquals("早中晚餐", db.expenseDao().findById(mealId)!!.l2Category)
            assertEquals(12.5, db.expenseDao().findById(mealId)!!.amount, 0.0)
        } finally { db?.close(); context.deleteDatabase(name) }
    }

    private fun service(db: AppDatabase, repo: CategoryRepository) = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                object : LedgerTransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
                }, { com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks(0, 0) },
                object : com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity = entity
                }, categoryCatalogProvider = { repo.currentRuntimeCatalog() })

    private fun expense(l2: String) = ExpenseEntity(amount = 32.70, merchant = "饭店",
        normalizedMerchant = "饭店", rawText = "原始证据", l1Category = L1Category.FOOD,
        l2Category = l2, region = Region.CN, timestamp = 1_000L, source = SourceType.IMAGE,
        confidence = 1.0, eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "fixture")
}
