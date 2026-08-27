package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengCloudBackendContractTest {
    private val migration = File(
        "../supabase/migrations/202608090001_nanfeng_cloud_foundation.sql"
    ).readText()

    @Test
    fun cloudTablesKeepOwnerOnlyRlsAndAnonymousAccessRevoked() {
        listOf("nanfeng_account_keys", "nanfeng_sync_documents").forEach { table ->
            assertTrue(migration.contains("alter table public.$table enable row level security"))
            assertTrue(migration.contains("revoke all on public.$table from anon"))
        }
        assertTrue(migration.contains("using ((select auth.uid()) = user_id)"))
        assertTrue(migration.contains("with check ((select auth.uid()) = user_id)"))
        assertFalse("客户端不得获得通用写权限", migration.contains("grant insert, update on public.nanfeng_sync_documents"))
    }

    @Test
    fun documentWritesStayInsideAtomicRevisionCheckedRpc() {
        assertTrue(migration.contains("security definer"))
        assertTrue(migration.contains("set search_path = public"))
        assertTrue(migration.contains("v_user_id uuid := auth.uid()"))
        assertTrue(migration.contains("pg_advisory_xact_lock"))
        assertTrue(migration.contains("v_current_revision <> p_expected_revision"))
        assertTrue(migration.contains("to authenticated"))
        assertTrue(migration.contains("from public, anon"))
    }

    @Test
    fun migrationNeverContainsPrivilegedClientCredentials() {
        assertFalse(Regex("(?i)service_role\\s*[:=]").containsMatchIn(migration))
        assertFalse(Regex("eyJ[A-Za-z0-9_-]{20,}").containsMatchIn(migration))
    }
}
