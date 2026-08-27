package com.nanzhufeng.expensecapture.data.subscription

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SubscriptionScheduler {
    const val UNIQUE_WORK_NAME = "subscription-reconciliation"

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<SubscriptionReconcileWorker>(
            24,
            TimeUnit.HOURS,
            6,
            TimeUnit.HOURS
        ).addTag(UNIQUE_WORK_NAME).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun pause(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
