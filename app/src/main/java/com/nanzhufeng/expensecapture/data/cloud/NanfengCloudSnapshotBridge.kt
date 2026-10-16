package com.nanzhufeng.expensecapture.data.cloud

import com.nanzhufeng.expensecapture.data.backup.FullBackupCaptureResult
import com.nanzhufeng.expensecapture.data.backup.FullBackupRepository
import com.nanzhufeng.expensecapture.data.backup.FullBackupRestoreCoordinator
import com.nanzhufeng.expensecapture.data.backup.RestoreMode
import com.nanzhufeng.expensecapture.data.backup.RestoreResult
import com.nanzhufeng.expensecapture.data.backup.StagedFullBackup
import java.io.File
import java.nio.file.Files

data class CloudRemotePreview(
    val targetIsEmpty: Boolean,
    val counts: Map<String, Long>,
    val canMerge: Boolean
)

sealed interface CloudRemoteRestoreResult {
    data class Success(val restoredCounts: Map<String, Long>, val conflictCount: Int) : CloudRemoteRestoreResult
    data class Rejected(val reason: String) : CloudRemoteRestoreResult
}
interface NanfengCloudSnapshotBridge {
    suspend fun capture(): CloudSnapshotFacts
    suspend fun fingerprint(payload: ByteArray): String
    suspend fun preview(payload: ByteArray): CloudRemotePreview
    suspend fun restore(payload: ByteArray, merge: Boolean): CloudRemoteRestoreResult
}

class FullBackupCloudSnapshotBridge(
    private val backupRepository: FullBackupRepository,
    private val restoreCoordinator: FullBackupRestoreCoordinator,
    private val cacheDirectory: File
) : NanfengCloudSnapshotBridge {
    override suspend fun fingerprint(payload: ByteArray): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        NanfengCloudSnapshotCodec.fingerprint(NanfengCloudSnapshotCodec.decode(payload))
    }

    override suspend fun capture(): CloudSnapshotFacts = when (val result = backupRepository.captureSnapshot(includeOriginalImages = false)) {
        is FullBackupCaptureResult.Ready -> NanfengCloudSnapshotCodec.encode(result.snapshot)
        is FullBackupCaptureResult.Rejected -> error(result.reason)
    }

    override suspend fun preview(payload: ByteArray): CloudRemotePreview = staged(payload).use { staged ->
        val preview = restoreCoordinator.preview(staged)
        CloudRemotePreview(
            targetIsEmpty = preview.targetIsEmpty,
            counts = preview.counts,
            canMerge = RestoreMode.MERGE in preview.availableModes
        )
    }

    override suspend fun restore(payload: ByteArray, merge: Boolean): CloudRemoteRestoreResult =
        staged(payload).use { staged ->
            when (val result = restoreCoordinator.restore(
                staged,
                if (merge) RestoreMode.MERGE else RestoreMode.REPLACE
            )) {
                is RestoreResult.Success -> CloudRemoteRestoreResult.Success(
                    restoredCounts = result.summary.restoredCounts,
                    conflictCount = result.summary.conflicts.conflicts.size
                )
                is RestoreResult.Rejected -> CloudRemoteRestoreResult.Rejected(result.reason)
                is RestoreResult.RolledBack -> CloudRemoteRestoreResult.Rejected(result.reason)
            }
        }

    private fun staged(payload: ByteArray): StagedFullBackup {
        cacheDirectory.mkdirs()
        val directory = Files.createTempDirectory(cacheDirectory.toPath(), "nanfeng-cloud-stage-").toFile()
        return try {
            StagedFullBackup(NanfengCloudSnapshotCodec.decode(payload), directory)
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }
}
