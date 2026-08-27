package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetDao
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import java.util.concurrent.CancellationException

data class EvidenceStorageSummary(
    val availableCount: Long = 0L,
    val originalMissingCount: Long = 0L,
    val userClearedCount: Long = 0L,
    val writeFailedCount: Long = 0L,
    val bytesOnDisk: Long = 0L,
    val residualCleanupPendingCount: Long = 0L,
    val residualCleanupPendingBytes: Long = 0L
)

enum class EvidenceStorageClearOutcome {
    CLEARED,
    SKIPPED_NOT_ELIGIBLE,
    FAILED
}

data class EvidenceStorageClearItem(
    val assetId: String,
    val outcome: EvidenceStorageClearOutcome,
    val message: String = "",
    val cleanupWarning: String = ""
)

data class EvidenceStorageClearResult(
    val items: List<EvidenceStorageClearItem>,
    val summary: EvidenceStorageSummary
)

/**
 * 只处理用户明确发起的清理。候选及二次校验均由 Room 中的截图裁决决定，
 * 因此不会因为“未关联流水”误伤已确认的手动批量导入证据。
 */
class EvidenceStorageRepository(
    private val assetDao: EvidenceAssetDao,
    @Suppress("unused") private val screenshotEvidenceDao: ScreenshotEvidenceDao,
    private val clearOriginal: suspend (String) -> EvidenceClearCompleted,
    private val activeFileBytes: (EvidenceAssetEntity) -> Long,
    private val residualCleanupSummary: () -> EvidenceResidualCleanupSummary = { EvidenceResidualCleanupSummary() },
    private val retryResidualCleanup: suspend () -> EvidenceResidualCleanupSummary = { residualCleanupSummary() }
) {
    suspend fun loadSummary(): EvidenceStorageSummary {
        val residual = retryResidualCleanup()
        val counts = assetDao.statusCounts().associate { it.status to it.count }
        val bytesOnDisk = assetDao.listAll()
            .asSequence()
            .filter { it.status == EvidenceAssetStatus.AVAILABLE }
            .sumOf { asset -> activeFileBytes(asset).coerceAtLeast(0L) }
        return EvidenceStorageSummary(
            availableCount = counts[EvidenceAssetStatus.AVAILABLE] ?: 0L,
            originalMissingCount = counts[EvidenceAssetStatus.ORIGINAL_MISSING] ?: 0L,
            userClearedCount = counts[EvidenceAssetStatus.USER_CLEARED] ?: 0L,
            writeFailedCount = counts[EvidenceAssetStatus.WRITE_FAILED] ?: 0L,
            bytesOnDisk = bytesOnDisk,
            residualCleanupPendingCount = residual.count,
            residualCleanupPendingBytes = residual.bytes
        )
    }

    suspend fun listClearableAssets(): List<EvidenceAssetEntity> = assetDao.listClearableAvailableAssets()

    /** 与总占用一致，只读取候选资产在当前 active generation 的实际文件大小。 */
    fun activeBytesFor(assets: Collection<EvidenceAssetEntity>): Long = assets.sumOf { asset ->
        activeFileBytes(asset).coerceAtLeast(0L)
    }

    suspend fun clearConfirmedAssets(assetIds: Collection<String>): EvidenceStorageClearResult {
        val items = assetIds.distinct().map { assetId ->
            val eligible = assetDao.listClearableAvailableAssetsByIds(listOf(assetId)).singleOrNull()
            if (eligible == null) {
                EvidenceStorageClearItem(
                    assetId = assetId,
                    outcome = EvidenceStorageClearOutcome.SKIPPED_NOT_ELIGIBLE,
                    message = "该原图已不满足清理条件，已保留。"
                )
            } else {
                try {
                    val completed = clearOriginal(eligible.assetId)
                    EvidenceStorageClearItem(
                        assetId = eligible.assetId,
                        outcome = EvidenceStorageClearOutcome.CLEARED,
                        cleanupWarning = completed.cleanupWarning
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // PrivateEvidenceStore 的诊断可含私有绝对路径；此处只提供稳定用户提示。
                    EvidenceStorageClearItem(
                        assetId = eligible.assetId,
                        outcome = EvidenceStorageClearOutcome.FAILED,
                        message = "删除原图失败，已保留原有记录和状态。"
                    )
                }
            }
        }
        return EvidenceStorageClearResult(items = items, summary = loadSummary())
    }
}
