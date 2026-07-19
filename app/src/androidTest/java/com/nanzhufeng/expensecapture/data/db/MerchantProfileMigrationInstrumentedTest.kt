package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MerchantProfileMigrationInstrumentedTest {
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
    fun migrationFrom8PassesRoomSchemaValidationAndPreservesExistingProfile() = runBlocking {
        createCompleteVersion8Database()
        assertTrue(AppDatabase.MIGRATIONS.any {
            it.startVersion == 8 && it.endVersion == 9
        })
        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()

        try {
            val profile = migrated.merchantLearningDao().profileForMerchant("legacy-merchant")
            assertEquals("旧商户", profile?.merchant)
            assertEquals("FOOD", profile?.preferredCategory?.name)
            assertEquals(1_234L, profile?.lastUpdated)
            assertEquals(7, profile?.totalCorrections)
            assertEquals(0, profile?.consistentCorrections)
        } finally {
            migrated.close()
        }
    }

    private fun createCompleteVersion8Database() {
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
                    currencyCode TEXT NOT NULL,
                    accountName TEXT NOT NULL,
                    importEvidence TEXT NOT NULL,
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
                INSERT INTO merchant_profiles (
                    normalizedMerchant, merchant, preferredCategory, lastUpdated, totalCorrections
                ) VALUES ('legacy-merchant', '旧商户', 'FOOD', 1234, 7)
                """.trimIndent()
            )
            database.execSQL("PRAGMA user_version = 8")
        }
    }

    private companion object {
        const val DATABASE_NAME = "merchant-profile-migration-8-9-test.db"
    }
}
