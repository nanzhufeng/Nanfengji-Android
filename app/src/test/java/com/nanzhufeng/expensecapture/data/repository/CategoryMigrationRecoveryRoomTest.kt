package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.screenshot.categoryRecoveryIdentity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.*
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
class CategoryMigrationRecoveryRoomTest {
    private fun row(i: Int) = ExpenseEntity(amount = 12.34 + i, merchant = "fixture-$i", normalizedMerchant = "fixture-$i",
        rawText = "原始-$i", l1Category = L1Category.FOOD, l2Category = "零食水果", region = Region.CN,
        timestamp = 1000L + i, source = SourceType.CSV, confidence = 1.0, userCorrected = true,
        eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "fixture-$i", createdAt = 900, updatedAt = 950)
    private fun patch(row: ExpenseEntity) = CategoryMigrationRecoveryPatch(row.id, CategoryChoice(row.l1Category, row.l2Category),
        CategoryChoice(L1Category.FOOD, "外卖"), row.updatedAt, row.categoryRecoveryIdentity())
    private fun service(db: AppDatabase): LedgerMutationService = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
        object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
        { DetachedEvidenceLinks(0, 0) }, object : ExpenseRateSnapshotPreparer {
            override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity = error("Category repair must not recalculate rates")
        }, categoryRecoveryUndoLog = com.nanzhufeng.expensecapture.data.recovery.CategoryRecoveryUndoLog(
            RuntimeEnvironment.getApplication().cacheDir.resolve("category-undo-${java.util.UUID.randomUUID()}")))

    @Test fun savedCustomAliasNameSurvivesAutomaticWriteAndPortableRoundTrips() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val catalog = CategoryRuntimeCatalog.from(listOf(
                CategoryRuntimeOption("tea", CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("饮料")),
                CategoryRuntimeOption("custom", CategoryChoice(L1Category.FOOD, "饮料")),
                CategoryRuntimeOption("delivery", CategoryChoice(L1Category.FOOD, "外卖"), setOf("外卖聚餐"))))
            val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
                { DetachedEvidenceLinks(0, 0) }, object : ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity = entity
                }, categoryCatalogProvider = { catalog })
            val event = ParsedExpenseEvent(10.0, "fixture", "fixture", "保存事实", L1Category.FOOD, "饮料", Region.CN,
                1000, SourceType.IMAGE, EventType.EXPENSE, 1.0, manuallyConfirmed = true)
            val result = mutations.recordAutomaticEvent(event, AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertTrue(result is LedgerMutationResult.Created)
            assertEquals("饮料", db.expenseDao().listAll().single().l2Category)
            val saved = row(0).copy(l2Category = "饮料")
            val csvRows = com.nanzhufeng.expensecapture.data.importexport.CsvImporter.parse(
                com.nanzhufeng.expensecapture.data.importexport.CsvExporter.export(listOf(saved)))
            assertEquals("饮料", csvRows.single().l2Category)
            val readableXlsx = com.nanzhufeng.expensecapture.data.importexport.XlsxExporter.export(listOf(saved))
            java.util.zip.ZipInputStream(readableXlsx.inputStream()).use { zip ->
                var found = false
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name.startsWith("xl/worksheets/")) {
                        val xml = zip.readBytes().toString(Charsets.UTF_8)
                        found = found || xml.contains(">饮料<")
                    }
                }
                assertTrue(found)
            }
            mutations.importReviewedRows(csvRows.map { it.copy(dedupGroupId = "portable-custom") })
            assertEquals("饮料", db.expenseDao().listAll().first { it.dedupGroupId == "portable-custom" }.l2Category)
            mutations.importReviewedRows(csvRows.map { it.copy(l2Category = "外卖聚餐", dedupGroupId = "portable-retired") })
            assertEquals("外卖", db.expenseDao().listAll().first { it.dedupGroupId == "portable-retired" }.l2Category)
        } finally { db.close() }
    }

    @Test fun verifiedRecoveryOnlyChangesSpecifiedCategoriesAndCanBeUndone() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val id = db.expenseDao().insert(row(0)); db.expenseDao().insert(row(1))
            val before = db.expenseDao().listAll().associateBy { it.id }; val original = before.getValue(id)
            val service = service(db); val request = CategoryMigrationRecoveryBatch("fixture-a", listOf(patch(original)))
            assertEquals(CategoryMigrationRecoveryResult.Applied(1, 0), service.repairCategoryMigration(request))
            val after = db.expenseDao().listAll().associateBy { it.id }
            assertEquals(original.copy(l2Category = "外卖"), after[id]); assertEquals(before.filterKeys { it != id }, after.filterKeys { it != id })
            assertEquals(CategoryMigrationRecoveryResult.Applied(0, 1), service.repairCategoryMigration(request))
            assertEquals(CategoryMigrationRecoveryResult.Applied(1, 0), service.undoCategoryMigrationRepair("fixture-a"))
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
        } finally { db.close() }
    }

    @Test fun aNewUserEditRejectsTheWholeRepairBatch() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val ids = listOf(db.expenseDao().insert(row(0)), db.expenseDao().insert(row(1)))
            val original = ids.map { db.expenseDao().findById(it)!! }
            db.expenseDao().update(original[1].copy(l2Category = "烟酒茶", updatedAt = 960))
            val before = db.expenseDao().listAll().associateBy { it.id }
            assertTrue(service(db).repairCategoryMigration(CategoryMigrationRecoveryBatch("fixture-b", original.map(::patch))) is CategoryMigrationRecoveryResult.Rejected)
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
        } finally { db.close() }
    }

    @Test fun databaseFailureRollsBackEveryCategoryAndUndoDoesNotTouchOtherRecords() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            listOf(0, 1).forEach { db.expenseDao().insert(row(it)) }
            val before = db.expenseDao().listAll().associateBy { it.id }; val failId = before.keys.max()
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_repair BEFORE UPDATE OF l2Category ON expenses WHEN NEW.id = $failId BEGIN SELECT RAISE(ABORT, 'fixture'); END")
            val service = service(db)
            assertTrue(service.repairCategoryMigration(CategoryMigrationRecoveryBatch("fixture-c", before.values.map(::patch))) is CategoryMigrationRecoveryResult.Rejected)
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
            assertEquals(CategoryMigrationRecoveryResult.Applied(0, 2), service.undoCategoryMigrationRepair("fixture-c"))
            assertEquals(before, db.expenseDao().listAll().associateBy { it.id })
        } finally { db.close() }
    }
}
