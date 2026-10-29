package com.nanzhufeng.expensecapture.data.capture

internal data class ScreenCaptureSnapshot(
    val displayId: Int, val rotation: Int, val width: Int, val height: Int,
    val windows: List<WindowCaptureTarget>
)

/** A missing-window request within one active user shortcut; never retained or replayed. */
internal class SingleShotScreenRequest(val snapshot: ScreenCaptureSnapshot, private val expiresAt: Long) {
    private var consumed = false
    fun consume(now: Long) {
        check(!consumed && now <= expiresAt) { "请重新触发采集" }
        consumed = true
    }
}

internal class MissingApplicationWindow(val request: SingleShotScreenRequest) :
    IllegalStateException("当前页面未提供窗口采集")
