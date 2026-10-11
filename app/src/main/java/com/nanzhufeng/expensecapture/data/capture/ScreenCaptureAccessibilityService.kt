package com.nanzhufeng.expensecapture.data.capture

import com.nanzhufeng.expensecapture.feedback.AccessibilityIslandBridge
import kotlinx.coroutines.*
import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi

/** System-bound active capture. Window access is restricted to an explicit shortcut session. */
@RequiresApi(34)
class ScreenCaptureAccessibilityService : AccessibilityService() {
    private val probe get() = (application as ShortcutProbeOwner).shortcutProbe
    private val handler = Handler(Looper.getMainLooper())
    private val callbacks = mutableMapOf<AccessibilityButtonController, AccessibilityButtonController.AccessibilityButtonCallback>()
    private var listening = false
    private var active = false
    private var connectionToken: Long? = null
    private var feedbackJob: Job? = null
    private var captureJob: Job? = null
    private var captureEpoch = 0L
    private val captureIsland by lazy { com.nanzhufeng.expensecapture.feedback.DynamicIslandWindow(this) }
    private val captureOwner = Any()
    private val settingsNavigator by lazy { CaptureSettingsNavigator(this) }

    private fun cancelCapture() {
        captureEpoch++
        captureJob?.cancel()
        if (probe.state.value.captureBusy) probe.captureStatus(false, "采集已取消")
        captureIsland.close()
    }

