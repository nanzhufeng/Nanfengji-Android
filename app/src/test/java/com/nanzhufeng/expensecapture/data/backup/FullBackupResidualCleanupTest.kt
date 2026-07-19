package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FullBackupResidualCleanupTest {

    @Test
    fun `cleared asset recovery residue is not resolved or included as backup original`() = runTest {
        val residual = Files.createTempFile("evidence-recovery", ".recovery.partial").toFile().apply {
            writeBytes("residual-only".encodeToByteArray())
        }
        val asset = EvidenceAssetEntity(
            assetId = "cleared",
            sha256 = "a".repeat(64),
            relativePath = "originals/${"a".repeat(64)}.png",
            mimeType = "image/png",
            extension = "png",
            byteSize = 13L,
            width = 1,
            height = 1,
            source = EvidenceAssetSource.MANUAL_IMPORT,
            status = EvidenceAssetStatus.USER_CLEARED,
            statusReason = "用户主动清理",
            createdAt = 1L,
            updatedAt = 2L
        )
        var resolverCalls = 0
        val repository = FullBackupRepository(
            roomSource = FullBackupRoomSnapshotSource { FullBackupRoomSnapshot(assets = listOf(asset)) },
            settingsStore = object : AppSettingsSnapshotStore {
                override fun read() = AppSettingsSnapshot(false, emptySet())
                override fun replace(snapshot: AppSettingsSnapshot) = true
            },
            draftStore = BackupDraftStore { emptyMap() },
            evidenceFileResolver = EvidenceFileResolver {
                resolverCalls += 1
                residual
            },
            appVersion = { "test" }
        )

        val capture = repository.captureSnapshot()

        assertTrue(capture is FullBackupCaptureResult.Ready)
        capture as FullBackupCaptureResult.Ready
        assertEquals(0, resolverCalls)
        assertTrue(capture.snapshot.originals.isEmpty())
        assertEquals(1, capture.snapshot.missingAssets.size)
        assertEquals("USER_CLEARED", capture.snapshot.missingAssets.single().status)
        residual.delete()
    }
}
