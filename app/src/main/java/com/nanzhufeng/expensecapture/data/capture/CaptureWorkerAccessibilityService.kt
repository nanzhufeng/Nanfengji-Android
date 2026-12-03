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
class CaptureWorkerAccessibilityService : AccessibilityService() {
    private fun recordDiagnostic(event: CaptureServiceEvent) {
        runCatching {
            (application as? com.nanzhufeng.expensecapture.ExpenseCaptureApplication)?.captureServiceDiagnostics?.record(event)
        }
    }
    private val probe get() = (application as ShortcutProbeOwner).shortcutProbe
    private val handler = Handler(Looper.getMainLooper())
    private val callbacks = mutableMapOf<AccessibilityButtonController, AccessibilityButtonController.AccessibilityButtonCallback>()
    private var listening = false
    private var active = false
    private var connectionToken: Long? = null
    private var recoveryAttempt = 0
    private var recoveryPending = false
    private var controllerFailureAt: Long? = null
    private var controllerFailure: String? = null
    private var receivedShortcuts = 0
    private var lastShortcutAt: Long? = null
    private var lastShortcutDecision = "none"
    private val recoverControllers = Runnable {
        recoveryPending = false
        if (active && probe.state.value.enabled && probe.state.value.consentAccepted) {
            recoveryAttempt++
            refreshControllers(force = true)
        }
    }
    private var feedbackJob: Job? = null
    private var captureJob: Job? = null
    private var captureEpoch = 0L
    private var foregroundRevision = 0L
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
        val revision = foregroundRevision
        val canCommit = { active && captureEpoch == epoch && probe.state.value.enabled && probe.state.value.consentAccepted &&
            readCaptureSystemAccess(this).serviceEnabled == true }
        captureJob = feedbackScope.launch {
            try {
                probe.captureStatus(true, "采集中")
                val adapter = AccessibilityWindowCapture(this@CaptureWorkerAccessibilityService)
                var missingWindow: MissingApplicationWindow? = null
                val initialTarget = try { adapter.target(displayId) } catch (missing: MissingApplicationWindow) {
                    missingWindow = missing
                    null
                }
                // Lock the actual target before the NoDisplay shortcut returns to the source Activity.
                check(expectedTarget == null || initialTarget == expectedTarget) { "页面已变化，请重试" }
                captureIsland.close()
                delay(120)
                ensureActive()
                check(canCommit()) { "采集已取消" }
                val captureStarted = System.nanoTime()
                val capturedAt = System.currentTimeMillis()
                val bytes = if (initialTarget != null) {
                    // A normal Activity resume event is not a target change. Compare window facts instead.
                    adapter.capture(displayId, initialTarget)
                } else {
                    // Only a target missing at the initial snapshot may use the single-screen path.
                    adapter.captureCurrentScreen(checkNotNull(missingWindow).request) {
                        canCommit() && foregroundRevision == revision
                    }
                }
                android.util.Log.i("NanfengCaptureTiming", "stage=window_capture durationMs=${(System.nanoTime() - captureStarted) / 1_000_000}")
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
                            startActivity(android.content.Intent(this@CaptureWorkerAccessibilityService,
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
        CaptureShortcutConnection.connect(this, stop = {
            cancelCapture()
            disconnect()
            disableSelf()
        }) { displayId ->
            triggerCapture(displayId, "stable-system-shortcut")
        }
        recordDiagnostic(CaptureServiceEvent.SERVICE_CONNECTED)
        android.util.Log.i("NanfengOneShot", "service-connected")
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
                    cancelControllerRecovery()
                    cancelCapture()
                    AccessibilityIslandBridge.dismissWindows(this@CaptureWorkerAccessibilityService)
                } else if (!state.connected && state.connectionIssue) {
                    scheduleControllerRecovery()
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
        receivedShortcuts++
        recordDiagnostic(CaptureServiceEvent.SHORTCUT_RECEIVED)
        lastShortcutAt = android.os.SystemClock.uptimeMillis()
        val token = connectionToken
        if (token == null || !active || readCaptureSystemAccess(this).serviceEnabled != true ||
            !probe.onShortcut(token, displayId, System.currentTimeMillis())) {
            lastShortcutDecision = "listener_or_choice_unavailable"
            return false
        }
        lastShortcutDecision = if (captureJob?.isActive == true) "capture_busy" else "accepted"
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
            check(snapshots.isNotEmpty()) { "No valid shortcut display" }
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
                callbacks[controller] = callback
                controller.registerAccessibilityButtonCallback(callback, handler)
            }
            if (controllerFailureAt != null && controllerFailure != null) {
                recordDiagnostic(CaptureServiceEvent.CONTROLLER_RECOVERED)
                android.util.Log.i("NanfengOneShot", "shortcut-controller-recovered retry=$recoveryAttempt")
                controllerFailure = null
            }
            cancelControllerRecovery()
            recoveryAttempt = 0
        } catch (error: RuntimeException) {
            controllerFailureAt = android.os.SystemClock.uptimeMillis()
            controllerFailure = error.javaClass.simpleName
            recordDiagnostic(CaptureServiceEvent.CONTROLLER_FAILED)
            android.util.Log.w("NanfengOneShot", "shortcut-controller-unavailable kind=$controllerFailure retry=$recoveryAttempt")
            unregisterCallbacks()
            probe.disconnect(issue = true)
            scheduleControllerRecovery()
        }
    }

    private fun cancelControllerRecovery() {
        handler.removeCallbacks(recoverControllers)
        recoveryPending = false
    }

    private fun scheduleControllerRecovery() {
        val state = probe.state.value
        if (!active || !state.enabled || !state.consentAccepted || recoveryPending) return
        // Bound each retry burst; later window/display activity can retry after a cooldown.
        if (recoveryAttempt >= 5) {
            val failedAt = controllerFailureAt ?: return
            if (android.os.SystemClock.uptimeMillis() - failedAt < 10_000) return
            recoveryAttempt = 0
        }
        recoveryPending = true
        handler.postDelayed(recoverControllers, 250L shl recoveryAttempt)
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.packageName != null && event.packageName.toString() != packageName) foregroundRevision++
        // Structural event only: never inspect page nodes or text for listener recovery.
        if (!probe.state.value.connected && probe.state.value.connectionIssue) scheduleControllerRecovery()
    }