    private fun startCapture(displayId: Int, expectedTarget: WindowCaptureTarget? = null) {
        val app = application as? OneShotCaptureOwner ?: return
        if (captureJob?.isActive == true) return
        probe.captureAccepted()
        val epoch = ++captureEpoch
        val canCommit = { active && captureEpoch == epoch && probe.state.value.enabled && probe.state.value.consentAccepted }
        captureJob = feedbackScope.launch {
            try {
                probe.captureStatus(true, "采集中")
                captureIsland.show(captureOwner, com.nanzhufeng.expensecapture.feedback.CaptureIslandFeedback.processing(
                    CaptureProcessingStage.SAVING_EVIDENCE, ::cancelCapture), durationMillis = 0)
                val capturedAt = System.currentTimeMillis()
                val bytes = AccessibilityWindowCapture(this@ScreenCaptureAccessibilityService).capture(displayId, expectedTarget)
                probe.windowCaptured()
                ensureActive()
                val result = app.oneShotCaptureProcessor.process(bytes, capturedAt,
                    onStage = { stage -> withContext(Dispatchers.Main.immediate) {
                        if (canCommit()) {
                            val notice = com.nanzhufeng.expensecapture.feedback.CaptureIslandFeedback.processing(stage, ::cancelCapture)
                            probe.captureStatus(true, notice.title)
                            captureIsland.show(captureOwner, notice, durationMillis = 0)
                        }
                    } }, canCommit = canCommit)
                ensureActive()
                val message = when (result.decision) {
                    com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.IMPORTED -> "录入成功"
                    com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.DUPLICATE -> "已记录"
                    com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.REQUIRES_REVIEW -> "人工核对"
                    else -> "未识别到交易"
                }
                probe.captureStatus(false, message)
                if (result.reviewTaskKey != null) {
                    captureIsland.close()
                    app.presentOneShotReview(result.reviewTaskKey, result.userFacingReason)
                } else {
                    captureIsland.show(captureOwner, com.nanzhufeng.expensecapture.feedback.CaptureIslandFeedback.completed(
                        result, edit = { id ->
                            captureIsland.dismiss(captureOwner)
                            startActivity(android.content.Intent(this@ScreenCaptureAccessibilityService,
                                com.nanzhufeng.expensecapture.MainActivity::class.java)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                .putExtra(com.nanzhufeng.expensecapture.MainActivity.EXTRA_CAPTURE_EXPENSE_ID, id))
                        }, dismiss = { captureIsland.dismiss(captureOwner) }))
                }
            } catch (cancelled: CancellationException) {
                if (captureEpoch == epoch) probe.captureStatus(false, "采集已取消")
                throw cancelled
            } catch (error: Exception) {
                val message = error.message?.takeIf { it.length <= 24 } ?: "采集未完成，请重试"
                probe.captureStatus(false, message)
                captureIsland.show(captureOwner, com.nanzhufeng.expensecapture.feedback.IslandNotice(message,
                    detail = message, kind = com.nanzhufeng.expensecapture.feedback.IslandKind.ERROR,
                    compactOnly = true, expandable = true,
                    actions = listOf(com.nanzhufeng.expensecapture.feedback.IslandAction("收起") { captureIsland.dismiss(captureOwner) })))
            } finally {
                if (captureEpoch == epoch) probe.captureStatus(false, probe.state.value.lastCaptureMessage ?: "采集已结束")
            }
        }
    }
    private val feedbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val displayManager get() = getSystemService(DisplayManager::class.java)
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshControllers()
        override fun onDisplayRemoved(displayId: Int) = refreshControllers()
        override fun onDisplayChanged(displayId: Int) = refreshControllers()
    }

    public override fun onServiceConnected() {
        super.onServiceConnected()
        active = true
        ObservedCaptureConnection.connect(this, ObservedCaptureGate(
            now = android.os.SystemClock::uptimeMillis,
            target = {
                if (!active || !probe.state.value.enabled || !probe.state.value.consentAccepted) null
                else runCatching { AccessibilityWindowCapture(this).target(android.view.Display.DEFAULT_DISPLAY) }
                    .getOrNull()?.takeIf { it.rotation == android.view.Surface.ROTATION_0 }
            },
            capture = { target ->
                // The isolated shell backend is portrait/default-display only until geometry QA.
                if (application !is OneShotCaptureOwner || captureJob?.isActive == true) false
                else triggerCapture(target.displayId, "observed-gesture", target)
            },
        ))
        CaptureSettingsNavigation.connect(settingsNavigator)
        AccessibilityIslandBridge.connect(this) {
            active && probe.state.value.enabled && probe.state.value.consentAccepted
        }
        feedbackJob?.cancel()
        feedbackJob = feedbackScope.launch {
            probe.state.collect { state ->
                if (!state.enabled || !state.consentAccepted) {
                    cancelCapture()
                    AccessibilityIslandBridge.dismissWindows(this@ScreenCaptureAccessibilityService)
                }
            }
        }
        if (!listening) {
            displayManager.registerDisplayListener(displayListener, handler)
            listening = true
        }
        refreshControllers(force = true)
    }

    private fun triggerCapture(displayId: Int, origin: String, expectedTarget: WindowCaptureTarget? = null): Boolean {
        val token = connectionToken ?: return false
        if (!active || !probe.onShortcut(token, displayId, System.currentTimeMillis())) return false
        android.util.Log.i("NanfengOneShot", "$origin display=$displayId count=${probe.state.value.callbackCount}")
        feedback()
        startCapture(displayId, expectedTarget)
        return true
    }

    private fun refreshControllers(force: Boolean = false) {
        if (!active) return
        try {
            // Public display IDs are diagnostic facts, not assumptions about inner/outer screens.
            // P0 never captures any display. P1 must validate the target window separately.
            val displays = displayManager.displays.filter { it.isValid }
            val controllers = displays.associate { it.displayId to getAccessibilityButtonController(it.displayId) }
            val snapshots = displays.map { display ->
                ShortcutProbeDisplay(display.displayId, display.mode.physicalWidth,
                    display.mode.physicalHeight, display.rotation, display.state,
                    controllers.getValue(display.displayId).isAccessibilityButtonAvailable)
            }
            if (!force && probe.state.value.connected && snapshots == probe.state.value.displays) return
            unregisterCallbacks()
            val token = probe.connect(snapshots)
            connectionToken = token
            controllers.forEach { (displayId, controller) ->
                val callback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
                    override fun onClicked(controller: AccessibilityButtonController) {
                        triggerCapture(displayId, "system-shortcut")
                    }
                    override fun onAvailabilityChanged(controller: AccessibilityButtonController, available: Boolean) {
                        probe.availability(token, displayId, available)
                    }
                }
                // Register even when availability is initially false.
                controller.registerAccessibilityButtonCallback(callback, handler)
                callbacks[controller] = callback
            }
        } catch (_: RuntimeException) {
            unregisterCallbacks()
            probe.disconnect(issue = true)
        }
    }

    private fun feedback() {
        if (Settings.System.getInt(contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
        // No View/overlay is created just to vibrate. USAGE_TOUCH respects platform haptic policy.
        runCatching {
            getSystemService(Vibrator::class.java)?.vibrate(
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK),
                VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build()
            )
        }
    }

    private fun unregisterCallbacks() {
        callbacks.forEach { (controller, callback) ->
            runCatching { controller.unregisterAccessibilityButtonCallback(callback) }
        }
        callbacks.clear()
        connectionToken = null
        probe.disconnect()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        // This interrupts feedback, not the system binding. A new onServiceConnected
        // callback is not guaranteed; keep listening for the next explicit shortcut.
        cancelCapture()
        AccessibilityIslandBridge.dismissWindows(this)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        feedbackScope.cancel()
        super.onDestroy()
    }

    override fun dump(fd: java.io.FileDescriptor, writer: java.io.PrintWriter, args: Array<out String>) {
        val state = probe.state.value
        writer.println("oneShot connected=${state.connected} enabled=${state.enabled} consent=${state.consentAccepted}")
        writer.println("callbacks=${state.callbackCount} busy=${state.captureBusy} result=${state.lastCaptureMessage}")
        writer.println("accepted=${state.captureAcceptedCount} windowCaptured=${state.capturedWindowCount}")
        writer.println("input=system-shortcut-only")
        writer.println(settingsNavigator.diagnosticSummary())
    }

    private fun disconnect() {
        active = false
        ObservedCaptureConnection.disconnect(this)
        CaptureSettingsNavigation.disconnect(settingsNavigator)
        cancelCapture()
        feedbackJob?.cancel()
        AccessibilityIslandBridge.disconnect(this)
        if (listening) {
            displayManager.unregisterDisplayListener(displayListener)
            listening = false
        }
        unregisterCallbacks()
    }
}
