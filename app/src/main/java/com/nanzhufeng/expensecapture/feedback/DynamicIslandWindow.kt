package com.nanzhufeng.expensecapture.feedback

import android.animation.ValueAnimator
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.view.View
import com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry

/** One bounded window per host, with owner-safe timeouts and no background task authority. */
class DynamicIslandWindow(
    private val context: Context,
    private val token: (() -> IBinder?)? = null,
    private val motionEnabled: () -> Boolean = { ValueAnimator.areAnimatorsEnabled() }
) {
    private val handler = Handler(Looper.getMainLooper())
    private var windows = context.getSystemService(WindowManager::class.java)
    private var renderingContext: Context = context
    private var accessibilityOverlay = false
    private var view: DynamicIslandView? = null
    private var owner: Any? = null
    private var revision = 0L
    private var removal: Runnable? = null
    private var afterDismiss: (() -> Unit)? = null
    private var durationMillis = 0L
    private var expanded = false
    var visibleNotice: IslandNotice? = null
        private set
    private val configuration = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            view?.let { current ->
                runCatching {
                    visibleNotice?.let { current.render(it, motionEnabled(), avoidCamera = accessibilityOverlay) }
                    val params = layoutParams()
                    windows.updateViewLayout(current, params)
                }.onFailure { close() }
            }
        }
        override fun onLowMemory() = Unit
    }

    fun show(
        owner: Any,
        notice: IslandNotice,
        durationMillis: Long = IslandLayoutPolicy.duration(notice),
        onDismiss: (() -> Unit)? = null
    ): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper())
        val service = AccessibilityIslandBridge.contextOrNull()
        if (service == null && token == null && !Settings.canDrawOverlays(context)) return false
        if (service == null && !Settings.canDrawOverlays(context) && token != null && token.invoke() == null) return false
        val targetContext = service ?: context
        if (view != null && renderingContext !== targetContext) close()
        renderingContext = targetContext
        accessibilityOverlay = service != null
        windows = targetContext.getSystemService(WindowManager::class.java)
        removal?.let(handler::removeCallbacks)
        revision++
        val previousOwner = this.owner
        val previousDismiss = afterDismiss
        val first = view == null
        val current = view ?: DynamicIslandView(renderingContext)
        val priorNotice = visibleNotice
        this.durationMillis = durationMillis
        if (priorNotice?.kind != notice.kind || !notice.expandable) expanded = false
        current.onExpansionChanged = ::setExpanded
        visibleNotice = notice
        current.render(notice, motionEnabled(), avoidCamera = accessibilityOverlay)
        val params = layoutParams()
        try {
            if (first) {
                windows.addView(current, params)
                view = current
                context.registerComponentCallbacks(configuration)
                if (accessibilityOverlay) AccessibilityIslandBridge.track(this)
            } else windows.updateViewLayout(current, params)
        } catch (_: RuntimeException) {
            visibleNotice = priorNotice
            close()
            return false
        }
        this.owner = owner
        afterDismiss = onDismiss
        current.enter(first, motionEnabled())
        if (previousOwner != null && previousOwner != owner) previousDismiss?.invoke()
        scheduleDismiss()
        return true
    }

    internal fun setExpanded(value: Boolean) {
        if (expanded == value) return
        expanded = value
        removal?.let(handler::removeCallbacks)
        removal = null
        if (!value) scheduleDismiss()
    }

    private fun scheduleDismiss() {
        val currentOwner = owner ?: return
        val scheduledRevision = revision
        if (durationMillis > 0 && !expanded) {
            removal = Runnable { if (revision == scheduledRevision) dismiss(currentOwner) }
                .also { handler.postDelayed(it, durationMillis) }
        }
    }

    fun dismiss(owner: Any, immediately: Boolean = false) {
        if (this.owner != owner) return
        removal?.let(handler::removeCallbacks)
        val exitRevision = ++revision
        view?.exit(!immediately && motionEnabled()) { if (revision == exitRevision) close() }
    }

    fun close() {
        revision++
        removal?.let(handler::removeCallbacks); removal = null
        view?.let { runCatching { windows.removeViewImmediate(it) }; context.unregisterComponentCallbacks(configuration) }
        view = null; owner = null; visibleNotice = null
        expanded = false
        AccessibilityIslandBridge.untrack(this)
        renderingContext = context
        windows = context.getSystemService(WindowManager::class.java)
        accessibilityOverlay = false
        val callback = afterDismiss; afterDismiss = null; callback?.invoke()
    }

    private fun layoutParams(): WindowManager.LayoutParams {
        val geometry = CutoutGeometry.measure(renderingContext)
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (accessibilityOverlay) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            else if (Settings.canDrawOverlays(context)) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.token = if (type == WindowManager.LayoutParams.TYPE_APPLICATION_PANEL) this@DynamicIslandWindow.token?.invoke() else null
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (visibleNotice?.let { !it.hasDetails && it.actions.isEmpty() } == true) {
                flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            x = if (accessibilityOverlay) geometry.centerOffsetX else 0
            val containerHeight = IslandLayoutPolicy.interactiveHeightDp
            y = if (accessibilityOverlay) {
                (geometry.top + geometry.height / 2f - containerHeight * geometry.density / 2f).toInt().coerceAtLeast(0)
            } else {
                // Application windows cannot cover system status icons. Keep their body below them.
                geometry.statusBarHeight + (2f * geometry.density).toInt()
            }
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
            setTitle("南枫记动态提示")
        }
    }

    companion object {
        @Volatile private var overlay: DynamicIslandWindow? = null
        fun overlay(context: Context): DynamicIslandWindow = overlay ?: synchronized(this) {
            overlay ?: DynamicIslandWindow(context.applicationContext).also { overlay = it }
        }
    }
}
