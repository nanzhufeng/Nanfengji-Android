package com.nanzhufeng.expensecapture.data.capture

internal data class CaptureWindowRegion(val left: Int, val top: Int, val right: Int, val bottom: Int)

internal data class WindowCaptureTarget(
    val id: Int, val displayId: Int, val packageName: String, val type: Int,
    val active: Boolean, val focused: Boolean, val layer: Int,
    val left: Int, val top: Int, val right: Int, val bottom: Int, val rotation: Int,
    val regions: List<CaptureWindowRegion> = emptyList()
)

internal object WindowCaptureTargetPolicy {
    fun select(windows: List<WindowCaptureTarget>, displayId: Int): WindowCaptureTarget? {
        val visible = windows.filter { it.displayId == displayId && it.right > it.left && it.bottom > it.top }
        if (visible.any { it.type == 2 }) return null // Never capture a keyboard/password entry session.
        val apps = visible.filter { it.type == 1 }
        val target = apps.singleOrNull { it.active && it.focused } ?: return null
        if (target.packageName.isBlank()) return null
        // ColorOS Embedded Caption may have a package. Its bounding box spans the screen,
        // but its actual region contains only the two small bottom corners, no central content.
        // A package name (or its absence) is not evidence that a window is decoration.
        val contentApps = apps.filterNot { isBottomCornerDecoration(it, target) }
        if (contentApps.any { it.packageName != target.packageName }) return null
        // Large system windows (lock/auth/permission panels) may obscure the app beneath.
        if (visible.any { it.type == 3 && it.layer > target.layer &&
                (it.bottom - it.top) > (target.bottom - target.top) / 3 }) return null
        return target
    }

    private fun isBottomCornerDecoration(window: WindowCaptureTarget, target: WindowCaptureTarget): Boolean {
        if (window == target || window.active || window.focused || window.layer <= target.layer ||
            window.left != target.left || window.right != target.right || window.bottom != target.bottom ||
            window.top < target.top || window.regions.isEmpty()) return false
        val width = target.right.toLong() - target.left
        val height = target.bottom.toLong() - target.top
        if ((window.bottom.toLong() - window.top) * 20 > height) return false
        val onlyCorners = window.regions.all { region ->
            region.right > region.left && region.bottom > region.top &&
                region.left >= window.left && region.right <= window.right &&
                region.top >= window.top && region.bottom <= window.bottom &&
                ((region.right.toLong() - target.left) * 20 <= width ||
                    (target.right.toLong() - region.left) * 20 <= width)
        }
        return onlyCorners &&
            window.regions.any { it.left == target.left && it.bottom == target.bottom } &&
            window.regions.any { it.right == target.right && it.bottom == target.bottom }
    }
}
