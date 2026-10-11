package com.nanzhufeng.expensecapture.data.db

import android.app.Application
import androidx.room.Room
import com.nanzhufeng.expensecapture.data.repository.CategoryRepositoryImpl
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
class CategoryRevisionMigrationTest {
    @Test fun oldUpgradePreservesCustomRetiredNamesAndOriginalCorrectionFacts() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val name = "category-original-facts-${java.util.UUID.randomUUID()}.db"
        var db: AppDatabase? = null
        try {
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()
            db.categoryDao().upsert(ManagedCategoryEntity("custom-coffee", 2, "l1:FOOD", L1Category.FOOD,
                "饮料咖啡", 0, builtIn = false))
            fun expense(label: String) = ExpenseEntity(amount = 12.5, merchant = "fixture", normalizedMerchant = "fixture",
                rawText = "原始账单", l1Category = L1Category.FOOD, l2Category = label, region = Region.CN,
                timestamp = 1000L, source = SourceType.MANUAL, confidence = 1.0, eventType = EventType.EXPENSE,
                includedInSpending = true, dedupGroupId = label, correctionLearningOriginalL1 = L1Category.FOOD,
                correctionLearningOriginalL2 = "早餐")
            val customId = db.expenseDao().insert(expense("饮料咖啡"))
            val mealId = db.expenseDao().insert(expense("正餐"))
            val before = db.expenseDao().listAll().associateBy { it.id }
            val event = CorrectionLearningEventEntity(expenseId = mealId, revision = 1, sourceType = SourceType.IMAGE,
                originalL1 = L1Category.FOOD, originalL2 = "早餐", correctedL1 = L1Category.FOOD, correctedL2 = "正餐",
                decisionSource = "MANUAL", normalizedMerchant = "fixture", safeProductSemantic = "午饭餐食", evidenceState = "MISSING",
                consentAtCreation = false, localApplied = true, status = "LOCAL_APPLIED", createdAt = 10, updatedAt = 10)
            db.correctionLearningDao().insertEvent(event)
            db.ledgerLearningDao().insertCorrection(LedgerLearningCorrectionEntity(expenseId = mealId, evidenceId = 0,
                originalL1 = L1Category.FOOD, originalL2 = "早餐", correctedL1 = L1Category.FOOD, correctedL2 = "正餐",
                normalizedMerchant = "fixture", merchantSemantic = "fixture", productSemantic = "午饭餐食", changedFields = "CATEGORY", createdAt = 10))
            val originals = db.correctionLearningDao().listAllEvents()
            val legacy = db.ledgerLearningDao().listAllCorrections()
            db.close(); db = null
            context.openOrCreateDatabase(name, 0, null).use { it.version = 30 }
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries()
                .addMigrations(AppDatabase.MIGRATION_30_31, AppDatabase.MIGRATION_31_32).build()
            assertEquals(before.getValue(customId), db.expenseDao().findById(customId))
            assertEquals(before.getValue(mealId).copy(l2Category = "早中晚餐"), db.expenseDao().findById(mealId))
            assertEquals(originals, db.correctionLearningDao().listAllEvents())
            assertEquals(legacy, db.ledgerLearningDao().listAllCorrections())
        } finally { db?.close(); context.deleteDatabase(name) }
    }

    @Test fun upgradeMergesHistoricalMealsAndPreservesMoneyAndCustomIdentity() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val name = "category-revision-${java.util.UUID.randomUUID()}.db"
        var db: AppDatabase? = null
        try {
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()
            val ids = listOf("早餐", "正餐", "饮料咖啡").mapIndexed { i, l2 ->
                db!!.expenseDao().insert(ExpenseEntity(amount = 12.5 + i, merchant = "测试商户", normalizedMerchant = "测试商户",
                    rawText = "原始账单", l1Category = L1Category.FOOD, l2Category = l2, region = Region.CN,
                    timestamp = 1000L + i, source = SourceType.MANUAL, confidence = 1.0, eventType = EventType.EXPENSE,
                    includedInSpending = true, dedupGroupId = "test-$i"))
            }
            val repo = CategoryRepositoryImpl(db.categoryDao())
            repo.ensureSeeded()
            val primary = repo.addL1("宠物生活")
            repo.addL2(primary, "宠物医疗")
            repo.renameL1(primary, "宠物开销")
            db.close(); db = null
            context.openOrCreateDatabase(name, 0, null).use { it.version = 30 }
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries()
                .addMigrations(AppDatabase.MIGRATION_30_31, AppDatabase.MIGRATION_31_32).build()
            assertEquals(listOf("早中晚餐", "早中晚餐", "烟酒茶"), ids.map { db!!.expenseDao().findById(it)!!.l2Category })
            assertEquals(listOf(12.5, 13.5, 14.5), ids.map { db!!.expenseDao().findById(it)!!.amount })
            assertEquals(3, db.expenseDao().countAll())
            val loaded = CategoryRepositoryImpl(db.categoryDao()).enabledGroupsSnapshot().first { it.l1 == primary }
            assertEquals("宠物开销", loaded.label)
            assertTrue(loaded.l2Options.any { it.name == "宠物医疗" })
        } finally { db?.close(); context.deleteDatabase(name) }
    }
}
