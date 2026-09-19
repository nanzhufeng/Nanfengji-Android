package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.feedback.DynamicIslandWindow
import com.nanzhufeng.expensecapture.feedback.IslandKind
import com.nanzhufeng.expensecapture.feedback.IslandNotice
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred

internal object ScreenshotOverlaySchedule {
    fun delayMillis(presentationAtEpochMillis: Long, nowEpochMillis: Long): Long =
        (presentationAtEpochMillis - nowEpochMillis).coerceAtLeast(0L)
}

internal object ScreenshotOverlayPresentationPolicy {
    fun canAttach(nowMillis: Long, deadlineMillis: Long, requestActive: Boolean): Boolean =
        requestActive && nowMillis < deadlineMillis
}

class ScreenshotCaptureOverlay(private val context: Context) {
    private data class ProcessingTrace(
        val captureKey: String,
        val source: ScreenshotFeedbackSource,
        val capturedAtMillis: Long,
        val signalAtMillis: Long,
        val deadlineMillis: Long
    )

    private val handler = Handler(Looper.getMainLooper())
    private val island = DynamicIslandWindow.overlay(context)
    private val islandOwner = Any()
    private var rendered = false
    private var pendingProcessing: Runnable? = null
    private var pendingProcessingKey: String? = null
    private var pendingProcessingResult: ((Boolean) -> Unit)? = null
    private var pendingTerminal: Runnable? = null
    private var pendingTerminalKey: String? = null
    private var pendingTerminalResult: ((Boolean) -> Unit)? = null
    private var activeCaptureKey: String? = null
    private var processingVisibleAtMillis: Long? = null
    private val removeLater = Runnable(::remove)

    fun show(decision: ScreenshotCaptureDecision, detail: String? = null, captureKey: String? = null) {
        enqueueTerminal(decision, detail, captureKey)
    }

    internal suspend fun showAndAwait(
        decision: ScreenshotCaptureDecision,
        detail: String? = null,
        captureKey: String? = null
    ): Boolean {
        val attached = CompletableDeferred<Boolean>()
        val requestActive = AtomicBoolean(true)
        enqueueTerminal(decision, detail, captureKey, requestActive = requestActive::get) { success ->
            attached.complete(success)
        }
        return try {
            attached.await()
        } finally {
            requestActive.set(false)
        }
    }

