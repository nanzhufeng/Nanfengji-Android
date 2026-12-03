package com.nanzhufeng.expensecapture.data.capture

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.app.ActivityOptions
import android.os.Handler
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One explicit user request, limited to navigation in the system Settings app. */
internal object CaptureSettingsNavigation {
    enum class Destination { SERVICE, SHORTCUTS }
    enum class Result { IDLE, OPENING, OPENED, CANCELLED, UNAVAILABLE }
    private val mutableResult = MutableStateFlow(Result.IDLE)
    val result = mutableResult.asStateFlow()
    private var navigator: CaptureSettingsNavigator? = null

    fun connect(value: CaptureSettingsNavigator) { navigator = value }
    fun disconnect(value: CaptureSettingsNavigator) {
        if (navigator === value) navigator = null
        value.cancel()
    }
    fun open(destination: Destination = Destination.SHORTCUTS, displayId: Int = Display.DEFAULT_DISPLAY): Boolean {
        val current = navigator ?: return false
        current.cancel()
        mutableResult.value = Result.OPENING
        current.start(destination, displayId) { mutableResult.value = it }
        return true
    }
}

internal data class CaptureSettingsPage(val titles: Set<String>, val labels: Set<String>)
internal enum class CaptureSettingsStep(val depth: Int) {
    DOWNLOADED_APPS(0), SERVICE(1), SHORTCUTS(2), DONE(3), WAIT(-1)
}

/** Never returns a permission switch, checkbox or confirmation action. */
internal fun nextCaptureSettingsStep(page: CaptureSettingsPage, serviceLabel: String): CaptureSettingsStep = when {
    page.labels.any { it.contains(serviceLabel) && it.contains("快捷方式") } &&
        "音量键" in page.titles && "双指向上滑动" in page.titles -> CaptureSettingsStep.DONE
    serviceLabel in page.labels && "快捷启用" in page.titles -> CaptureSettingsStep.SHORTCUTS
    serviceLabel in page.titles -> CaptureSettingsStep.SERVICE
    "已下载的应用" in page.titles -> CaptureSettingsStep.DOWNLOADED_APPS
    else -> CaptureSettingsStep.WAIT
}

/** ColorOS navigation uses public UI actions, not protected activities or injected coordinates. */
internal class CaptureSettingsNavigator(private val service: AccessibilityService) {
    private val handler = Handler(Looper.getMainLooper())
    private var deadline = 0L
    private var enteredSettings = false
    private var deepestStep: CaptureSettingsStep? = null
    private var actionStep: CaptureSettingsStep? = null
    private var actionCount = 0
    private var actionAt = 0L
    private var candidate: NavigationCandidate? = null
    private var candidateSince = 0L
    private val trace = ArrayDeque<String>()
    private var targetDescription = "none"

    private data class NavigationCandidate(val step: CaptureSettingsStep, val windowId: Int,
        val bounds: Rect, val className: String?, val viewId: String?)

    private fun record(event: String) {
        if (trace.size == 12) trace.removeFirst()
        trace.addLast(event)
    }
    private var completion: ((CaptureSettingsNavigation.Result) -> Unit)? = null
    private var destination = CaptureSettingsNavigation.Destination.SHORTCUTS
    private var targetDisplayId = Display.DEFAULT_DISPLAY
    private var observation = "idle"
    private var observedStep = CaptureSettingsStep.WAIT
    private var nodeCount = 0
    private var finalResult = CaptureSettingsNavigation.Result.IDLE
    fun diagnosticSummary(): String = "settingsNavigation destination=$destination result=$finalResult display=$targetDisplayId step=$observedStep observation=$observation nodes=$nodeCount actions=$actionCount target=$targetDescription trace=${trace.joinToString(",")}"
    private val serviceLabel get() = service.getString(if (destination == CaptureSettingsNavigation.Destination.SERVICE)
        com.nanzhufeng.expensecapture.R.string.screen_capture_service_label
        else com.nanzhufeng.expensecapture.R.string.screen_capture_shortcut_label)
    private val poll = Runnable {
        try { inspect() } catch (_: RuntimeException) { finish(CaptureSettingsNavigation.Result.UNAVAILABLE) }
    }

