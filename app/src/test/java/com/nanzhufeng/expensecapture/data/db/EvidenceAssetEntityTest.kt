package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.sqlite.db.SupportSQLiteDatabase
import java.lang.reflect.Proxy

class EvidenceAssetEntityTest {
    @Test
    fun `restored asset never reuses an old MediaStore identity`() {
        val asset = EvidenceAssetEntity(
            assetId = "asset-1",
            sha256 = "a".repeat(64),
            relativePath = "originals/${"a".repeat(64)}.png",
            mimeType = "image/png",
            extension = "png",
            byteSize = 42,
            width = 1080,
            height = 2400,
            source = EvidenceAssetSource.BACKUP_RESTORE,
            status = EvidenceAssetStatus.AVAILABLE,
            createdAt = 1,
            updatedAt = 1
        )

        assertEquals(EvidenceAssetSource.BACKUP_RESTORE, asset.source)
        assertFalse(asset.relativePath.contains("content://"))
    }

    @Test
    fun `manual and restored screenshot evidence need no MediaStore identity`() {
        val sources = listOf(
            EvidenceAssetSource.MANUAL_IMPORT,
            EvidenceAssetSource.BACKUP_RESTORE
        )

        sources.forEach { source ->
            val evidence = ScreenshotEvidenceEntity(
                mediaStoreId = null,
                contentUri = "",
                capturedAt = 1,
                observedAt = 1,
                rawText = "",
                decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                decisionReason = "",
                sourceKind = source
            )

            assertNull(evidence.mediaStoreId)
            assertEquals(source, evidence.sourceKind)
        }
    }

    @Test
    fun `missing originals keep unknown hashes as null`() {
        val missing = EvidenceAssetEntity(
            assetId = "missing-1",
            sha256 = null,
            relativePath = "",
            mimeType = "",
            extension = "",
            byteSize = 0,
            width = 0,
            height = 0,
            source = EvidenceAssetSource.AUTO_SCREENSHOT,
            status = EvidenceAssetStatus.ORIGINAL_MISSING,
            statusReason = "旧 URI 已失效",
            createdAt = 1,
            updatedAt = 2
        )

        assertNull(missing.sha256)
        assertFalse(missing.statusReason.startsWith("missing:"))
    }

    @Test
    fun `available assets require lowercase 64 character sha256`() {
        listOf<String?>(null, "a".repeat(63), "A".repeat(64), "g".repeat(64)).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) {
                asset(EvidenceAssetStatus.AVAILABLE, invalid)
            }
        }
        assertEquals("a".repeat(64), asset(EvidenceAssetStatus.AVAILABLE, "a".repeat(64)).sha256)
    }

    @Test
    fun `original missing requires null hash while terminal states may retain or omit it`() {
        assertThrows(IllegalArgumentException::class.java) {
            asset(EvidenceAssetStatus.ORIGINAL_MISSING, "a".repeat(64))
        }
        assertNull(asset(EvidenceAssetStatus.ORIGINAL_MISSING, null).sha256)
        listOf(EvidenceAssetStatus.USER_CLEARED, EvidenceAssetStatus.WRITE_FAILED).forEach { status ->
            assertNull(asset(status, null).sha256)
            assertEquals("a".repeat(64), asset(status, "a".repeat(64)).sha256)
        }
    }

    @Test
    fun `database v15 migration rebuilds nullable evidence schemas without dropping fields`() {
        assertEquals(14, AppDatabase.MIGRATION_14_15.startVersion)
        assertEquals(15, AppDatabase.MIGRATION_14_15.endVersion)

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

        AppDatabase.MIGRATION_14_15.migrate(database)
        val joined = sql.joinToString("\n").replace(Regex("\\s+"), " ")
        assertTrue(joined.contains("sha256 TEXT,"))
        assertTrue(joined.contains("mediaStoreId INTEGER,"))
        assertTrue(joined.contains("INSERT INTO evidence_assets_new"))
        assertTrue(joined.contains("assetId, sha256, relativePath, mimeType, extension, byteSize, width, height, source, status, statusReason, createdAt, updatedAt"))
        assertTrue(joined.contains("INSERT INTO screenshot_evidence_new"))
        assertTrue(joined.contains("rawText, parsedAmount, parsedMerchant, linkedExpenseId, decision, decisionReason, assetId, sourceKind"))
        assertTrue(joined.contains("CREATE UNIQUE INDEX IF NOT EXISTS index_evidence_assets_sha256"))
        assertTrue(joined.contains("CREATE UNIQUE INDEX IF NOT EXISTS index_screenshot_evidence_mediaStoreId"))
    }

    @Test
    fun `database v16 migration preserves legacy screenshot evidence and adds analysis summary`() {
        assertEquals(27, AppDatabase.MIGRATIONS.last().endVersion)
        assertEquals(15, AppDatabase.MIGRATION_15_16.startVersion)
        assertEquals(16, AppDatabase.MIGRATION_15_16.endVersion)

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

        AppDatabase.MIGRATION_15_16.migrate(database)

        assertEquals(
            "ALTER TABLE screenshot_evidence ADD COLUMN analysisSummary TEXT NOT NULL DEFAULT ''",
            sql.single()
        )
    }

    @Test
    fun `database v17 migration renames legacy AI membership everywhere`() {
        assertEquals(27, AppDatabase.MIGRATIONS.last().endVersion)

        val migration = AppDatabase.MIGRATIONS.singleOrNull {
            it.startVersion == 16 && it.endVersion == 17
        }
        assertNotNull(migration)
        if (migration == null) return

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

        migration.migrate(database)

        val joined = sql.joinToString("\n").replace(Regex("\\s+"), " ")
        assertTrue(joined.contains("UPDATE expenses SET l2Category = 'AI'"))
        assertTrue(joined.contains("UPDATE subscription_plans SET l2Category = 'AI'"))
        assertTrue(joined.contains("UPDATE managed_categories SET name = 'AI'"))
        assertTrue(joined.contains("l2Category = 'AI 工具会员'"))
        assertTrue(joined.contains("name = 'AI 工具会员'"))
    }

    @Test
    fun `database v18 migration adds nullable user remark without rewriting rows`() {
        assertEquals(17, AppDatabase.MIGRATION_17_18.startVersion)
        assertEquals(18, AppDatabase.MIGRATION_17_18.endVersion)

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

        AppDatabase.MIGRATION_17_18.migrate(database)

        assertEquals(listOf("ALTER TABLE expenses ADD COLUMN userRemark TEXT"), sql)
    }

    private fun asset(status: EvidenceAssetStatus, hash: String?) = EvidenceAssetEntity(
        assetId = "asset-${status.name}-${hash ?: "none"}",
        sha256 = hash,
        relativePath = hash?.let { "originals/$it.png" }.orEmpty(),
        mimeType = hash?.let { "image/png" }.orEmpty(),
        extension = hash?.let { "png" }.orEmpty(),
        byteSize = if (hash == null) 0 else 1,
        width = if (hash == null) 0 else 1,
        height = if (hash == null) 0 else 1,
        source = EvidenceAssetSource.AUTO_SCREENSHOT,
        status = status,
        statusReason = if (status == EvidenceAssetStatus.ORIGINAL_MISSING) "原图缺失" else "",
        createdAt = 1,
        updatedAt = 1
    )
}
