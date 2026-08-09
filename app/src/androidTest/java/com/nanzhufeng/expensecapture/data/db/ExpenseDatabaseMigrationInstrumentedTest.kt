package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.domain.model.Region
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseMigrationInstrumentedTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun migrationFrom7AddsPortableLedgerFieldsWithoutDroppingRows() {
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_7_8))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_17_18))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_18_19))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_19_20))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_20_21))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_21_22))
        assertTrue(AppDatabase.MIGRATIONS.contains(AppDatabase.MIGRATION_22_23))
        val migrated = openVersion7DatabaseWithOneExpense(region = Region.HK)

        try {
            migrated.openHelper.writableDatabase.query(
                "SELECT dedupGroupId, currencyCode, accountName, importEvidence, userRemark " +
                    "FROM expenses WHERE dedupGroupId = 'legacy-row'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-row", cursor.getString(0))
                assertEquals("HKD", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals("", cursor.getString(3))
                assertTrue(cursor.isNull(4))
            }
            migrated.openHelper.writableDatabase.query(
                "SELECT cnyRate, rateReferenceEpochDay, rateSource, rateStatus FROM expenses " +
                    "WHERE dedupGroupId = 'legacy-row'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertEquals("PENDING", cursor.getString(3))
            }
            migrated.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'daily_exchange_rates'"
            ).use { cursor -> assertTrue(cursor.moveToFirst()) }
            assertEquals(LEDGER_READ_INDEXES, migrated.readExpenseIndexNames())
            assertEquals(CAPTURE_REVIEW_INDEXES, migrated.readCaptureReviewIndexNames())
        } finally {
            migrated.close()
        }
    }

    @Test
    fun migrationFrom18AddsOnlyLedgerReadIndexesAndKeepsRows() {
        val current = openVersion7DatabaseWithOneExpense(region = Region.CN)
        try {
            // Room opens lazily. Force the 7 -> current migration before this fixture
            // deliberately rewinds only the schema version/index state to version 18.
            current.openHelper.writableDatabase
        } finally {
            current.close()
        }
        downgradeCurrentSchemaTo18WithoutLedgerReadIndexes()

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()
        try {
            runBlocking {
                assertEquals(1, migrated.expenseDao().countAll())
                val expense = migrated.expenseDao().findById(1L)
                assertEquals("legacy-row", expense?.dedupGroupId)
                assertEquals(1.0, expense?.cnyRate ?: 0.0, 0.0)
                assertEquals(RateSource.CNY_SELF, expense?.rateSource)
                assertEquals(RateStatus.RESOLVED, expense?.rateStatus)
            }
            assertEquals(LEDGER_READ_INDEXES, migrated.readExpenseIndexNames())
        } finally {
            migrated.close()
        }
    }

    private fun openVersion7DatabaseWithOneExpense(region: Region): AppDatabase {
        createVersion7Database(region)

        return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()
    }

    private fun createVersion7Database(region: Region) {
        val databaseFile = context.getDatabasePath(DATABASE_NAME)
        databaseFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { database ->
            database.execSQL(
                """
                CREATE TABLE expenses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    amount REAL NOT NULL,
                    refundAmount REAL NOT NULL,
                    refundNote TEXT NOT NULL,
                    refundUpdatedAt INTEGER,
                    merchant TEXT NOT NULL,
                    normalizedMerchant TEXT NOT NULL,
                    rawText TEXT NOT NULL,
                    l1Category TEXT NOT NULL,
                    l2Category TEXT NOT NULL,
                    region TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    source TEXT NOT NULL,
                    confidence REAL NOT NULL,
                    userCorrected INTEGER NOT NULL,
                    eventType TEXT NOT NULL,
                    includedInSpending INTEGER NOT NULL,
                    dedupGroupId TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            database.execSQL(
                """
                CREATE TABLE notification_evidence (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    packageName TEXT NOT NULL,
                    appName TEXT NOT NULL,
                    title TEXT NOT NULL,
                    text TEXT NOT NULL,
                    rawText TEXT NOT NULL,
                    parsedAmount REAL,
                    parsedMerchant TEXT,
                    detectedSourceType TEXT NOT NULL,
                    eventType TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    linkedExpenseId INTEGER,
                    dedupGroupId TEXT,
                    confidence REAL NOT NULL
                )
                """.trimIndent()
            )
            database.execSQL(
                """
                CREATE TABLE merchant_profiles (
                    normalizedMerchant TEXT NOT NULL PRIMARY KEY,
                    merchant TEXT NOT NULL,
                    preferredCategory TEXT NOT NULL,
                    lastUpdated INTEGER NOT NULL,
                    totalCorrections INTEGER NOT NULL
                )
                """.trimIndent()
            )
            database.execSQL(
                """
                CREATE TABLE merchant_category_weights (
                    normalizedMerchant TEXT NOT NULL,
                    l1Category TEXT NOT NULL,
                    weight REAL NOT NULL,
                    lastUpdated INTEGER NOT NULL,
                    PRIMARY KEY(normalizedMerchant, l1Category)
                )
                """.trimIndent()
            )
            database.execSQL(
                """
                CREATE TABLE managed_categories (
                    `key` TEXT NOT NULL PRIMARY KEY,
                    level INTEGER NOT NULL,
                    parentKey TEXT NOT NULL,
                    l1Category TEXT NOT NULL,
                    name TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    enabled INTEGER NOT NULL,
                    builtIn INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            database.execSQL(
                "CREATE INDEX index_managed_categories_parentKey ON managed_categories(parentKey)"
            )
            database.execSQL(
                "CREATE INDEX index_managed_categories_l1Category ON managed_categories(l1Category)"
            )
            database.execSQL(
                """
                INSERT INTO expenses (
                    id, amount, refundAmount, refundNote, refundUpdatedAt, merchant,
                    normalizedMerchant, rawText, l1Category, l2Category, region, timestamp,
                    source, confidence, userCorrected, eventType, includedInSpending,
                    dedupGroupId, createdAt, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    1L, 88.0, 0.0, "", null, "legacy merchant", "legacy merchant",
                    "legacy raw text", "FOOD", "", region.name, 1_234L, "MANUAL", 1.0,
                    0L, "EXPENSE", 1L, "legacy-row", 1_234L, 1_234L
                )
            )
            database.execSQL("PRAGMA user_version = 7")
        }
    }

    private fun downgradeCurrentSchemaTo18WithoutLedgerReadIndexes() {
        SQLiteDatabase.openDatabase(
            context.getDatabasePath(DATABASE_NAME).absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        ).use { database ->
            LEDGER_READ_INDEXES.forEach { index -> database.execSQL("DROP INDEX IF EXISTS `$index`") }
            database.execSQL("DROP TABLE IF EXISTS capture_review_cases")
            database.execSQL("DROP TABLE IF EXISTS daily_exchange_rates")
            listOf("cnyRate", "rateReferenceEpochDay", "rateSource", "rateStatus").forEach { column ->
                database.execSQL("ALTER TABLE expenses DROP COLUMN `$column`")
            }
            database.execSQL("PRAGMA user_version = 18")
        }
    }

    private fun AppDatabase.readExpenseIndexNames(): Set<String> {
        val names = mutableSetOf<String>()
        openHelper.readableDatabase.query("PRAGMA index_list(`expenses`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) names += cursor.getString(nameIndex)
        }
        return names.intersect(LEDGER_READ_INDEXES)
    }

    private fun AppDatabase.readCaptureReviewIndexNames(): Set<String> {
        val names = mutableSetOf<String>()
        openHelper.readableDatabase.query("PRAGMA index_list(`capture_review_cases`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) names += cursor.getString(nameIndex)
        }
        return names.intersect(CAPTURE_REVIEW_INDEXES)
    }

    private companion object {
        const val DATABASE_NAME = "expense-migration-7-8-test.db"
        val LEDGER_READ_INDEXES = setOf(
            "index_expenses_timestamp_id",
            "index_expenses_source_timestamp_id",
            "index_expenses_l1Category_timestamp_id",
            "index_expenses_eventType_includedInSpending_timestamp_id"
        )
        val CAPTURE_REVIEW_INDEXES = setOf(
            "index_capture_review_cases_sourceKind_sourceEvidenceId",
            "index_capture_review_cases_state_createdAt"
        )
    }
}
