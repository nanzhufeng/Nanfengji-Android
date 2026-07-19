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

/** 由系统 MediaStore 内容变化唤醒；不依赖 Activity 或常驻 dataSync 前台服务。 */
class ScreenshotCaptureJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val manager = (application as ExpenseCaptureApplication).screenshotAutoCaptureManager
        if (!manager.enabled) {
            ScreenshotCaptureTriggerScheduler.cancel(this)
            return false
        }

        // Content URI Job 既处理当前截图，也恢复可能被 OEM 回收的常驻观察器。
        // 后台 FGS 启动即使暂时被系统限制，当次截图仍继续由本 Job 直接处理。
        ScreenshotCaptureForegroundService.startIfEnabled(this)
        // 官方要求 Content URI Job 在完成前重新注册；双 Job ID 避免替换正在执行的任务。
        ScreenshotCaptureTriggerScheduler.rearmBeforeProcessing(this, params.jobId)
        val triggeredUris = params.triggeredContentUris.orEmpty().toList()
        runningJob = scope.launch {
            val shouldRetry = try {
                manager.handleSystemMediaSignal(triggeredUris)
                false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "系统截图触发处理失败，将由 JobScheduler 重试", error)
                true
            }
            jobFinished(params, shouldRetry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        runningJob?.cancel()
        runningJob = null
        // 下一枚内容触发 Job 已在 onStartJob 开头重新布防；这里不重试旧 Job，避免双重监听。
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