    private fun enqueueTerminal(
        decision: ScreenshotCaptureDecision,
        detail: String?,
        captureKey: String?,
        requestActive: () -> Boolean = { true },
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (!Settings.canDrawOverlays(context)) {
            onResult?.invoke(false)
            return
        }
        handler.post {
            if (!requestActive()) {
                onResult?.invoke(false)
                return@post
            }
            if (!ScreenshotOverlaySessionPolicy.canPresentTerminal(
                    activeCaptureKey = activeCaptureKey,
                    pendingProcessingKey = pendingProcessingKey,
                    requestedCaptureKey = captureKey
                )
            ) {
                Log.i(TAG, "terminal_ignored captureKey=${captureKey.orEmpty()} active=${activeCaptureKey.orEmpty()} pending=${pendingProcessingKey.orEmpty()}")
                onResult?.invoke(false)
                return@post
            }
            cancelPendingProcessing(captureKey)
            val label = when (decision) {
                ScreenshotCaptureDecision.IGNORED -> {
                    onResult?.invoke(false)
                    return@post
                }
                ScreenshotCaptureDecision.IMPORTED -> "已成功入账"
                ScreenshotCaptureDecision.DUPLICATE -> "已识别同一笔交易，不重复入账"
                ScreenshotCaptureDecision.REQUIRES_REVIEW -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "待核对：$it" }
                    ?: "采集证据已保存，待核对"
                ScreenshotCaptureDecision.REJECTED_PENDING -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "未入账：$it" }
                    ?: "未入账：交易仍在处理中"
                ScreenshotCaptureDecision.REJECTED_FAILURE -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "未入账：$it" }
                    ?: "未入账：交易失败或已取消"
            }
            showTerminalText(label, captureKey, decision.name, requestActive, onResult)
        }
    }

    fun showFailure(reason: String, captureKey: String? = null) {
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            if (!ScreenshotOverlaySessionPolicy.canPresentTerminal(
                    activeCaptureKey = activeCaptureKey,
                    pendingProcessingKey = pendingProcessingKey,
                    requestedCaptureKey = captureKey
                )
            ) {
                Log.i(TAG, "terminal_ignored captureKey=${captureKey.orEmpty()} active=${activeCaptureKey.orEmpty()} pending=${pendingProcessingKey.orEmpty()}")
                return@post
            }
            cancelPendingProcessing(captureKey)
            showTerminalText("未入账：$reason", captureKey, "FAILURE")
        }
    }

    fun showProcessing() {
        if (!Settings.canDrawOverlays(context)) return
        handler.post { showProcessingNow() }
    }

    fun showProcessingAfterDelay(delayMillis: Long) {
        showProcessingAt(System.currentTimeMillis() + delayMillis.coerceAtLeast(0L))
    }

    /** 仅在绝对截止点尚未错过时显示，不能因为主线程稍晚执行而补弹迟到提示。 */
    fun showProcessingAt(deadlineMillis: Long) = showProcessingAt(deadlineMillis, deadlineMillis)

    fun showProcessingAt(presentationAtMillis: Long, deadlineMillis: Long) {
        scheduleProcessing(presentationAtMillis, deadlineMillis, trace = null)
    }

    internal fun showProcessingAt(
        signal: ScreenshotFeedbackSignal,
        presentationAtMillis: Long,
        deadlineMillis: Long
    ) {
        val trace = ProcessingTrace(
            captureKey = signal.captureKey,
            source = signal.source,
            capturedAtMillis = signal.capturedAtMillis ?: signal.signalAtMillis,
            signalAtMillis = signal.signalAtMillis,
            deadlineMillis = deadlineMillis
        )
        scheduleProcessing(presentationAtMillis, deadlineMillis, trace)
    }

    internal suspend fun showProcessingAtAndAwait(
        signal: ScreenshotFeedbackSignal,
        presentationAtMillis: Long,
        deadlineMillis: Long
    ): Boolean {
        val attached = CompletableDeferred<Boolean>()
        val requestActive = AtomicBoolean(true)
        val trace = ProcessingTrace(
            captureKey = signal.captureKey,
            source = signal.source,
            capturedAtMillis = signal.capturedAtMillis ?: signal.signalAtMillis,
            signalAtMillis = signal.signalAtMillis,
            deadlineMillis = deadlineMillis
        )
        scheduleProcessing(
            presentationAtMillis = presentationAtMillis,
            deadlineMillis = deadlineMillis,
            trace = trace,
            requestActive = requestActive::get
        ) { success ->
            attached.complete(success)
        }
        return try {
            attached.await()
        } finally {
            // 协调器超时或取消后，主线程队列中的旧请求必须立即失效，不能迟到补弹。
            requestActive.set(false)
        }
    }

    internal suspend fun showProcessingNowAndAwait(signal: ScreenshotFeedbackSignal): Boolean {
        val nowMillis = System.currentTimeMillis()
        return showProcessingAtAndAwait(
            signal = signal,
            presentationAtMillis = nowMillis,
            deadlineMillis = nowMillis + PROCESSING_ATTACH_GRACE_MILLIS
        )
    }

    private fun scheduleProcessing(
        presentationAtMillis: Long,
        deadlineMillis: Long,
        trace: ProcessingTrace?,
        requestActive: (() -> Boolean)? = null,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (!Settings.canDrawOverlays(context)) {
            trace?.let { logProcessingFailed(it, "overlay_permission_missing") }
            onResult?.invoke(false)
            return
        }
        handler.post {
            if (
                !ScreenshotOverlayPresentationPolicy.canAttach(
                    nowMillis = System.currentTimeMillis(),
                    deadlineMillis = deadlineMillis,
                    requestActive = requestActive?.invoke() != false
                )
            ) {
                onResult?.invoke(false)
                return@post
            }
            if (trace?.captureKey != null && trace.captureKey != activeCaptureKey) {
                cancelPendingTerminal()
            }
            if (pendingProcessing != null) {
                if (trace != null && trace.captureKey != pendingProcessingKey) {
                    cancelPendingProcessing()
                } else {
                    onResult?.invoke(false)
                    return@post
                }
            }
            val showAt = presentationAtMillis.coerceAtMost(deadlineMillis)
            if (System.currentTimeMillis() >= showAt) {
                showProcessingNow(trace, onResult, requestActive)
                return@post
            }
            pendingProcessingKey = trace?.captureKey
            pendingProcessingResult = onResult
            pendingProcessing = Runnable {
                pendingProcessing = null
                pendingProcessingKey = null
                val scheduledResult = pendingProcessingResult
                pendingProcessingResult = null
                if (
                    ScreenshotOverlayPresentationPolicy.canAttach(
                        nowMillis = System.currentTimeMillis(),
                        deadlineMillis = deadlineMillis,
                        requestActive = requestActive?.invoke() != false
                    )
                ) {
                    showProcessingNow(trace, scheduledResult, requestActive)
                } else {
                    trace?.let { logProcessingFailed(it, "deadline_missed_on_main_thread") }
                    scheduledResult?.invoke(false)
                }
            }.also { runnable ->
                handler.postDelayed(
                    runnable,
                    ScreenshotOverlaySchedule.delayMillis(
                        presentationAtEpochMillis = showAt,
                        nowEpochMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun dismiss(captureKey: String? = null) {
        handler.post {
            if (
                !ScreenshotOverlaySessionPolicy.canDismiss(activeCaptureKey, captureKey) &&
                pendingProcessingKey != captureKey &&
                pendingTerminalKey != captureKey
            ) {
                return@post
            }
            cancelPendingProcessing()
            cancelPendingTerminal()
            handler.removeCallbacks(removeLater)
            remove()
        }
    }

    private fun showTerminalText(
        label: String,
        captureKey: String?,
        terminalKind: String,
        requestActive: () -> Boolean = { true },
        onResult: ((Boolean) -> Unit)? = null
    ) {
        cancelPendingTerminal()
        // Keep the processing safety timeout until the terminal actually attaches.
        // A cancelled delayed request must not leave an immortal processing island.
        val delay = ScreenshotOverlaySessionPolicy.terminalDelayMillis(
            activeCaptureKey = activeCaptureKey,
            processingVisibleAtMillis = processingVisibleAtMillis,
            requestedCaptureKey = captureKey,
            nowMillis = System.currentTimeMillis()
        )
        if (delay <= 0L) {
            showTerminalNow(label, captureKey, terminalKind, requestActive, onResult)
        } else {
            pendingTerminalKey = captureKey
            pendingTerminalResult = onResult
            pendingTerminal = Runnable {
                pendingTerminal = null
                pendingTerminalKey = null
                val scheduledResult = pendingTerminalResult
                pendingTerminalResult = null
                showTerminalNow(label, captureKey, terminalKind, requestActive, scheduledResult)
            }.also { handler.postDelayed(it, delay) }
        }
    }

    private fun showTerminalNow(
        label: String,
        captureKey: String?,
        terminalKind: String,
        requestActive: () -> Boolean = { true },
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (!requestActive()) {
            onResult?.invoke(false)
            return
        }
        showText(
            label = label,
            kind = when (terminalKind) {
                "IMPORTED" -> IslandKind.SUCCESS
                "DUPLICATE" -> IslandKind.DUPLICATE
                "REQUIRES_REVIEW" -> IslandKind.REVIEW
                else -> IslandKind.ERROR
            },
            durationMillis = if (terminalKind == "IMPORTED" || terminalKind == "DUPLICATE") 3_200 else 6_000,
            captureKey = captureKey,
            processing = false,
            onVisible = { reusedView ->
                Log.i(
                    TAG,
                    "terminal_attached captureKey=${captureKey.orEmpty()} kind=$terminalKind " +
                        "attachedAt=${System.currentTimeMillis()} reusedView=$reusedView"
                )
                onResult?.invoke(true)
            },
            onFailure = { error ->
                Log.e(
                    TAG,
                    "terminal_failed captureKey=${captureKey.orEmpty()} kind=$terminalKind " +
                        "type=${error::class.java.simpleName}",
                    error
                )
                onResult?.invoke(false)
            }
        )
    }

    private fun showText(
        label: String,
        durationMillis: Long,
        captureKey: String? = null,
        processing: Boolean = false,
        kind: IslandKind = if (processing) IslandKind.PROCESSING else IslandKind.INFO,
        onVisible: ((reusedView: Boolean) -> Unit)? = null,
        onFailure: ((Throwable) -> Unit)? = null
    ) {
        handler.removeCallbacks(removeLater)
        val reused = rendered
        val notice = IslandNotice(
            title = if (label.length <= 24) label else when (kind) {
                IslandKind.REVIEW -> "需要核对"
                IslandKind.ERROR -> "暂未入账"
                else -> "一键采集"
            },
            detail = if (label.length > 24) label else null,
            kind = kind,
            compactOnly = true
        )
        if (island.show(islandOwner, notice, durationMillis = 0)) {
            rendered = true
            commitVisibleSession(captureKey, processing)
            handler.postDelayed(removeLater, durationMillis)
            onVisible?.invoke(reused)
        } else {
            onFailure?.invoke(IllegalStateException("顶部提示无法挂载，请检查悬浮提示权限"))
        }
    }

    private fun commitVisibleSession(captureKey: String?, processing: Boolean) {
        activeCaptureKey = captureKey
        processingVisibleAtMillis = if (processing) System.currentTimeMillis() else null
    }

    private fun showProcessingNow(
        trace: ProcessingTrace? = null,
        onResult: ((Boolean) -> Unit)? = null,
        requestActive: (() -> Boolean)? = null
    ) {
        if (
            trace != null && !ScreenshotOverlayPresentationPolicy.canAttach(
                nowMillis = System.currentTimeMillis(),
                deadlineMillis = trace.deadlineMillis,
                requestActive = requestActive?.invoke() != false
            )
        ) {
            logProcessingFailed(trace, "deadline_missed_before_attach")
            onResult?.invoke(false)
            return
        }
        // A terminal message queued for an older screenshot must never replace the
        // processing prompt of a newer screenshot after it has become visible.
        cancelPendingTerminal()
        showText(
            label = "正在识别交易",
            // 处理中提示必须由同一截图的终态接管；若 OCR、模型或系统任务卡住，
            // 也不能长时间霸占屏幕。
            durationMillis = ScreenshotOverlaySessionPolicy.processingSafetyTimeoutMillis(),
            captureKey = trace?.captureKey,
            processing = true,
            onVisible = { reusedView ->
                trace?.let { current -> logProcessingAttached(current, reusedView) }
                onResult?.invoke(true)
            },
            onFailure = { error ->
                trace?.let { current -> logProcessingFailed(current, "add_view_failed", error) }
                onResult?.invoke(false)
            }
        )
    }

    private fun logProcessingAttached(trace: ProcessingTrace, reusedView: Boolean) {
        val attachedAtMillis = System.currentTimeMillis()
        Log.i(
            TAG,
            "overlay_attached captureKey=${trace.captureKey} source=${trace.source} " +
                "attachedAt=$attachedAtMillis captureElapsed=${attachedAtMillis - trace.capturedAtMillis} " +
                "signalElapsed=${attachedAtMillis - trace.signalAtMillis} reusedView=$reusedView"
        )
    }

    private fun logProcessingFailed(
        trace: ProcessingTrace,
        reason: String,
        error: Throwable? = null
    ) {
        val failedAtMillis = System.currentTimeMillis()
        Log.w(
            TAG,
            "overlay_failed captureKey=${trace.captureKey} source=${trace.source} reason=$reason " +
                "failedAt=$failedAtMillis captureElapsed=${failedAtMillis - trace.capturedAtMillis} " +
                "signalElapsed=${failedAtMillis - trace.signalAtMillis} " +
                "type=${error?.javaClass?.simpleName.orEmpty()}"
        )
    }

    private fun cancelPendingProcessing(requestedCaptureKey: String? = null) {
        if (
            requestedCaptureKey != null &&
            pendingProcessingKey != null &&
            pendingProcessingKey != requestedCaptureKey
        ) {
            return
        }
        pendingProcessing?.let(handler::removeCallbacks)
        pendingProcessing = null
        pendingProcessingKey = null
        pendingProcessingResult?.invoke(false)
        pendingProcessingResult = null
    }
    private fun cancelPendingTerminal() {
        pendingTerminal?.let(handler::removeCallbacks)
        pendingTerminal = null
        pendingTerminalKey = null
        pendingTerminalResult?.invoke(false)
        pendingTerminalResult = null
    }

    private fun remove() {
        island.dismiss(islandOwner)
        rendered = false
        activeCaptureKey = null
        processingVisibleAtMillis = null
    }

    private companion object {
        const val TAG = "NanfengScreenshot"
        const val PROCESSING_ATTACH_GRACE_MILLIS = 5_000L
    }
}

internal object ScreenshotOverlaySessionPolicy {
    private const val MIN_PROCESSING_VISIBLE_MILLIS = 1_200L
    private const val PROCESSING_SAFETY_TIMEOUT_MILLIS = 8_000L

    fun processingSafetyTimeoutMillis(): Long = PROCESSING_SAFETY_TIMEOUT_MILLIS

    fun canDismiss(activeCaptureKey: String?, requestedCaptureKey: String?): Boolean =
        requestedCaptureKey == null || activeCaptureKey == requestedCaptureKey

    fun canPresentTerminal(
        activeCaptureKey: String?,
        pendingProcessingKey: String?,
        requestedCaptureKey: String?
    ): Boolean {
        if (requestedCaptureKey == null) return true
        if (pendingProcessingKey != null && pendingProcessingKey != requestedCaptureKey) return false
        return activeCaptureKey == null || activeCaptureKey == requestedCaptureKey
    }

    fun terminalDelayMillis(
        activeCaptureKey: String?,
        processingVisibleAtMillis: Long?,
        requestedCaptureKey: String?,
        nowMillis: Long
    ): Long {
        if (activeCaptureKey != requestedCaptureKey || processingVisibleAtMillis == null) return 0L
        return (processingVisibleAtMillis + MIN_PROCESSING_VISIBLE_MILLIS - nowMillis).coerceAtLeast(0L)
    }
}
