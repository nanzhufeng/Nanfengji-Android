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
 * Content URI Job 不允许与 persisted/periodic 组合，所以每次处理完成后布防另一个 Job ID；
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
        if (!SharedPreferencesScreenshotCapturePreferences(context).settings.value.enabled) {
            cancel(context)
            return
        }
        val scheduler = context.getSystemService(JobScheduler::class.java)
        ensureHealthScheduled(context, scheduler)
        val desiredUris = mediaStoreTriggerUris().toSet()
        val desired = desiredUris.map(Uri::toString).toSet()
        val matchingIds = contentJobIds.filter { id ->
            scheduler.getPendingJob(id)?.let { pendingJob ->
                contentTriggerSpecMatches(
                    actual = pendingJob.triggerContentUris
                        .orEmpty()
                        .map { trigger -> trigger.uri.toString() }
                        .toSet(),
                    desired = desired,
                    importantWhileForeground = pendingJob.isImportantWhileForeground,
                    priority = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pendingJob.priority
                    } else {
                        JobInfo.PRIORITY_HIGH
                    },
                    requiresHighPriority = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                )
            } == true
        }
        if (matchingIds.isNotEmpty()) {
            // 旧版可能遗留两枚同时监听的 Job；只保留一枚，避免同一截图双重唤醒。
            matchingIds.drop(1).forEach(scheduler::cancel)
            return
        }

        val activeJobId = ScreenshotContentJobRuntime.activeJobId
        val targetJobId = contentJobIds.firstOrNull { it != activeJobId }
            ?: contentJobIds.first()
        // 只替换选中的闲置槽位，绝不全量 cancel，以免杀掉正在 OCR 的冷启动 Job。
        scheduler.getPendingJob(targetJobId)?.let { scheduler.cancel(targetJobId) }
        scheduleContent(context, targetJobId)
        contentJobIds
            .filter { it != targetJobId && it != activeJobId }
            .filter { scheduler.getPendingJob(it) != null }
            .forEach(scheduler::cancel)
    }

    fun rearmAfterProcessing(context: Context, currentJobId: Int) {
        if (!SharedPreferencesScreenshotCapturePreferences(context).settings.value.enabled) {
            cancel(context)
            return
        }
        val scheduler = context.getSystemService(JobScheduler::class.java)
        ensureHealthScheduled(context, scheduler)
        val desired = mediaStoreTriggerUris().map(Uri::toString).toSet()
        if (contentJobIds.any { id ->
                id != currentJobId && scheduler.getPendingJob(id)?.let { pendingJob ->
                    contentTriggerSpecMatches(
                        actual = pendingJob.triggerContentUris
                            .orEmpty()
                            .map { trigger -> trigger.uri.toString() }
                            .toSet(),
                        desired = desired,
                        importantWhileForeground = pendingJob.isImportantWhileForeground,
                        priority = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pendingJob.priority
                        } else {
                            JobInfo.PRIORITY_HIGH
                        },
                        requiresHighPriority = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    )
                } == true
            }
        ) return
        val nextJobId = nextJobId(currentJobId)
        scheduler.getPendingJob(nextJobId)?.let { scheduler.cancel(nextJobId) }
        scheduleContent(context, nextJobId)
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        contentJobIds.forEach(scheduler::cancel)
        scheduler.cancel(HEALTH_JOB_ID)
    }

    internal fun nextJobId(currentJobId: Int): Int =
        contentJobIds.firstOrNull { it != currentJobId } ?: contentJobIds.first()

    @Suppress("DEPRECATION")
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
        // 截图发生时用户正在使用设备，且本功能已经由可见的 specialUse 前台服务
        // 明确启用。默认优先级在 ColorOS 上仍会进入约 30 秒的后台 Job 批处理，
        // 即使 trigger max delay 只有 1 秒也可能迟到。这里显式声明前台重要性，
        // Android 13+ 再提高 Job 优先级，让 Content URI 唤醒真正服务于当下截图。
        builder.setImportantWhileForeground(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            builder.setPriority(JobInfo.PRIORITY_HIGH)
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

    internal fun contentTriggerSpecMatches(
        actual: Set<String>,
        desired: Set<String>,
        importantWhileForeground: Boolean,
        priority: Int,
        requiresHighPriority: Boolean
    ): Boolean =
        actual.isNotEmpty() &&
            actual == desired &&
            importantWhileForeground &&
            (!requiresHighPriority || priority == JobInfo.PRIORITY_HIGH)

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