    fun start(target: CaptureSettingsNavigation.Destination = CaptureSettingsNavigation.Destination.SHORTCUTS,
              displayId: Int = Display.DEFAULT_DISPLAY,
              onResult: (CaptureSettingsNavigation.Result) -> Unit) {
        cancel()
        destination = target
        targetDisplayId = displayId
        completion = onResult
        deadline = SystemClock.uptimeMillis() + 6_000
        enteredSettings = false
        deepestStep = null
        actionStep = null
        actionCount = 0
        actionAt = 0L
        candidate = null
        trace.clear()
        targetDescription = "none"
        finalResult = CaptureSettingsNavigation.Result.OPENING
        observation = "starting"
        observedStep = CaptureSettingsStep.WAIT
        nodeCount = 0
        try {
            service.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle())
            handler.post(poll)
        } catch (_: RuntimeException) {
            finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
        }
    }

    fun cancel() {
        handler.removeCallbacks(poll)
        completion?.invoke(CaptureSettingsNavigation.Result.UNAVAILABLE)
        completion = null
    }

    private fun finish(result: CaptureSettingsNavigation.Result) {
        finalResult = result
        handler.removeCallbacks(poll)
        val callback = completion
        completion = null
        callback?.invoke(result)
    }

    private fun inspect() {
        if (completion == null) return
        if (SystemClock.uptimeMillis() >= deadline) {
            finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
            return
        }
        val root = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                service.windowsOnAllDisplays[targetDisplayId].orEmpty()
                    .singleOrNull { it.isActive && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }?.root
                    ?: service.rootInActiveWindow?.takeIf { it.window?.displayId == targetDisplayId }
            } else if (targetDisplayId == Display.DEFAULT_DISPLAY) service.rootInActiveWindow else null
        }.getOrNull()
        // A transition can temporarily have no accessible root. This is not evidence
        // that the user left Settings; keep the same bounded request alive.
        if (root == null) {
            candidate = null
            observation = "root_pending"
            handler.postDelayed(poll, 200)
            return
        }
        if (root.packageName?.toString() != "com.android.settings") {
            observation = "outside_settings"
            if (enteredSettings) finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
            else handler.postDelayed(poll, 200)
            return
        }
        enteredSettings = true
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        fun collect(node: AccessibilityNodeInfo) {
            if (nodes.size >= 240 || node.packageName?.toString() != "com.android.settings") return
            nodes += node
            for (i in 0 until node.childCount) node.getChild(i)?.let(::collect)
        }
        collect(root)
        nodeCount = nodes.size
        observation = "settings"
        val page = CaptureSettingsPage(
            nodes.filter { it.isVisibleToUser && it.viewIdResourceName == "android:id/title" }.mapNotNull { it.text?.toString() }.toSet(),
            nodes.filter { it.isVisibleToUser }.mapNotNull { it.text?.toString() }.toSet()
        )
        val step = nextCaptureSettingsStep(page, serviceLabel)
        observedStep = step
        // Track observed progress, including pages still settling. ACTION_CLICK true
        // only acknowledges delivery; it does not prove that Settings changed pages.
        if (step != CaptureSettingsStep.WAIT && deepestStep?.let { step.depth < it.depth } == true) {
            observation = "back_navigation"
            finish(CaptureSettingsNavigation.Result.CANCELLED)
            return
        }
        if (step != CaptureSettingsStep.WAIT && step != deepestStep) {
            deepestStep = step
            candidate = null
            record("$step:observed")
        }
        if (step == CaptureSettingsStep.DONE ||
            (step == CaptureSettingsStep.SHORTCUTS && destination == CaptureSettingsNavigation.Destination.SERVICE)) {
            finish(CaptureSettingsNavigation.Result.OPENED)
            return
        }
        if (step != CaptureSettingsStep.WAIT) {
            val title = when (step) {
                CaptureSettingsStep.DOWNLOADED_APPS -> "已下载的应用"
                CaptureSettingsStep.SERVICE -> serviceLabel
                CaptureSettingsStep.SHORTCUTS -> "快捷启用"
                else -> return
            }
            val matches = nodes.filter { it.isVisibleToUser && it.viewIdResourceName == "android:id/title" && it.text?.toString() == title }
            var target = matches.singleOrNull()
            repeat(4) { if (target?.isClickable == false) target = target?.parent }
            // The row's navigation action is distinct from the adjacent switch action.
            val safe = target?.takeIf { it.isVisibleToUser && it.isClickable && it.isEnabled && !it.isCheckable &&
                it.packageName?.toString() == "com.android.settings" }
            if (safe == null) {
                observation = "ambiguous_or_unsafe_row"
                finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
                return
            }
            val bounds = Rect().also(safe::getBoundsInScreen)
            if (bounds.isEmpty) {
                candidate = null
                observation = "layout_pending"
                handler.postDelayed(poll, 200)
                return
            }
            val now = SystemClock.uptimeMillis()
            val current = NavigationCandidate(step, safe.windowId, bounds,
                safe.className?.toString(), safe.viewIdResourceName)
            targetDescription = "${current.className}/${current.viewId}@${bounds.toShortString()}"
            if (candidate != current) {
                candidate = current
                candidateSince = now
            }
            if (now - candidateSince < 400) {
                observation = "layout_settling"
            } else if (actionStep == step && now - actionAt < 1_000) {
                observation = "awaiting_page_change"
            } else if (actionStep == step && actionCount >= 2) {
                observation = "click_without_progress"
                record("$step:unconfirmed")
                finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
                return
            } else {
                // At most one fresh-node retry, only while the same page remains
                // stable. Any observed backwards navigation has already cancelled.
                if (actionStep != step) actionCount = 0
                actionStep = step
                actionCount++
                actionAt = now
                val accepted = safe.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                record("$step:click$actionCount:$accepted")
                if (!accepted) {
                    observation = "action_rejected"
                    finish(CaptureSettingsNavigation.Result.UNAVAILABLE)
                    return
                }
                observation = "awaiting_page_change"
            }
        } else {
            candidate = null
        }
        handler.postDelayed(poll, 200)
    }
}
