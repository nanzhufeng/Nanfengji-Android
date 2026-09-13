package com.nanzhufeng.expensecapture.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateLedgerMigrationTest {
    @Test
    fun `migration keeps existing expenses visible and indexes default visibility`() {
        val sql = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") sql += args!![0] as String
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_24_25.migrate(database)

        assertEquals(28, AppDatabase.MIGRATIONS.last().endVersion)
        assertTrue(sql.any { it.contains("hiddenFromDefaultViews INTEGER NOT NULL DEFAULT 0") })
        assertTrue(sql.any { it.contains("index_expenses_hiddenFromDefaultViews_timestamp_id") })
    }

    @Test
    fun `migration creates durable correction events memories jobs and decision provenance`() {
        val sql = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") sql += args!![0] as String
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_25_26.migrate(database)

        assertEquals(28, AppDatabase.MIGRATIONS.last().endVersion)
        val joined = sql.joinToString("\n")
        assertTrue(joined.contains("decisionSource TEXT NOT NULL DEFAULT 'AUTOMATIC'"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS correction_learning_events"))
        assertTrue(joined.contains("index_correction_learning_events_expenseId_revision"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS personal_category_memories"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS learning_jobs"))
        assertTrue(joined.contains("personal_category_rules ADD COLUMN status"))
        assertTrue(joined.contains("personal_category_rules ADD COLUMN overriddenCount"))
    }

    @Test
    fun `migration preserves a durable recovery snapshot when learning must be retried`() {
        val sql = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") sql += args!![0] as String
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_26_27.migrate(database)

        assertTrue(sql.any { it.contains("correctionLearningPending INTEGER NOT NULL DEFAULT 0") })
        assertTrue(sql.any { it.contains("correctionLearningOriginalL1 TEXT") })
        assertTrue(sql.any { it.contains("correctionLearningOriginalL2 TEXT NOT NULL DEFAULT ''") })
        assertTrue(sql.any { it.contains("correctionLearningOriginalSource TEXT") })
    }

    @Test
    fun `migration creates privacy bounded screenshot pipeline audit table`() {
        val sql = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") sql += args!![0] as String
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_27_28.migrate(database)

        val joined = sql.joinToString("\n")
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS screenshot_pipeline_stage"))
        assertTrue(joined.contains("mediaStoreId INTEGER NOT NULL"))
        assertTrue(joined.contains("capturedAtClockSource TEXT NOT NULL"))
        assertTrue(joined.contains("index_screenshot_pipeline_stage_mediaStoreId_wallClockMillis"))
        assertTrue(joined.contains("index_screenshot_pipeline_stage_stage_wallClockMillis"))
    }
}
