package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.nanzhufeng.expensecapture.data.db.ScreenshotPipelineStageDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotPipelineStageEntity

internal enum class ScreenshotPipelineStage {
    DISCOVERED,
    SOURCE_ADMISSION,
    LOCAL_OCR_BYPASSED,
    OVERLAY_MOUNT,
    MODEL_IMAGE,
    AI_CALL,
    CATEGORY_DECISION,
    TERMINAL
}

internal enum class ScreenshotPipelineOutcome {
    ENTERED,
    PASSED,
    REJECTED,
    DEFERRED,
    TIMEOUT,
    ERROR,
    COMPLETED
}

internal interface ScreenshotPipelineAudit {
    suspend fun record(
        candidate: ScreenshotMediaCandidate,
        clock: ResolvedScreenshotCaptureClock,
        stage: ScreenshotPipelineStage,
        outcome: ScreenshotPipelineOutcome,
        reasonCode: String,
        detail: String = ""
    )

    /**
     * 任何进入管线的截图都必须有最终状态。常驻服务的脉冲与健康 Job 都会调用它，
     * 以便进程被系统回收或协程丢失时仍留下明确的超时结果。
     */
    suspend fun closeExpired(deadlineMillis: Long): List<Long>

    /** 只返回已证实来自允许应用、却被已删除 OCR 预判错误吞掉的近期截图。 */
    suspend fun listPreviouslySilencedMediaStoreIds(sinceMillis: Long, limit: Int): List<Long>
}

internal class RoomScreenshotPipelineAudit(
    private val context: Context,
    private val dao: ScreenshotPipelineStageDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val elapsedRealtimeMillis: () -> Long = SystemClock::elapsedRealtime
) : ScreenshotPipelineAudit {
    override suspend fun record(
        candidate: ScreenshotMediaCandidate,
        clock: ResolvedScreenshotCaptureClock,
        stage: ScreenshotPipelineStage,
        outcome: ScreenshotPipelineOutcome,
        reasonCode: String,
        detail: String
    ) {
        dao.insert(
            ScreenshotPipelineStageEntity(
                mediaStoreId = candidate.id,
                capturedAtMillis = clock.capturedAtMillis,
                capturedAtClockSource = clock.source.name,
                stage = stage.name,
                outcome = outcome.name,
                reasonCode = reasonCode,
                detail = detail.take(MAX_DETAIL_LENGTH),
                processName = Application.getProcessName().orEmpty(),
                appVersionCode = versionCode(context),
                wallClockMillis = nowMillis(),
                elapsedRealtimeMillis = elapsedRealtimeMillis()
            )
        )
    }

    override suspend fun closeExpired(deadlineMillis: Long): List<Long> {
        val expiredIds = dao.listMediaStoreIdsMissingTerminal(
            deadlineMillis = deadlineMillis,
            limit = MAX_EXPIRED_BATCH_SIZE
        )
        expiredIds.forEach { mediaStoreId ->
            val records = dao.listForMediaStoreId(mediaStoreId)
            val discovery = records.lastOrNull { record ->
                record.stage == ScreenshotPipelineStage.DISCOVERED.name &&
                    records.none { terminal ->
                        terminal.stage == ScreenshotPipelineStage.TERMINAL.name &&
                            terminal.wallClockMillis >= record.wallClockMillis
                    }
            } ?: return@forEach
            dao.insert(
                ScreenshotPipelineStageEntity(
                    mediaStoreId = discovery.mediaStoreId,
                    capturedAtMillis = discovery.capturedAtMillis,
                    capturedAtClockSource = discovery.capturedAtClockSource,
                    stage = ScreenshotPipelineStage.TERMINAL.name,
                    outcome = ScreenshotPipelineOutcome.TIMEOUT.name,
                    reasonCode = "TERMINAL_DEADLINE_EXCEEDED",
                    detail = "No terminal audit stage within five minutes",
                    processName = Application.getProcessName().orEmpty(),
                    appVersionCode = versionCode(context),
                    wallClockMillis = nowMillis(),
                    elapsedRealtimeMillis = elapsedRealtimeMillis()
                )
            )
        }
        return expiredIds
    }

    override suspend fun listPreviouslySilencedMediaStoreIds(sinceMillis: Long, limit: Int): List<Long> =
        dao.listPreviouslySilencedMediaStoreIds(sinceMillis, limit)

    @Suppress("DEPRECATION")
    private fun versionCode(context: Context): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        } else {
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
        }

    private companion object {
        const val MAX_DETAIL_LENGTH = 320
        const val MAX_EXPIRED_BATCH_SIZE = 32
    }
}

internal object NoopScreenshotPipelineAudit : ScreenshotPipelineAudit {
    override suspend fun record(
        candidate: ScreenshotMediaCandidate,
        clock: ResolvedScreenshotCaptureClock,
        stage: ScreenshotPipelineStage,
        outcome: ScreenshotPipelineOutcome,
        reasonCode: String,
        detail: String
    ) = Unit

    override suspend fun closeExpired(deadlineMillis: Long): List<Long> = emptyList()

    override suspend fun listPreviouslySilencedMediaStoreIds(sinceMillis: Long, limit: Int): List<Long> = emptyList()
}
