package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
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
class FoodCategoryIdentitySafetyRoomTest {
    // 2026-07-20 published directory: breakfast, regular meal, drinks, snacks, takeaway.
    private val published = listOf("早中晚餐", "正餐", "烟酒茶", "零食水果", "外卖")

    private fun rows() = listOf(ManagedCategoryEntity(ManagedCategoryEntity.l1Key(L1Category.FOOD),
        1, "", L1Category.FOOD, "饮食消费", 0, builtIn = true)) + published.mapIndexed { i, name ->
        ManagedCategoryEntity(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, i), 2,
            ManagedCategoryEntity.l1Key(L1Category.FOOD), L1Category.FOOD, name, i,
            enabled = i != 1, builtIn = true)
    }
    private fun expense(name: String, i: Int) = ExpenseEntity(amount = 10.0 + i,
        merchant = "fixture-$i", normalizedMerchant = "fixture-$i", rawText = "证据-$i",
        l1Category = L1Category.FOOD, l2Category = name, region = Region.CN,
        timestamp = 1000L + i, source = SourceType.CSV, confidence = 1.0,
        userCorrected = true, eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "fixture-$i")

    @Test fun aCustomRetiredLabelCannotSuppressADistinctMissingDefault() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            db.categoryDao().upsertAll(rows().filterNot { it.key == ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 2) })
            db.categoryDao().upsert(ManagedCategoryEntity("custom-drinks", 2, "l1:FOOD", L1Category.FOOD, "饮料", 8))
            val id = db.expenseDao().insert(expense("饮料", 0)); val before = db.expenseDao().findById(id)
            val repo = CategoryRepositoryImpl(db.categoryDao()); repo.ensureSeeded()
            assertEquals("烟酒茶", db.categoryDao().findByKey(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 2))?.name)
            assertEquals("饮料", repo.currentRuntimeCatalog().resolveLabel("饮料")?.l2)
            assertEquals(before, db.expenseDao().findById(id))
        } finally { db.close() }
    }
    @Test fun retiredBuiltInDirectoryNamesBecomeCurrentWithoutReclassifyingSavedCustomRows() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            db.categoryDao().upsertAll(rows().map { if (it.key == ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 2)) it.copy(name = "饮料") else it })
            db.categoryDao().upsert(ManagedCategoryEntity("custom-drinks", 2, "l1:FOOD", L1Category.FOOD, "饮料", 8))
            db.categoryDao().upsert(ManagedCategoryEntity("l1:MEMBERSHIP", 1, "", L1Category.MEMBERSHIP, "会员订阅", 1, builtIn = true))
            db.categoryDao().upsert(ManagedCategoryEntity(ManagedCategoryEntity.defaultL2Key(L1Category.MEMBERSHIP, 0),
                2, "l1:MEMBERSHIP", L1Category.MEMBERSHIP, "AI 工具会员", 0, builtIn = true))
            val id = db.expenseDao().insert(expense("饮料", 0)); val before = db.expenseDao().findById(id)
            CategoryRepositoryImpl(db.categoryDao()).ensureSeeded()
            assertEquals("烟酒茶", db.categoryDao().findByKey(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 2))?.name)
            assertEquals("AI", db.categoryDao().findByKey(ManagedCategoryEntity.defaultL2Key(L1Category.MEMBERSHIP, 0))?.name)
            assertEquals(before, db.expenseDao().findById(id))
        } finally { db.close() }
    }

    @Test fun upgradeOnlyMergesExplicitRetiredLabelsAndPreservesEveryOtherSavedFact() = runTest {
        val context = RuntimeEnvironment.getApplication(); val name = "food-identity-${java.util.UUID.randomUUID()}.db"
        var db: AppDatabase? = null
        try {
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()
            db.categoryDao().upsertAll(rows())
            val choices = listOf("早中晚餐", "烟酒茶", "零食水果", "外卖", "外卖聚餐", "公司午餐", "饮料", "饮料咖啡", "早餐", "正餐")
            choices.forEachIndexed { i, l2 -> db.expenseDao().insert(expense(l2, i)) }
            val before = db.expenseDao().listAll().associateBy { it.id }
            db.close(); db = null
            context.openOrCreateDatabase(name, 0, null).use { it.version = 31 }
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries()
                .addMigrations(*AppDatabase.MIGRATIONS).build()
            val after = db.expenseDao().listAll().associateBy { it.id }
            assertEquals(before.keys, after.keys)
            before.forEach { (id, row) ->
                assertEquals("saved category: ${row.l2Category}",
                    row.copy(l2Category = mapOf("外卖聚餐" to "外卖", "饮料" to "烟酒茶", "饮料咖啡" to "烟酒茶", "早餐" to "早中晚餐", "正餐" to "早中晚餐")[row.l2Category] ?: row.l2Category), after[id])
            }
        } finally { db?.close(); context.deleteDatabase(name) }
    }

    @Test fun publishedSlotAliasesCannotTurnTakeawayIntoMealsOrSnacksIntoTea() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            db.categoryDao().upsertAll(rows())
            val catalog = CategoryRepositoryImpl(db.categoryDao()).currentRuntimeCatalog()
            assertEquals(CategoryChoice(L1Category.FOOD, "外卖"), catalog.resolveLabel("外卖聚餐"))
            for (leaf in listOf("早中晚餐", "烟酒茶", "零食水果", "外卖")) {
                assertEquals(CategoryChoice(L1Category.FOOD, leaf), catalog.canonicalChoice(CategoryChoice(L1Category.FOOD, leaf)))
            }
            assertEquals("外卖", catalog.defaultL2(L1Category.FOOD))
        } finally { db.close() }
    }

    @Test fun defaultStorageIdentityMustKeepThePublishedSlots() {
        assertEquals(4, CategoryCatalog.builtInStorageIndex(L1Category.FOOD, "外卖", 0))
        assertEquals(2, CategoryCatalog.builtInStorageIndex(L1Category.FOOD, "烟酒茶", 1))
        assertEquals(3, CategoryCatalog.builtInStorageIndex(L1Category.FOOD, "零食水果", 2))
        assertEquals(0, CategoryCatalog.builtInStorageIndex(L1Category.FOOD, "早中晚餐", 3))
    }

    @Test fun restoringDefaultsRemovesObsoleteSlotDuplicatesWithoutChangingAnyBill() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val root = rows().first()
            db.categoryDao().upsert(root)
            listOf("外卖", "烟酒茶", "零食水果", "早中晚餐").forEachIndexed { index, leaf ->
                db.categoryDao().upsert(ManagedCategoryEntity(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, index),
                    2, root.key, L1Category.FOOD, leaf, index, builtIn = true))
                db.expenseDao().insert(expense(leaf, index))
            }
            val before = db.expenseDao().listAll().associateBy { it.id }
            val repo = CategoryRepositoryImpl(db.categoryDao())
            repo.ensureSeeded(); repo.ensureSeeded()
            assertEquals(4, repo.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }.l2Options.size)
            repo.restoreDefaults()
            assertEquals(listOf("外卖", "烟酒茶", "零食水果", "早中晚餐"),
                repo.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }.l2Options.map { it.name })
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
        } finally { db.close() }
    }

    @Test fun seedingCannotRewriteSavedCustomCategoryThatSharesARetiredLabel() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val legacy = rows().map { if (it.key == ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4)) it.copy(name = "外卖聚餐") else it }
            db.categoryDao().upsertAll(legacy)
            db.categoryDao().upsert(ManagedCategoryEntity("custom-food", 2, ManagedCategoryEntity.l1Key(L1Category.FOOD),
                L1Category.FOOD, "外卖聚餐", 10))
            val id = db.expenseDao().insert(expense("外卖聚餐", 0))
            val before = db.expenseDao().findById(id)
            CategoryRepositoryImpl(db.categoryDao()).ensureSeeded()
            assertEquals(before, db.expenseDao().findById(id))
        } finally { db.close() }
    }

    @Test fun restoringDirectoryDefaultsCannotRecategorizeExistingBills() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            db.categoryDao().upsertAll(rows())
            published.filterNot { it == "正餐" }.forEachIndexed { i, l2 -> db.expenseDao().insert(expense(l2, i)) }
            val before = db.expenseDao().listAll().associateBy { it.id }
            CategoryRepositoryImpl(db.categoryDao()).restoreDefaults()
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
        } finally { db.close() }
    }
}
