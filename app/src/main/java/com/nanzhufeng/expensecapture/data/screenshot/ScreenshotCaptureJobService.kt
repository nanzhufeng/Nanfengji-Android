package com.nanzhufeng.expensecapture.data.screenshot

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication

/** 由系统 MediaStore 内容变化唤醒；不依赖 Activity 或常驻 dataSync 前台服务。 */
class ScreenshotCaptureJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val manager = (application as ExpenseCaptureApplication).screenshotAutoCaptureManager
        Log.i(
            TAG,
            "MediaStore 截图 Job 到达：jobId=${params.jobId}，uris=${params.triggeredContentUris?.size ?: 0}"
        )
        if (!manager.enabled) {
            ScreenshotCaptureTriggerScheduler.cancel(this)
            return false
        }
        if (!ScreenshotContentJobRuntime.tryAcquire(params.jobId)) {
            Log.i(TAG, "合并重叠截图 Job：jobId=${params.jobId}，active=${ScreenshotContentJobRuntime.activeJobId}")
            ScreenshotCaptureTriggerScheduler.rearmAfterProcessing(this, params.jobId)
            return false
        }

        // Job 只负责唤醒。OCR 必须交给 App 级作用域；ColorOS 会在约 4 秒后停止
        // Content URI Job，若工作绑定在 JobService 上就会被取消，直到用户打开 App 才恢复。
        ScreenshotCaptureForegroundService.startIfEnabled(this)
        val triggeredUris = params.triggeredContentUris.orEmpty().toList()
        val processing = manager.enqueueSystemMediaSignal(triggeredUris)
        // 先布防下一轮，再立即归还系统 Job；识别由前台服务持有的进程继续完成。
        ScreenshotCaptureTriggerScheduler.rearmAfterProcessing(this, params.jobId)
        processing.invokeOnCompletion { error ->
            if (error != null) {
                Log.e(TAG, "系统截图信号处理失败，保留下一轮监听与水位补扫", error)
            }
            if (ScreenshotContentJobRuntime.release(params.jobId)) {
                ScreenshotCaptureTriggerScheduler.ensureScheduled(applicationContext)
            }
        }
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean {
        // 正常路径已经在 onStartJob 将工作交给应用级作用域并返回 false；这里仅做异常自愈。
        if (ScreenshotContentJobRuntime.release(params.jobId)) {
            ScreenshotCaptureTriggerScheduler.rearmAfterProcessing(this, params.jobId)
        }
        return false
    }

    private companion object {
        const val TAG = "NanfengScreenshot"
    }
}
