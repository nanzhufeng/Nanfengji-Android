package com.nanzhufeng.expensecapture.data.db

import android.app.Application
import androidx.room.Room
import com.nanzhufeng.expensecapture.domain.model.*
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class EventTypeLearningMigrationTest {
    @Test fun upgradePreservesExistingLedgerAndDoesNotInventPastTypeCorrections() = runTest { verifyUpgrade(28) }
    @Test fun upgradeFrom29PreservesExistingTypeLearning() = runTest { verifyUpgrade(29) }
    private suspend fun verifyUpgrade(fromVersion: Int) {
        val context = RuntimeEnvironment.getApplication()
        val name = "type-learning-${java.util.UUID.randomUUID()}.db"
        var database: AppDatabase? = null
        try {
            database = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()
            val id = database.expenseDao().insert(ExpenseEntity(amount = 32.5, merchant = "历史商户",
                normalizedMerchant = "历史商户", rawText = "历史记录", l1Category = L1Category.SHOPPING,
                l2Category = "日用百货", region = Region.CN, timestamp = 1000, source = SourceType.IMAGE,
                confidence = .9, eventType = EventType.TRANSFER, includedInSpending = false, dedupGroupId = "migration"))
            if (fromVersion == 29) database.correctionLearningDao().insertEvent(CorrectionLearningEventEntity(
                expenseId = id, revision = 1, sourceType = SourceType.IMAGE, originalL1 = L1Category.SHOPPING,
                originalL2 = "日用百货", correctedL1 = L1Category.SHOPPING, correctedL2 = "日用百货",
                decisionSource = "AUTOMATIC", normalizedMerchant = "历史商户", safeProductSemantic = "历史退款",
                evidenceState = "MISSING", consentAtCreation = false, localApplied = true, status = "BLOCKED_LEARNING_OFF",
                createdAt = 1, updatedAt = 1, originalEventType = EventType.EXPENSE, correctedEventType = EventType.REFUND))
            database.close(); database = null
            // 构造具有相同旧数据的 v28 数据库，再由正式迁移和 Room schema validator 升级。
            context.openOrCreateDatabase(name, 0, null).use { old ->
                val removed = mapOf(
                    "correction_learning_events" to setOf("originalEventType", "correctedEventType", "originalSource", "correctedSource", "originalCurrencyCode", "correctedCurrencyCode", "originalRemark", "correctedRemark"),
                    "ledger_learning_corrections" to setOf("originalEventType", "correctedEventType", "originalSource", "correctedSource", "originalCurrencyCode", "correctedCurrencyCode", "originalRemark", "correctedRemark"),
                    "personal_category_rules" to setOf("originalEventType", "correctedEventType", "originalSource", "correctedSource", "originalCurrencyCode", "correctedCurrencyCode", "originalRemark", "correctedRemark"),
                    "expenses" to setOf("correctionLearningOriginalEventType", "correctionLearningOriginalCurrencyCode", "correctionLearningOriginalRemark")
                )
                for ((table, allFields) in removed) {
                    val fields = if (fromVersion == 28) allFields else allFields.filterNot { it.contains("EventType") }.toSet()
                    val createSql = old.rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)).use {
                        check(it.moveToFirst()); it.getString(0)
                    }
                    val indexes = old.rawQuery("SELECT sql FROM sqlite_master WHERE type='index' AND tbl_name=? AND sql IS NOT NULL", arrayOf(table)).use {
                        buildList { while (it.moveToNext()) add(it.getString(0)) }
                    }
                    val columns = old.rawQuery("PRAGMA table_info(`$table`)", null).use {
                        buildList { while (it.moveToNext()) if (it.getString(1) !in fields) add("`${it.getString(1)}`") }
                    }.joinToString(",")
                    val oldSql = fields.fold(createSql) { sql, field -> sql.replace(", `$field` TEXT", "") }
                    check(fields.none { oldSql.contains("`$it`") })
                    old.execSQL("CREATE TABLE migration_fixture_copy AS SELECT $columns FROM `$table`")
                    old.execSQL("DROP TABLE `$table`")
                    old.execSQL(oldSql)
                    old.execSQL("INSERT INTO `$table` ($columns) SELECT $columns FROM migration_fixture_copy")
                    old.execSQL("DROP TABLE migration_fixture_copy")
                    indexes.forEach(old::execSQL)
                }
                old.version = fromVersion
            }
            database = Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries()
                .addMigrations(AppDatabase.MIGRATION_28_29, AppDatabase.MIGRATION_29_30, AppDatabase.MIGRATION_30_31, AppDatabase.MIGRATION_31_32).build()
            val saved = requireNotNull(database.expenseDao().findById(id))
            assertEquals(32.5, saved.amount, 0.0)
            assertEquals("历史商户", saved.merchant)
            assertEquals(EventType.TRANSFER, saved.eventType)
            assertEquals("储蓄转移", LedgerRemarkPolicy.title(saved))
            assertNull(saved.correctionLearningOriginalEventType)
            assertEquals(1, database.expenseDao().countAll())
            val events = database.correctionLearningDao().listAllEvents()
            if (fromVersion == 28) assertTrue(events.isEmpty()) else {
                assertEquals(EventType.REFUND, events.single().correctedEventType)
                assertNull(events.single().originalSource)
                assertNull(events.single().correctedCurrencyCode)
                assertNull(events.single().correctedRemark)
            }
        } finally { database?.close(); context.deleteDatabase(name) }
    }
}
