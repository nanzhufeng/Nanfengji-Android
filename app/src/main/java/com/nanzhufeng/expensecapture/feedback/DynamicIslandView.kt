package com.nanzhufeng.expensecapture.feedback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import androidx.compose.runtime.*
import androidx.core.view.doOnLayout
import androidx.compose.ui.platform.ComposeView
import com.nanzhufeng.expensecapture.feedback.islet.*
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme

/** Native-window adapter for the Apache-2.0 Islet Compose component. */
class DynamicIslandView(context: Context) : FrameLayout(context) {
    private val owner = ComposeOverlayOwner()
    private val handler = Handler(Looper.getMainLooper())
    private var revision = 0L
    private var pendingExit: (() -> Unit)? = null
    private var notice by mutableStateOf(IslandNotice(""))
    private var visible by mutableStateOf(false)
    private var motion by mutableStateOf(true)
    private var geometry by mutableStateOf(CutoutGeometry.measure(context))
    private val compose = ComposeView(context)
    var onExpansionChanged: (Boolean) -> Unit = {}

    init {
        owner.attachTo(this)
        addView(compose, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        compose.setContent { ExpenseCaptureTheme { IsletIsland(notice, geometry, visible, motion,
            onExpansionChanged = { onExpansionChanged(it) }) { handler.post { finishExit() } } } }
    }

    fun render(notice: IslandNotice, animate: Boolean = true, avoidCamera: Boolean = false) {
        revision++
        handler.removeCallbacksAndMessages(null)
        pendingExit = null
        this.notice = notice
        motion = animate && android.animation.ValueAnimator.areAnimatorsEnabled()
        geometry = CutoutGeometry.measure(context).let { if (avoidCamera) it else it.copy(detected = false) }
        if (isAttachedToWindow) visible = true
    }

    fun enter(firstAppearance: Boolean, motion: Boolean) { this.motion = motion; if (!firstAppearance) visible = true }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        compose.doOnLayout { visible = true }
    }

    fun exit(motion: Boolean, after: () -> Unit) {
        val token = ++revision
        this.motion = motion
        visible = false
        if (!motion) after() else {
            pendingExit = { if (token == revision) after() }
            // Animation completion owns removal; fallback covers an exit before first layout.
            handler.postDelayed({ finishExit() }, 650)
        }
    }

    private fun finishExit() {
        if (visible) return
        val callback = pendingExit ?: return
        pendingExit = null
        handler.removeCallbacksAndMessages(null)
        callback()
    }

    override fun onDetachedFromWindow() {
        revision++
        handler.removeCallbacksAndMessages(null)
        pendingExit = null
        compose.disposeComposition()
        owner.destroy()
        super.onDetachedFromWindow()
    }
}
