package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

internal object ScreenshotOverlaySchedule {
    fun delayMillis(presentationAtEpochMillis: Long, nowEpochMillis: Long): Long =
        (presentationAtEpochMillis - nowEpochMillis).coerceAtLeast(0L)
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
    private val windows = context.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private var pendingProcessing: Runnable? = null
    private var pendingProcessingKey: String? = null
    private var pendingTerminal: Runnable? = null
    private var activeCaptureKey: String? = null
    private var processingVisibleAtMillis: Long? = null
    private val removeLater = Runnable(::remove)

    fun show(decision: ScreenshotCaptureDecision, detail: String? = null, captureKey: String? = null) {
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            cancelPendingProcessing()
            val label = when (decision) {
                ScreenshotCaptureDecision.IGNORED -> return@post
                ScreenshotCaptureDecision.IMPORTED -> "南枫记已入账"
                ScreenshotCaptureDecision.DUPLICATE -> "南枫记已识别，重复记录未入账"
                ScreenshotCaptureDecision.REQUIRES_REVIEW -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "南枫记未自动入账：$it" }
                    ?: "南枫记已保存截图证据，未自动入账"
                ScreenshotCaptureDecision.REJECTED_PENDING -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "南枫记未入账：$it" }
                    ?: "南枫记未入账：交易仍在处理中"
                ScreenshotCaptureDecision.REJECTED_FAILURE -> detail
                    ?.takeIf(String::isNotBlank)
                    ?.let { "南枫记未入账：$it" }
                    ?: "南枫记未入账：交易失败或已取消"
            }
            showTerminalText(label, captureKey)
        }
    }

    fun showFailure(reason: String, captureKey: String? = null) {
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            cancelPendingProcessing()
            showTerminalText("南枫记未入账：$reason", captureKey)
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

    private fun scheduleProcessing(
        presentationAtMillis: Long,
        deadlineMillis: Long,
        trace: ProcessingTrace?
    ) {
        if (!Settings.canDrawOverlays(context)) {
            trace?.let { logProcessingFailed(it, "overlay_permission_missing") }
            return
        }
        handler.post {
            if (trace?.captureKey != null && trace.captureKey != activeCaptureKey) {
                cancelPendingTerminal()
            }
            if (pendingProcessing != null) {
                if (trace != null && trace.captureKey != pendingProcessingKey) {
                    cancelPendingProcessing()
                } else {
                    return@post
                }
            }
            if (System.currentTimeMillis() > deadlineMillis) {
                trace?.let { logProcessingFailed(it, "deadline_missed_before_schedule") }
                return@post
            }
            val showAt = presentationAtMillis.coerceAtMost(deadlineMillis)
            if (System.currentTimeMillis() >= showAt) {
                showProcessingNow(trace)
                return@post
            }
            pendingProcessingKey = trace?.captureKey
            pendingProcessing = Runnable {
                pendingProcessing = null
                pendingProcessingKey = null
                if (System.currentTimeMillis() <= deadlineMillis) {
                    showProcessingNow(trace)
                } else {
                    trace?.let { logProcessingFailed(it, "deadline_missed_on_main_thread") }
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
            if (!ScreenshotOverlaySessionPolicy.canDismiss(activeCaptureKey, captureKey) && pendingProcessingKey != captureKey) {
                return@post
            }
            cancelPendingProcessing()
            cancelPendingTerminal()
            handler.removeCallbacks(removeLater)
            remove()
        }
    }

    private fun showTerminalText(label: String, captureKey: String?) {
        cancelPendingTerminal()
        handler.removeCallbacks(removeLater)
        val delay = ScreenshotOverlaySessionPolicy.terminalDelayMillis(
            activeCaptureKey = activeCaptureKey,
            processingVisibleAtMillis = processingVisibleAtMillis,
            requestedCaptureKey = captureKey,
            nowMillis = System.currentTimeMillis()
        )
        if (delay <= 0L) {
            showText(label, 4_500, captureKey = captureKey, processing = false)
        } else {
            pendingTerminal = Runnable {
                pendingTerminal = null
                showText(label, 4_500, captureKey = captureKey, processing = false)
            }.also { handler.postDelayed(it, delay) }
        }
    }

    private fun showText(
        label: String,
        durationMillis: Long,
        captureKey: String? = null,
        processing: Boolean = false,
        onVisible: ((reusedView: Boolean) -> Unit)? = null,
        onFailure: ((Throwable) -> Unit)? = null
    ) {
        handler.removeCallbacks(removeLater)
        activeCaptureKey = captureKey
        processingVisibleAtMillis = if (processing) System.currentTimeMillis() else null
        view?.let { existing ->
            existing.text = label
            handler.postDelayed(removeLater, durationMillis)
            onVisible?.invoke(true)
            return
        }
        val overlay = TextView(context).apply {
            text = label; setTextColor(Color.WHITE); textSize = 15f; setPadding(48, 30, 48, 30)
            background = GradientDrawable().apply { setColor(Color.rgb(36, 52, 75)); cornerRadius = 42f }
        }
        val params = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = 240
        }
        runCatching { windows.addView(overlay, params) }.onSuccess {
            view = overlay
            handler.postDelayed(removeLater, durationMillis)
            onVisible?.invoke(false)
        }.onFailure { error ->
            Log.e(TAG, "overlay_failed label=$label type=${error::class.java.simpleName}", error)
            onFailure?.invoke(error)
        }
    }

    private fun showProcessingNow(trace: ProcessingTrace? = null) {
        if (trace != null && System.currentTimeMillis() > trace.deadlineMillis) {
            logProcessingFailed(trace, "deadline_missed_before_attach")
            return
        }
        // A terminal message queued for an older screenshot must never replace the
        // processing prompt of a newer screenshot after it has become visible.
        cancelPendingTerminal()
        showText(
            label = "南枫记正在录入消费记录…",
            durationMillis = 8_000,
            captureKey = trace?.captureKey,
            processing = true,
            onVisible = trace?.let { current ->
                { reusedView -> logProcessingAttached(current, reusedView) }
            },
            onFailure = trace?.let { current ->
                { error -> logProcessingFailed(current, "add_view_failed", error) }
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

    private fun cancelPendingProcessing() {
        pendingProcessing?.let(handler::removeCallbacks)
        pendingProcessing = null
        pendingProcessingKey = null
    }
    private fun cancelPendingTerminal() {
        pendingTerminal?.let(handler::removeCallbacks)
        pendingTerminal = null
    }

    private fun remove() {
        view?.let { runCatching { windows.removeViewImmediate(it) } }
        view = null
        activeCaptureKey = null
        processingVisibleAtMillis = null
    }

    private companion object {
        const val TAG = "NanfengScreenshot"
    }
}

internal object ScreenshotOverlaySessionPolicy {
    private const val MIN_PROCESSING_VISIBLE_MILLIS = 1_200L

    fun canDismiss(activeCaptureKey: String?, requestedCaptureKey: String?): Boolean =
        requestedCaptureKey == null || activeCaptureKey == requestedCaptureKey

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
