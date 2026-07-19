package com.nanzhufeng.expensecapture.data.maintenance

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import java.util.concurrent.TimeUnit

/** 只回收 AppTemporaryFileStore 已拥有的超龄残留，不读取账本或证据。 */
class AppTemporaryFileMaintenanceWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as ExpenseCaptureApplication).temporaryFileStore.cleanupStale()
        Result.success()
    } catch (error: Exception) {
        Log.w(TAG, "临时文件残留维护失败，将由 WorkManager 重试", error)
        Result.retry()
    }

    private companion object { const val TAG = "NanfengTemporaryFiles" }
}

object AppTemporaryFileMaintenanceScheduler {
    const val UNIQUE_WORK_NAME = "nanfeng-temporary-file-maintenance"

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<AppTemporaryFileMaintenanceWorker>(24, TimeUnit.HOURS)
            .addTag(UNIQUE_WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
