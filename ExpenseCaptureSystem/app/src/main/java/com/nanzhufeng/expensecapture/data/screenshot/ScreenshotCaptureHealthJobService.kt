package com.nanzhufeng.expensecapture.data.screenshot

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** 低频自愈：恢复被 OEM/异常进程终止丢失的内容监听，并补扫水位线之后的截图。 */
class ScreenshotCaptureHealthJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as ExpenseCaptureApplication
        if (!app.screenshotAutoCaptureManager.enabled) {
            ScreenshotCaptureTriggerScheduler.cancel(this)
            return false
        }
        // 健康检查不仅补扫水位线，也必须恢复被 ColorOS 回收的主观察器。
        ScreenshotCaptureForegroundService.startIfEnabled(this)
        runningJob = scope.launch {
            try {
                app.screenshotAutoCaptureManager.reconcileNow()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "截图后台健康检查失败", error)
            } finally {
                // 补扫结束后再恢复内容监听，避免与同时运行的截图 Job 相互替换。
                ScreenshotCaptureTriggerScheduler.ensureScheduled(this@ScreenshotCaptureHealthJobService)
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        runningJob?.cancel()
        runningJob = null
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "NanfengScreenshot"
    }
}
