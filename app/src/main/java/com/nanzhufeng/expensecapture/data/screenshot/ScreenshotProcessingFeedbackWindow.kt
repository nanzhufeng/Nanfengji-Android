package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 系统事件是主入口，短周期补扫只负责修复 OEM 丢事件。
 *
 * 补扫必须明显早于 5 秒首提示截止，不能让“兜底发现截图”和“提示已超时”
 * 使用同一个周期。
 */
internal object ScreenshotCaptureLatencyPolicy {
    const val FALLBACK_SCAN_INTERVAL_MILLIS = 1_500L
    const val MAX_PREFLIGHT_OCR_MILLIS = 2_500L
}

/**
 * 截图完成后用于“正在录入”提示的目标时间与硬截止窗口。
 *
 * 常驻观察器命中时尽量在 0.8 秒内稳定展示；进程被系统回收后，Content URI Job
 * 冷启动可能晚于 0.8 秒，因此仍允许在 5 秒硬截止前识别平台并立即展示。
 * 完整 OCR 与入账可以继续运行，但超过硬截止后不再补弹迟到的“正在录入”。
 */
internal class ScreenshotProcessingFeedbackWindow(
    private val capturedAtMillis: Long,
    signalAtMillis: Long = capturedAtMillis,
    private val targetMillis: Long = PROCESSING_FEEDBACK_TARGET_MILLIS,
    private val hardWindowMillis: Long = PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS
) {
    private val targetPresentationMillis: Long = capturedAtMillis + targetMillis
    private val captureDeadlineMillis = capturedAtMillis + hardWindowMillis
    private val coldWakeDeadlineMillis = if (
        signalAtMillis >= capturedAtMillis &&
        signalAtMillis - capturedAtMillis <= MAX_RECOVERABLE_SIGNAL_LATENCY_MILLIS
    ) {
        signalAtMillis + COLD_WAKE_PROBE_BUDGET_MILLIS
    } else {
        captureDeadlineMillis
    }
    val deadlineMillis: Long = maxOf(captureDeadlineMillis, coldWakeDeadlineMillis)

    private var processingReserved = false

    @Synchronized
    fun reserveProcessingDelayIfEligible(nowMillis: Long, isLikelyTransaction: Boolean): Long? {
        if (!isLikelyTransaction || processingReserved || nowMillis >= deadlineMillis) return null
        processingReserved = true
        return deadlineMillis - nowMillis
    }

    /**
     * 预判命中时为主线程展示留出极小余量，避免刚好在截止点排队而被下一帧丢弃。
     * 展示仍只允许发生在 0.8 秒窗口内。
     */
    @Synchronized
    fun reserveProcessingPresentationAtIfEligible(nowMillis: Long, isLikelyTransaction: Boolean): Long? {
        if (!isLikelyTransaction || processingReserved || nowMillis >= deadlineMillis) return null
        processingReserved = true
        return maxOf(nowMillis, targetPresentationMillis)
    }

    fun canStartPreflight(nowMillis: Long): Boolean = nowMillis < deadlineMillis

    fun remainingProbeMillis(nowMillis: Long): Long = (deadlineMillis - nowMillis).coerceAtLeast(0L)

    internal companion object {
        const val PROCESSING_FEEDBACK_TARGET_MILLIS = 800L
        const val PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS = 5_000L
        const val COLD_WAKE_PROBE_BUDGET_MILLIS = 3_000L
        // ColorOS 即使显示前台服务仍可能冻结进程，真实日志曾让 FileObserver 与
        // ContentObserver 延迟约 51 秒一起到达。迟到的当前截图仍应立刻预判；
        // 真正历史图片由启用水位线与增量发现游标排除。
        const val MAX_RECOVERABLE_SIGNAL_LATENCY_MILLIS = 5 * 60_000L
    }
}
