// Adapted from dylanneve1/islet (Apache-2.0), commit 0fb3bef2e36aa2d74ccb211c982f8dc2060f182a.
// Changes: Nanfengji package and Android 10 compatibility. See assets/licenses/islet-NOTICE.txt.
package com.nanzhufeng.expensecapture.feedback.islet

import android.content.Context
import android.os.Build
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Path
import android.view.Surface
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.roundToInt

/**
 * The measured geometry of the display cutout, in raw display pixels.
 *
 * Everything the island does positionally is derived from this. There is
 * deliberately no per-model lookup table: Pixels differ (4a/5/5a/6a punch left,
 * 6/7/8/9/10 punch centre, sizes vary by a few px between generations) and a
 * table would rot the moment a new one ships. [measure] reads the real cutout
 * from the platform instead, so a device that reports a cutout is positioned
 * exactly on compact displays. Expanded displays use a status-bar-centered
 * synthetic anchor, independent of their camera position.
 */
data class CutoutGeometry(
    val detected: Boolean,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val statusBarHeight: Int,
    val rotation: Int,
    val density: Float,
) {
    val centerX: Int get() = left + width / 2
    val bottom: Int get() = top + height

    /**
     * Horizontal distance from the centre of the display to the centre of the
     * cutout. This is the value handed to [android.view.WindowManager.LayoutParams.x]
     * with `Gravity.CENTER_HORIZONTAL`, which is what keeps the island locked to
     * the camera on left-punch Pixels as well as centre-punch ones — and keeps it
     * locked while the island resizes, because the window stays centre-gravity.
     */
    val centerOffsetX: Int get() = centerX - displayWidth / 2

    val isUpright: Boolean get() = rotation == Surface.ROTATION_0

    /** Longest edge of the cutout, used as the resting pill height. */
    val shortSide: Int get() = minOf(width, height)

    fun widthDp(): Float = width / density
    fun heightDp(): Float = height / density

    companion object {
        /** Used when the platform reports no cutout at all (tablets, emulators). */
        private const val FALLBACK_DIAMETER_DP = 26f
        private const val EXPANDED_DISPLAY_MIN_DP = 600f

        fun measure(context: Context): CutoutGeometry {
            val density = context.resources.displayMetrics.density
            val wm = context.getSystemService(WindowManager::class.java)
            // This is a display-level status-bar overlay, not an anchor inside the
            // foreground app's split-screen pane. Folding/rotation remeasures it.
            val metrics = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics else null
            val bounds = if (Build.VERSION.SDK_INT >= 30) metrics!!.bounds else Rect(0, 0, context.resources.displayMetrics.widthPixels, context.resources.displayMetrics.heightPixels)
            val displayWidth = bounds.width()
            val displayHeight = bounds.height()

            val insets = if (Build.VERSION.SDK_INT >= 30) metrics!!.windowInsets else null
            val statusBar = if (Build.VERSION.SDK_INT >= 30) insets!!.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top.takeIf { it > 0 } ?: legacyStatusBarHeight(context, density) else legacyStatusBarHeight(context, density)

            val rotation = if (Build.VERSION.SDK_INT >= 30) runCatching { context.display?.rotation }.getOrNull() ?: Surface.ROTATION_0 else Surface.ROTATION_0

            val expandedDisplay = minOf(displayWidth, displayHeight) / density >= EXPANDED_DISPLAY_MIN_DP
            // An inner display must neither follow its corner camera nor reserve
            // a camera-shaped gap in the centered icon/text row.
            val cutout = insets?.displayCutout?.takeUnless { expandedDisplay }
            val boundingRect = cutout?.let { pickTopRect(it.boundingRects, it.boundingRectTop, displayHeight) }
            val rect = if (Build.VERSION.SDK_INT >= 31 && boundingRect != null) preciseTopRect(cutout?.cutoutPath, boundingRect) else boundingRect

            return if (rect != null && !rect.isEmpty) {
                CutoutGeometry(
                    detected = true,
                    left = rect.left,
                    top = rect.top,
                    width = rect.width(),
                    height = rect.height(),
                    displayWidth = displayWidth,
                    displayHeight = displayHeight,
                    statusBarHeight = statusBar,
                    rotation = rotation,
                    density = density,
                )
            } else {
                val d = (FALLBACK_DIAMETER_DP * density).roundToInt()
                val top = ((statusBar - d) / 2).coerceAtLeast(0)
                CutoutGeometry(
                    detected = false,
                    left = (displayWidth - d) / 2,
                    top = top,
                    width = d,
                    height = d,
                    displayWidth = displayWidth,
                    displayHeight = displayHeight,
                    statusBarHeight = statusBar,
                    rotation = rotation,
                    density = density,
                )
            }
        }

        /**
         * [android.view.DisplayCutout.getBoundingRectTop] is the right answer on
         * every single-hole Pixel. Devices with two holes (or a hole plus a
         * sensor slot) report several rects, so union everything sitting in the
         * top eighth of the display — that is still the camera island, and
         * unioning keeps both lenses covered.
         */
        private fun pickTopRect(all: List<Rect>, boundingTop: Rect, displayHeight: Int): Rect? {
            val topBand = displayHeight / 8
            val candidates = all.filter { !it.isEmpty && it.top < topBand }
            if (candidates.isEmpty()) return boundingTop.takeIf { !it.isEmpty }
            val union = Rect(candidates.first())
            candidates.drop(1).forEach(union::union)
            return union
        }

        // Android's avoidance rectangle may include the whole status-bar height.
        // Use the physical cutout path when available, without mutating the platform path.
        internal fun preciseTopRect(path: Path?, fallback: Rect): Rect {
            if (path == null) return fallback
            val clipped = Path(path)
            val region = Path().apply { addRect(RectF(fallback), Path.Direction.CW) }
            if (!clipped.op(region, Path.Op.INTERSECT) || clipped.isEmpty) return fallback
            val bounds = RectF()
            clipped.computeBounds(bounds, true)
            return Rect().also(bounds::roundOut).takeUnless { it.isEmpty } ?: fallback
        }

        private fun legacyStatusBarHeight(context: Context, density: Float): Int {
            @Suppress("DiscouragedApi", "InternalInsetResource")
            val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            return if (id > 0) {
                context.resources.getDimensionPixelSize(id)
            } else {
                (24f * density).roundToInt()
            }
        }
    }
}
