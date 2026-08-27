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
 * 截图完成后用于“正在录入”提示的资格与硬截止窗口。
 *
 * 预判一旦确认交易结构就立即展示，不能为了“稳定”人为等待；进程被系统回收后，
 * Content URI Job 冷启动仍允许在有界窗口内识别平台并立即展示。
 * 完整 OCR 与入账可以继续运行，但超过硬截止后不再补弹迟到的“正在录入”。
 */
internal class ScreenshotProcessingFeedbackWindow(
    private val capturedAtMillis: Long,
    signalAtMillis: Long = capturedAtMillis,
    private val hardWindowMillis: Long = PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS
) {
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

    /** 预判命中后立即请求主线程挂载；终态最短可见时间负责防闪烁。 */
    @Synchronized
    fun reserveProcessingPresentationAtIfEligible(nowMillis: Long, isLikelyTransaction: Boolean): Long? {
        if (!isLikelyTransaction || processingReserved || nowMillis >= deadlineMillis) return null
        processingReserved = true
        return nowMillis
    }

    fun canStartPreflight(nowMillis: Long): Boolean = nowMillis < deadlineMillis

    fun remainingProbeMillis(nowMillis: Long): Long = (deadlineMillis - nowMillis).coerceAtLeast(0L)

    internal companion object {
        const val PROCESSING_FEEDBACK_HARD_WINDOW_MILLIS = 5_000L
        const val COLD_WAKE_PROBE_BUDGET_MILLIS = 3_000L
        // ColorOS 即使显示前台服务仍可能冻结进程，真实日志曾让 FileObserver 与
        // ContentObserver 延迟约 51 秒一起到达。迟到的当前截图仍应立刻预判；
        // 真正历史图片由启用水位线与增量发现游标排除。
        const val MAX_RECOVERABLE_SIGNAL_LATENCY_MILLIS = 5 * 60_000L
    }
}