    override fun onInterrupt() {
        recordDiagnostic(CaptureServiceEvent.FEEDBACK_INTERRUPTED)
        android.util.Log.i("NanfengOneShot", "service-interrupt")
        // This interrupts feedback, not the system binding. A new onServiceConnected
        // callback is not guaranteed; keep listening for the next explicit shortcut.
        cancelCapture()
        AccessibilityIslandBridge.dismissWindows(this)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        recordDiagnostic(CaptureServiceEvent.SERVICE_UNBOUND)
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        recordDiagnostic(CaptureServiceEvent.SERVICE_DESTROYED)
        disconnect()
        feedbackScope.cancel()
        super.onDestroy()
    }

    override fun dump(fd: java.io.FileDescriptor, writer: java.io.PrintWriter, args: Array<out String>) {
        val state = probe.state.value
        writer.println("oneShot connected=${state.connected} enabled=${state.enabled} consent=${state.consentAccepted}")
        writer.println("callbacks=${state.callbackCount} busy=${state.captureBusy} result=${state.lastCaptureMessage}")
        writer.println("accepted=${state.captureAcceptedCount} windowCaptured=${state.capturedWindowCount}")
        writer.println("shortcut received=$receivedShortcuts lastAtUptimeMs=$lastShortcutAt decision=$lastShortcutDecision")
        writer.println("listener active=$active controllers=${callbacks.size} retry=$recoveryAttempt pending=$recoveryPending failure=$controllerFailure failureAtUptimeMs=$controllerFailureAt")
        writer.println("displays=" + state.displays.joinToString { "${it.id}:state=${it.state}:shortcut=${it.shortcutAvailable}" })
        writer.println("input=system-shortcut-only")
        writer.println(settingsNavigator.diagnosticSummary())
    }

    private fun disconnect() {
        android.util.Log.i("NanfengOneShot", "service-disconnected active=$active")
        active = false
        CaptureShortcutConnection.disconnect(this)
        cancelControllerRecovery()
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
