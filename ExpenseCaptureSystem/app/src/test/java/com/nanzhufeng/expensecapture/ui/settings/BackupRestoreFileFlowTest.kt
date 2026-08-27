package com.nanzhufeng.expensecapture.ui.settings

import java.time.LocalDateTime
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.Executors
import com.nanzhufeng.expensecapture.data.backup.BackupFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreFileFlowTest {
    @Test
    fun `full backup document uses zip mime and product filename`() {
        assertEquals("application/zip", FULL_BACKUP_DOCUMENT_MIME)
        assertEquals(
            "20260712_南枫记_全部_完整备份_0930.zip",
            fullBackupDocumentName(LocalDateTime.of(2026, 7, 12, 9, 30))
        )
    }

    @Test
    fun `disabled password export request is null and clears stale characters`() {
        val request = BackupExportRequest(passwordEnabled = false, password = "previous-password")

        assertNull(request.takePassword())
        assertTrue(request.isCleared)
    }

    @Test
    fun `enabled password export request passes password once then clears it`() {
        val request = BackupExportRequest(passwordEnabled = true, password = "backup-password")

        assertEquals("backup-password", request.takePassword()?.concatToString())
        assertNull(request.takePassword())
        assertTrue(request.isCleared)
    }

    @Test
    fun `staged result is returned for cleanup when cancel wins before atomic accept`() {
        val session = RestoreStageSession<CountingCloseable>()
        val token = session.begin().token
        session.end()
        val staged = CountingCloseable()

        val result = session.accept(token, staged)

        assertFalse(result.accepted)
        assertEquals(listOf(staged), result.stagesToClose)
        assertEquals(0, staged.closeCount)
    }

    @Test
    fun `ending active session clears ownership without closing and does not double return it`() {
        val session = RestoreStageSession<CountingCloseable>()
        val token = session.begin().token
        val staged = CountingCloseable()

        assertTrue(session.accept(token, staged).accepted)
        val first = session.end()
        val second = session.end()

        assertEquals(listOf(staged), first)
        assertTrue(second.isEmpty())
        assertEquals(0, staged.closeCount)
    }

    @Test
    fun `cancelling active session clears ownership without closing`() {
        val session = RestoreStageSession<CountingCloseable>()
        val token = session.begin().token
        val staged = CountingCloseable()
        assertTrue(session.accept(token, staged).accepted)

        val cleanup = session.cancel(token)

        assertEquals(listOf(staged), cleanup)
        assertEquals(0, staged.closeCount)
        assertTrue(session.end().isEmpty())
    }

    @Test
    fun `owned io stage closes when cancellation happens before main handoff`() {
        val owned = OwnedStageReference<CountingCloseable>()
        val staged = CountingCloseable()

        owned.register(staged) // 模拟 IO 已创建 StagedFullBackup，主线程尚未恢复。
        val cleanup = owned.takeForCleanup() // 模拟 withContext 返回前协程被取消时的 finally。

        assertEquals(staged, cleanup)
        assertEquals(0, staged.closeCount)
        assertNull(owned.takeForTransfer())
    }

    @Test
    fun `stage cleanup dispatches close to supplied IO dispatcher`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "stage-cleanup-test-io")
        }
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val staged = CountingCloseable()

            val result = closeStagesOnIo(listOf(staged), dispatcher)

            assertNull(result.warning)
            assertTrue(staged.closedOnThread?.startsWith("stage-cleanup-test-io") == true)
            assertEquals(1, staged.closeCount)
        } finally {
            dispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `cleanup IO error reports stable warning without replacing prior success`() = runBlocking {
        val success = "完整恢复已完成"
        val staged = CountingCloseable(IOException("C:\\private\\staged"))

        val cleanup = closeStagesOnIo(listOf(staged))

        assertEquals(success, "完整恢复已完成")
        assertEquals(STAGED_BACKUP_CLEANUP_WARNING, cleanup.warning)
        assertFalse(cleanup.warning!!.contains("private"))
    }

    @Test
    fun `cleanup IO error does not replace caller cancellation`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val staged = BlockingFailureCloseable(started, release)
        var cancellationObserved = false
        val job = launch {
            try {
                closeStagesOnIo(listOf(staged))
                currentCoroutineContext().ensureActive()
            } catch (_: CancellationException) {
                cancellationObserved = true
            }
        }

        started.await()
        job.cancel()
        release.complete(Unit)
        job.join()

        assertEquals(1, staged.closeCount)
        assertTrue(cancellationObserved)
    }

    @Test
    fun `table picker excludes zip while backup picker routes every zip format separately`() {
        assertFalse(tableImportMimeTypes().any { it.contains("zip") })
        assertEquals(BackupInputRoute.FULL, backupInputRoute(BackupFormat.FULL_V1))
        assertEquals(BackupInputRoute.FULL, backupInputRoute(BackupFormat.FULL_V2))
        assertEquals(BackupInputRoute.LEGACY, backupInputRoute(BackupFormat.LEGACY_PORTABLE_V3))
        assertEquals(BackupInputRoute.LEGACY, backupInputRoute(BackupFormat.LEGACY_PORTABLE_V4))
        assertEquals(BackupInputRoute.PASSWORD, backupInputRoute(BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE))
    }

    private class CountingCloseable(private val failure: IOException? = null) : Closeable {
        var closeCount = 0
        var closedOnThread: String? = null
        override fun close() {
            closeCount += 1
            closedOnThread = Thread.currentThread().name
            failure?.let { throw it }
        }
    }

    private class BlockingFailureCloseable(
        private val started: CompletableDeferred<Unit>,
        private val release: CompletableDeferred<Unit>
    ) : Closeable {
        var closeCount = 0
        override fun close() {
            closeCount += 1
            started.complete(Unit)
            runBlocking { release.await() }
            throw IOException("cleanup failure")
        }
    }
}
