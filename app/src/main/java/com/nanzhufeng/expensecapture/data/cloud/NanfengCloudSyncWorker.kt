package com.nanzhufeng.expensecapture.data.cloud

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import java.util.concurrent.TimeUnit

class NanfengCloudSyncWorker(
    context: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseCaptureApplication ?: return Result.failure()
        val coordinator = app.nanfengCloudSyncCoordinatorOrNull() ?: return Result.success()
        coordinator.syncNow()
        return when (coordinator.state.value) {
            is CloudSyncState.Ready,
            is CloudSyncState.RemoteUpdateAvailable,
            is CloudSyncState.Conflict,
            CloudSyncState.SignedOut,
            CloudSyncState.Unconfigured,
            is CloudSyncState.AwaitingEmailVerification,
            is CloudSyncState.AwaitingPhoneVerification,
            is CloudSyncState.AwaitingPhoneLinkVerification,
            is CloudSyncState.RecoveryCodeReady -> Result.success()
            is CloudSyncState.RecoveryCodeRequired -> Result.success()
            is CloudSyncState.AccountEntryChoice -> Result.success()
            is CloudSyncState.Failure -> Result.retry()
            is CloudSyncState.Working -> Result.retry()
        }
    }
}

object NanfengCloudSyncScheduler {
    private const val PeriodicWorkName = "nanfeng-cloud-structured-sync"
    private const val ChangeWorkName = "nanfeng-cloud-structured-sync-after-change"
    internal const val ChangeDelaySeconds = 30L

    fun enable(context: Context) {
        val request = PeriodicWorkRequestBuilder<NanfengCloudSyncWorker>(12, TimeUnit.HOURS, 2, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PeriodicWorkName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    /**
     * 合并短时间内连续的 Room / 可迁移设置变更。KEEP 不会取消正在执行的同步，
     * 因此远端恢复写入 Room 时也不会把自己的原子恢复链路中途取消。
     */
    fun enqueueAfterLocalChange(context: Context) {
        val request = OneTimeWorkRequestBuilder<NanfengCloudSyncWorker>()
            .setInitialDelay(ChangeDelaySeconds, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            ChangeWorkName,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PeriodicWorkName)
        WorkManager.getInstance(context).cancelUniqueWork(ChangeWorkName)
    }
}
