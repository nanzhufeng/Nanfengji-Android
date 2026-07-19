package com.nanzhufeng.expensecapture.data.screenshot

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.provider.MediaStore
import android.os.Build
import android.net.Uri
import android.util.Log

/**
 * 截图后台唤醒的唯一生命周期所有者。
 *
 * Content URI Job 不允许与 persisted/periodic 组合，所以每次执行前先布防另一个 Job ID；
 * 开机和应用更新只重新注册 Job，不启动 Android 15 已限制的 dataSync 前台服务。
 */
object ScreenshotCaptureTriggerScheduler {
    private val contentJobIds = listOf(34111, 34112)
    internal const val HEALTH_JOB_ID = 34113

    fun reconcileDesiredState(context: Context) {
        val enabled = SharedPreferencesScreenshotCapturePreferences(context).settings.value.enabled
        if (enabled) ensureScheduled(context) else cancel(context)
    }

    fun ensureScheduled(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        ensureHealthScheduled(context, scheduler)
        val desiredUris = mediaStoreTriggerUris().toSet()
        if (contentJobIds.any { id ->
                contentTriggerSpecMatches(
                    actual = scheduler.getPendingJob(id)
                        ?.triggerContentUris
                        .orEmpty()
                        .map { trigger -> trigger.uri.toString() }
                        .toSet(),
                    desired = desiredUris.map(Uri::toString).toSet()
                )
            }
        ) return
        // 旧版只监听 external；发现规格漂移时必须原地替换，不能把“已有 Job”误当正确。
        contentJobIds.forEach(scheduler::cancel)
        scheduleContent(context, contentJobIds.first())
    }

    fun rearmBeforeProcessing(context: Context, currentJobId: Int) {
        if (!SharedPreferencesScreenshotCapturePreferences(context).settings.value.enabled) {
            cancel(context)
            return
        }
        ensureHealthScheduled(context, context.getSystemService(JobScheduler::class.java))
        scheduleContent(context, nextJobId(currentJobId))
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        contentJobIds.forEach(scheduler::cancel)
        scheduler.cancel(HEALTH_JOB_ID)
    }

    private fun nextJobId(currentJobId: Int): Int =
        contentJobIds.firstOrNull { it != currentJobId } ?: contentJobIds.first()

    private fun scheduleContent(context: Context, jobId: Int) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val builder = JobInfo.Builder(
            jobId,
            ComponentName(context, ScreenshotCaptureJobService::class.java)
        )
        mediaStoreTriggerUris().forEach { uri ->
            builder.addTriggerContentUri(
                JobInfo.TriggerContentUri(
                    uri,
                    JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                )
            )
        }
        val job = builder
            .setTriggerContentUpdateDelay(CONTENT_UPDATE_DELAY_MS)
            .setTriggerContentMaxDelay(CONTENT_MAX_DELAY_MS)
            .build()
        val result = scheduler.schedule(job)
        if (result != JobScheduler.RESULT_SUCCESS) {
            Log.e(TAG, "截图后台触发器注册失败：jobId=$jobId，result=$result")
        } else {
            Log.i(TAG, "截图后台触发器已注册：jobId=$jobId")
        }
    }

    /** OPPO 会在 external_primary 上登记截图；后台 Job 必须同时监听聚合卷和主卷。 */
    internal fun mediaStoreTriggerUris(): List<Uri> = buildList {
        add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY))
        }
    }.distinct()

    internal fun contentTriggerSpecMatches(actual: Set<String>, desired: Set<String>): Boolean =
        actual.isNotEmpty() && actual == desired

    private fun ensureHealthScheduled(context: Context, scheduler: JobScheduler) {
        if (scheduler.getPendingJob(HEALTH_JOB_ID) != null) return
        val healthJob = JobInfo.Builder(
            HEALTH_JOB_ID,
            ComponentName(context, ScreenshotCaptureHealthJobService::class.java)
        )
            .setPersisted(true)
            .setPeriodic(HEALTH_CHECK_INTERVAL_MS)
            .build()
        val result = scheduler.schedule(healthJob)
        if (result != JobScheduler.RESULT_SUCCESS) {
            Log.e(TAG, "截图后台健康检查注册失败：result=$result")
        }
    }

    private const val CONTENT_UPDATE_DELAY_MS = 100L
    private const val CONTENT_MAX_DELAY_MS = 1_000L
    private const val HEALTH_CHECK_INTERVAL_MS = 15 * 60 * 1_000L
    private const val TAG = "NanfengScreenshot"
}
