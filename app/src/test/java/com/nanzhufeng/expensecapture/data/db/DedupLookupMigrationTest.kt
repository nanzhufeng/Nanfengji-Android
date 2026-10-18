package com.nanzhufeng.expensecapture.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class DedupLookupMigrationTest {
    @Test fun lookupUpgradeIsAdditiveAndPermitsLegacyDuplicates() {
        val statements = mutableListOf<String>()
        val database = Proxy.newProxyInstance(SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)) { _, method, args ->
            if (method.name == "execSQL") statements += args!![0] as String
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase
        AppDatabase.MIGRATION_32_33.migrate(database)
        assertTrue(statements.isNotEmpty())
        assertTrue(statements.all { it.trim().uppercase().startsWith("CREATE INDEX ") })
        assertTrue(statements.none { it.contains("UNIQUE", ignoreCase = true) })
        assertTrue(statements.any { it.contains("dedupGroupId") })
    }

    @Test fun registeredUpgradePathRemainsContinuousThroughTheLookupIndex() {
        val path = AppDatabase.MIGRATIONS
        assertEquals(1, path.first().startVersion)
        path.asList().zipWithNext().forEach { (previous, next) -> assertEquals(previous.endVersion, next.startVersion) }
        assertEquals(33, path.last().endVersion)
    }
}
