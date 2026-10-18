package com.nanzhufeng.expensecapture.data.maintenance

import java.io.File
import java.nio.file.Files
import java.util.concurrent.CancellationException
import com.nanzhufeng.expensecapture.data.backup.AppBackupFormatTemporaryOperations
import com.nanzhufeng.expensecapture.data.backup.AppBackupTemporaryOperations
import com.nanzhufeng.expensecapture.data.importexport.AppPortableArchiveTemporaryOperations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTemporaryFileStoreTest {
    private val cacheRoot = Files.createTempDirectory("nanfeng-temporary-file-store").toFile()
    private val now = 1_750_000_000_000L

    @After
    fun tearDown() {
        cacheRoot.deleteRecursively()
    }

    @Test
    fun `lease creates a file below owned root and closes it immediately`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })

        val lease = store.createFile(TemporaryPurpose.FULL_BACKUP, "backup-", ".zip")

        assertTrue(lease.file.toPath().startsWith(cacheRoot.resolve("nanfeng-transient").toPath()))
        assertTrue(lease.file.exists())
        assertTrue(lease.close().isFullyClean)
        assertFalse(lease.file.exists())
        assertEquals(0, store.summary().itemCount)
    }

    @Test
    fun `with temporary file removes it when block throws cancellation`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })

        try {
            store.withTemporaryFile(TemporaryPurpose.FULL_RESTORE, "restore-", ".zip") { file ->
                file.writeText("partial")
                throw CancellationException("cancel")
            }
        } catch (_: CancellationException) {
            // Expected: cancellation still runs the owner's finally cleanup.
        }

        assertEquals(0, store.summary().itemCount)
    }

    @Test
    fun `with temporary file returns the actual cleanup outcome`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })

        val outcome = store.withTemporaryFile(TemporaryPurpose.FULL_RESTORE, "result-", ".zip") { file ->
            file.writeText("data")
            "copied"
        }

        assertEquals("copied", outcome.value)
        assertEquals(1, outcome.cleanup.deletedItemCount)
        assertEquals(4L, outcome.cleanup.releasedBytes)
    }

    @Test
    fun `stale cleanup preserves active and recent objects while removing old inactive object`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })
        val active = store.createFile(TemporaryPurpose.FULL_BACKUP, "active-", ".zip")
        val purposeRoot = cacheRoot.resolve("nanfeng-transient").resolve(TemporaryPurpose.FULL_BACKUP.directoryName)
        val stale = File.createTempFile("stale-", ".zip", purposeRoot).apply {
            writeText("stale")
            setLastModified(now - AppTemporaryFileStore.STALE_AFTER_MILLIS - 1)
        }
        val recent = File.createTempFile("recent-", ".zip", purposeRoot).apply {
            writeText("recent")
            setLastModified(now - AppTemporaryFileStore.STALE_AFTER_MILLIS + 1)
        }

        val result = store.cleanupStale(now)

        assertTrue(active.file.exists())
        assertFalse(stale.exists())
        assertTrue(recent.exists())
        assertEquals(1, result.deletedItemCount)
        assertEquals(1, result.skippedActiveItemCount)
        active.close()
    }

    @Test
    fun `cleanup never reaches sibling database evidence or future dated object`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })
        val database = cacheRoot.resolve("expense_capture.db").apply { writeText("ledger") }
        val evidence = cacheRoot.resolve("evidence").apply { mkdirs() }.resolve("original.png").apply { writeText("proof") }
        val purposeRoot = cacheRoot.resolve("nanfeng-transient").resolve(TemporaryPurpose.BACKUP_FORMAT.directoryName).apply { mkdirs() }
        val future = File.createTempFile("future-", ".zip", purposeRoot).apply {
            writeText("future")
            setLastModified(now + 1)
        }

        val result = store.cleanupStale(now)

        assertEquals(0, result.deletedItemCount)
        assertTrue(database.exists())
        assertTrue(evidence.exists())
        assertTrue(future.exists())
    }

    @Test
    fun `manual cleanup removes idle staging files and preserves active work ledger evidence and exports`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })
        val active = store.createFile(TemporaryPurpose.FULL_BACKUP, "active-", ".zip")
        active.file.writeText("active")
        val idle = File.createTempFile("idle-", ".zip", active.file.parentFile).apply { writeText("orphan") }
        val ledger = cacheRoot.resolve("ledger.db").apply { writeText("ledger") }
        val evidence = cacheRoot.resolve("evidence.png").apply { writeText("proof") }
        val exported = cacheRoot.resolve("saved-backup.zip").apply { writeText("exported") }

        val result = store.cleanupIdleNow()

        assertFalse(idle.exists())
        assertTrue(active.file.exists())
        assertEquals(1, result.deletedItemCount)
        assertEquals(6L, result.releasedBytes)
        assertEquals(1, result.skippedActiveItemCount)
        assertEquals("ledger", ledger.readText())
        assertEquals("proof", evidence.readText())
        assertEquals("exported", exported.readText())
        active.close()
    }

    @Test
    fun `close returns structured residual when owned deletion fails`() {
        val store = AppTemporaryFileStore(
            cacheRoot = cacheRoot,
            clock = { now },
            deleteOwnedObject = { false }
        )
        val lease = store.createFile(TemporaryPurpose.PORTABLE_ARCHIVE, "portable-", ".zip")

        val result = lease.close()

        assertFalse(result.isFullyClean)
        assertEquals(1, result.failedItemCount)
        assertEquals(1, result.residualItemCount)
        assertTrue(lease.file.exists())
    }

    @Test
    fun `backup and portable adapters close leases through the same owned store`() {
        val store = AppTemporaryFileStore(cacheRoot, clock = { now })
        val backup = AppBackupTemporaryOperations(store)
        val format = AppBackupFormatTemporaryOperations(store)
        val portable = AppPortableArchiveTemporaryOperations(store)

        val zip = backup.createTempZip("nanfeng-full-backup-")
        val stage = backup.createStageDirectory()
        val formatZip = format.createTempZip()
        val portableZip = portable.createTempZip()

        assertTrue(backup.deleteTempZip(zip))
        assertTrue(backup.deleteStageDirectory(stage))
        assertTrue(format.deleteTempZip(formatZip))
        assertTrue(portable.deleteTempZip(portableZip))
        assertEquals(0, store.summary().itemCount)
    }
}
