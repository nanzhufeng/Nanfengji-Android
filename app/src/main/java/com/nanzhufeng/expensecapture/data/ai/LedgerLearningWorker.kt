package com.nanzhufeng.expensecapture.data.ai

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import java.util.concurrent.TimeUnit

class LedgerLearningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseCaptureApplication ?: return Result.failure()
        return when (app.ledgerLearningCoordinator.processPending()) {
            LedgerLearningRunResult.Disabled,
            LedgerLearningRunResult.WaitingForConfiguredModel,
            LedgerLearningRunResult.NothingToLearn,
            LedgerLearningRunResult.RetainedForMoreEvidence,
            is LedgerLearningRunResult.Applied -> Result.success()
            is LedgerLearningRunResult.Retry -> Result.retry()
        }
    }
}

object LedgerLearningScheduler {
    private const val UNIQUE_NAME = "nanfeng-ledger-correction-learning"

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<LedgerLearningWorker>()
            .setInitialDelay(30, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
