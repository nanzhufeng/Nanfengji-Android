package com.nanzhufeng.expensecapture.data.ai

import android.content.Context
import androidx.work.Constraints
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

class LedgerLearningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseCaptureApplication ?: return Result.failure()
        val run = app.ledgerLearningCoordinator.processPending()
        val result = when (run) {
            LedgerLearningRunResult.Disabled,
            LedgerLearningRunResult.WaitingForConfiguredModel,
            LedgerLearningRunResult.NothingToLearn,
            LedgerLearningRunResult.RetainedForMoreEvidence,
            is LedgerLearningRunResult.Applied -> Result.success()
            is LedgerLearningRunResult.Retry -> Result.retry()
        }
        if ((run is LedgerLearningRunResult.Applied || run is LedgerLearningRunResult.RetainedForMoreEvidence) &&
            app.database.correctionLearningDao().countQueuedAiEvents() > 0
        ) {
            LedgerLearningScheduler.enqueueFollowUp(applicationContext)
        }
        return result
    }
}

class CorrectionLearningBackfillWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseCaptureApplication ?: return Result.failure()
        return try {
            if (app.correctionLearningHistoricalBackfill.processNextBatch()) {
                CorrectionLearningBackfillScheduler.enqueue(applicationContext)
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // pending 快照仍在数据库；返回 retry 让 WorkManager 按退避策略继续，不可静默丢失。
            Result.retry()
        }
    }
}

object LedgerLearningScheduler {
    private const val UNIQUE_NAME = "nanfeng-ledger-correction-learning"

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<LedgerLearningWorker>()
            .setInitialDelay(30, TimeUnit.SECONDS)
            // 本地“两条同商户 + 同目标分类”规则不依赖网络。网络只由真正的模型兜底
            // 请求处理；把整个学习任务绑到联网状态，会让已足够的本地证据永久不被归纳。
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /** 批处理完成后用独立链续接，避免运行中的 KEEP 工作吞掉下一批。 */
    fun enqueueFollowUp(context: Context) {
        val request = OneTimeWorkRequestBuilder<LedgerLearningWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "$UNIQUE_NAME-follow-up",
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }
}

object CorrectionLearningBackfillScheduler {
    private const val UNIQUE_NAME = "nanfeng-ledger-correction-learning-historical-backfill"

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<CorrectionLearningBackfillWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }
}
