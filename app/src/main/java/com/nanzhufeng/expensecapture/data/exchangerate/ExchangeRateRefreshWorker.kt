package com.nanzhufeng.expensecapture.data.exchangerate

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication

class ExchangeRateRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val currency = inputData.getString(KEY_CURRENCY) ?: return Result.failure()
        val epochDay = inputData.getLong(KEY_EPOCH_DAY, Long.MIN_VALUE)
        if (epochDay == Long.MIN_VALUE) return Result.failure()
        return try {
            val app = applicationContext as ExpenseCaptureApplication
            app.exchangeRateSnapshots.fillPending(RateRequest(currency, epochDay))
            Result.success()
        } catch (error: Exception) {
            Log.w(TAG, "交易日汇率补齐失败，将由 WorkManager 重试", error)
            Result.retry()
        }
    }

    companion object {
        internal const val KEY_CURRENCY = "currency"
        internal const val KEY_EPOCH_DAY = "epoch_day"
        private const val TAG = "ExchangeRateWorker"
    }
}

class ExchangeRateRefreshScheduler(
    private val context: Context
) : ExchangeRateRequestScheduler {
    override fun enqueue(request: RateRequest) {
        val input = Data.Builder()
            .putString(ExchangeRateRefreshWorker.KEY_CURRENCY, request.currencyCode)
            .putLong(ExchangeRateRefreshWorker.KEY_EPOCH_DAY, request.requestedEpochDay)
            .build()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val work = OneTimeWorkRequestBuilder<ExchangeRateRefreshWorker>()
            .setInputData(input)
            .setConstraints(constraints)
            .addTag(uniqueWorkName(request))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(request),
            ExistingWorkPolicy.KEEP,
            work
        )
    }

    companion object {
        internal fun uniqueWorkName(request: RateRequest): String =
            "exchange-rate-${request.currencyCode}-${request.requestedEpochDay}"
    }
}
