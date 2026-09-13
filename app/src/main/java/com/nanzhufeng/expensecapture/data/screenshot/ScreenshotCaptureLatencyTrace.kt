package com.nanzhufeng.expensecapture.data.screenshot

internal enum class ScreenshotCaptureLatencyStage {
    SIGNAL_RECEIVED,
    CANDIDATE_READY,
    PREFLIGHT_QUEUED,
    PREFLIGHT_INPUT_READY,
    PREFLIGHT_ACQUIRED,
    PREFLIGHT_COMPLETED,
    PROMPT_ELIGIBLE,
    OVERLAY_ATTACHED,
    MODEL_IMAGE_STARTED,
    MODEL_IMAGE_COMPLETED,
    TERMINAL_ATTACHED
}

internal enum class ScreenshotCaptureLatencyBottleneck {
    SYSTEM_SIGNAL,
    CANDIDATE_READINESS,
    PREFLIGHT_INPUT_PREPARATION,
    PREFLIGHT_QUEUE,
    PREFLIGHT_OCR,
    OVERLAY_MOUNT,
    MODEL_IMAGE,
    TERMINAL_MOUNT,
    UNKNOWN
}

/**
 * 单张截图的非敏感耗时轨迹。
 *
 * 只记录阶段与毫秒数，不记录 OCR 文本、商家、金额或订单号。文件信号与
 * MediaStore 信号可复用同一个 captureKey，因此重复阶段保留最早时间。
 */
internal class ScreenshotCaptureLatencyTrace(
    val captureKey: String,
    private val capturedAtMillis: Long,
    private val source: ScreenshotFeedbackSource
) {
    private val lock = Any()
    private val timestamps = linkedMapOf<ScreenshotCaptureLatencyStage, Long>()

    fun mark(stage: ScreenshotCaptureLatencyStage, atMillis: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val existing = timestamps[stage]
            if (existing == null || atMillis < existing) {
                timestamps[stage] = atMillis
            }
        }
    }

    fun timestamp(stage: ScreenshotCaptureLatencyStage): Long? =
        synchronized(lock) { timestamps[stage] }

    fun bottleneck(): ScreenshotCaptureLatencyBottleneck {
        val snapshot = synchronized(lock) { timestamps.toMap() }
        val transitions = listOfNotNull(
            duration(
                snapshot,
                null,
                ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED,
                ScreenshotCaptureLatencyBottleneck.SYSTEM_SIGNAL
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.SIGNAL_RECEIVED,
                ScreenshotCaptureLatencyStage.CANDIDATE_READY,
                ScreenshotCaptureLatencyBottleneck.CANDIDATE_READINESS
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.PREFLIGHT_QUEUED,
                ScreenshotCaptureLatencyStage.PREFLIGHT_INPUT_READY,
                ScreenshotCaptureLatencyBottleneck.PREFLIGHT_INPUT_PREPARATION
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.PREFLIGHT_INPUT_READY,
                ScreenshotCaptureLatencyStage.PREFLIGHT_ACQUIRED,
                ScreenshotCaptureLatencyBottleneck.PREFLIGHT_QUEUE
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.PREFLIGHT_ACQUIRED,
                ScreenshotCaptureLatencyStage.PREFLIGHT_COMPLETED,
                ScreenshotCaptureLatencyBottleneck.PREFLIGHT_OCR
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.PROMPT_ELIGIBLE,
                ScreenshotCaptureLatencyStage.OVERLAY_ATTACHED,
                ScreenshotCaptureLatencyBottleneck.OVERLAY_MOUNT
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.MODEL_IMAGE_STARTED,
                ScreenshotCaptureLatencyStage.MODEL_IMAGE_COMPLETED,
                ScreenshotCaptureLatencyBottleneck.MODEL_IMAGE
            ),
            duration(
                snapshot,
                ScreenshotCaptureLatencyStage.MODEL_IMAGE_COMPLETED,
                ScreenshotCaptureLatencyStage.TERMINAL_ATTACHED,
                ScreenshotCaptureLatencyBottleneck.TERMINAL_MOUNT
            )
        )
        return transitions.maxByOrNull { it.first }?.second
            ?: ScreenshotCaptureLatencyBottleneck.UNKNOWN
    }

    fun summary(outcome: String, nowMillis: Long = System.currentTimeMillis()): String {
        val snapshot = synchronized(lock) { timestamps.toMap() }
        val stages = ScreenshotCaptureLatencyStage.entries.joinToString(",") { stage ->
            val elapsed = snapshot[stage]?.minus(capturedAtMillis)
            "${stage.name}=${elapsed?.let { "${it}ms" } ?: "-"}"
        }
        return "captureKey=$captureKey source=$source outcome=$outcome " +
            "total=${(nowMillis - capturedAtMillis).coerceAtLeast(0L)}ms " +
            "bottleneck=${bottleneck()} stages=[$stages]"
    }

    private fun duration(
        snapshot: Map<ScreenshotCaptureLatencyStage, Long>,
        from: ScreenshotCaptureLatencyStage?,
        to: ScreenshotCaptureLatencyStage,
        bottleneck: ScreenshotCaptureLatencyBottleneck
    ): Pair<Long, ScreenshotCaptureLatencyBottleneck>? {
        val toMillis = snapshot[to] ?: return null
        val fromMillis = if (from == null) {
            capturedAtMillis
        } else {
            snapshot[from] ?: return null
        }
        return (toMillis - fromMillis).coerceAtLeast(0L) to bottleneck
    }
}
