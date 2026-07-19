package com.nanzhufeng.expensecapture.data.evidence

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import java.io.FileNotFoundException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

data class EvidenceBackfillSummary(
    val stored: Int,
    val reused: Int,
    val missing: Int,
    val processed: Int,
    val hasMore: Boolean
)

enum class EvidenceBackfillWorkDecision {
    CONTINUE,
    SUCCESS
}

data class HistoricalEvidenceBackfillWorkSpec(
    val uniqueName: String,
    val tag: String,
    val policy: ExistingWorkPolicy,
    val workerClass: Class<out CoroutineWorker>,
    val initialDelaySeconds: Long
)

object HistoricalEvidenceBackfillWorkConfig {
    val spec = HistoricalEvidenceBackfillWorkSpec(
        uniqueName = HistoricalEvidenceBackfillScheduler.UNIQUE_WORK_NAME,
        tag = HistoricalEvidenceBackfillScheduler.UNIQUE_WORK_NAME,
        policy = ExistingWorkPolicy.KEEP,
        workerClass = HistoricalEvidenceBackfillWorker::class.java,
        initialDelaySeconds = 30L
    )

    fun decision(hasMore: Boolean): EvidenceBackfillWorkDecision =
        if (hasMore) EvidenceBackfillWorkDecision.CONTINUE else EvidenceBackfillWorkDecision.SUCCESS
}

class HistoricalEvidenceBackfillBatchRunner(
    private val maxBatchesPerRun: Int
) {
    init {
        require(maxBatchesPerRun > 0) { "单次回补批次数必须大于 0" }
    }

    suspend fun run(backfillBatch: suspend () -> EvidenceBackfillSummary): EvidenceBackfillWorkDecision {
        repeat(maxBatchesPerRun) {
            val decision = HistoricalEvidenceBackfillWorkConfig.decision(backfillBatch().hasMore)
            if (decision == EvidenceBackfillWorkDecision.SUCCESS) return decision
        }
        return EvidenceBackfillWorkDecision.CONTINUE
    }
}

interface HistoricalEvidenceSource {
    suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity>
    suspend fun linkAsset(evidenceId: Long, assetId: String): Int
    suspend fun countWithoutAsset(): Int
}

interface HistoricalEvidenceImporter {
    suspend fun importOriginal(row: ScreenshotEvidenceEntity): EvidenceImportResult
    suspend fun recordMissing(row: ScreenshotEvidenceEntity, reason: String): EvidenceAssetEntity
}

class HistoricalEvidenceBackfillCoordinator(
    private val source: HistoricalEvidenceSource,
    private val importer: HistoricalEvidenceImporter
) {
    suspend fun backfillBatch(limit: Int): EvidenceBackfillSummary {
        require(limit > 0) { "回补批次大小必须大于 0" }
        var stored = 0
        var reused = 0
        var missing = 0
        val rows = source.listWithoutAsset(limit)
        rows.forEach { row ->
            val result = if (row.contentUri.isBlank()) {
                EvidenceImportResult.Failed("历史 contentUri 为空")
            } else {
                try {
                    importer.importOriginal(row)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    EvidenceImportResult.Failed("历史原图读取失败: ${error.message ?: error::class.java.simpleName}")
                }
            }
            val asset = when (result) {
                is EvidenceImportResult.Stored -> {
                    if (result.reused) reused++ else stored++
                    result.asset
                }
                is EvidenceImportResult.Failed -> {
                    missing++
                    importer.recordMissing(row, result.reason)
                }
            }
            check(source.linkAsset(row.id, asset.assetId) == 1) {
                "历史证据关联失败或已被并发处理: ${row.id}"
            }
        }
        return EvidenceBackfillSummary(
            stored = stored,
            reused = reused,
            missing = missing,
            processed = rows.size,
            hasMore = source.countWithoutAsset() > 0
        )
    }
}

private class ContentResolverHistoricalEvidenceImporter(
    private val resolver: ContentResolver,
    private val store: PrivateEvidenceStore
) : HistoricalEvidenceImporter {
    override suspend fun importOriginal(row: ScreenshotEvidenceEntity): EvidenceImportResult {
        val uri = Uri.parse(row.contentUri)
        val mimeType = try {
            resolver.getType(uri) ?: mimeTypeFromUri(row.contentUri)
        } catch (error: SecurityException) {
            return EvidenceImportResult.Failed("无权读取历史 URI: ${error.message.orEmpty()}")
        } catch (error: RuntimeException) {
            return EvidenceImportResult.Failed("历史 URI 无效: ${error.message.orEmpty()}")
        }
        return store.importOriginal(
            EvidenceInput(
                open = {
                    resolver.openInputStream(uri)
                        ?: throw FileNotFoundException("ContentResolver 未返回输入流: $uri")
                },
                mimeType = mimeType,
                source = row.sourceKind,
                capturedAt = row.capturedAt
            )
        )
    }

    override suspend fun recordMissing(
        row: ScreenshotEvidenceEntity,
        reason: String
    ): EvidenceAssetEntity = store.recordMissing(
        assetId = "legacy-missing-${row.id}",
        source = row.sourceKind,
        capturedAt = row.capturedAt,
        reason = reason
    )

    private fun mimeTypeFromUri(value: String): String = when {
        value.lowercase(Locale.ROOT).endsWith(".jpg") ||
            value.lowercase(Locale.ROOT).endsWith(".jpeg") -> "image/jpeg"
        value.lowercase(Locale.ROOT).endsWith(".webp") -> "image/webp"
        else -> "image/png"
    }
}

class HistoricalEvidenceBackfillWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        val app = applicationContext as ExpenseCaptureApplication
        val coordinator = HistoricalEvidenceBackfillCoordinator(
            source = app.database.screenshotEvidenceDao(),
            importer = ContentResolverHistoricalEvidenceImporter(
                applicationContext.contentResolver,
                app.privateEvidenceStore
            )
        )
        when (
            HistoricalEvidenceBackfillBatchRunner(MAX_BATCHES_PER_RUN).run {
                coordinator.backfillBatch(BATCH_SIZE)
            }
        ) {
            EvidenceBackfillWorkDecision.CONTINUE -> Result.retry()
            EvidenceBackfillWorkDecision.SUCCESS -> Result.success()
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(TAG, "历史截图证据原图回补失败，将由 WorkManager 重试", error)
        Result.retry()
    }

    private companion object {
        const val BATCH_SIZE = 20
        const val MAX_BATCHES_PER_RUN = 10
        const val TAG = "EvidenceBackfill"
    }
}

fun interface HistoricalEvidenceWorkEnqueuer {
    fun enqueueUnique(name: String, policy: ExistingWorkPolicy)
}

object HistoricalEvidenceBackfillScheduler {
    const val UNIQUE_WORK_NAME = "evidence-original-backfill-v1"

    fun schedule(enqueuer: HistoricalEvidenceWorkEnqueuer) {
        val spec = HistoricalEvidenceBackfillWorkConfig.spec
        enqueuer.enqueueUnique(spec.uniqueName, spec.policy)
    }

    fun ensureScheduled(context: Context) {
        val spec = HistoricalEvidenceBackfillWorkConfig.spec
        val request = OneTimeWorkRequest.Builder(spec.workerClass)
            .addTag(spec.tag)
            .setInitialDelay(spec.initialDelaySeconds, TimeUnit.SECONDS)
            .build()
        schedule { name, policy ->
            WorkManager.getInstance(context).enqueueUniqueWork(name, policy, request)
        }
    }
}
