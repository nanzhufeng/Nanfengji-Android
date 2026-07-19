package com.nanzhufeng.expensecapture.data.subscription

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication

class SubscriptionReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as ExpenseCaptureApplication).subscriptionCoordinator.reconcile()
        Result.success()
    } catch (error: Exception) {
        Log.w(TAG, "订阅计划后台补记失败，将由 WorkManager 重试", error)
        Result.retry()
    }

    private companion object {
        const val TAG = "NanfengSubscription"
    }
}
