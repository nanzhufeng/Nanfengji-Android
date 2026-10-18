package com.nanzhufeng.expensecapture.ui.home

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.max

internal fun headerInkForRegions(
    bitmap: Bitmap?, viewport: Rect, regions: List<Rect>,
    fallback: Color, artworkAlpha: Float = 1f, wash: Color = Color.Transparent
): Color {
    val luminances = mutableListOf<Float>()
    val scale = if (bitmap != null && !viewport.isEmpty) max(viewport.width / bitmap.width, viewport.height / bitmap.height) else 1f
    val offsetX = if (bitmap == null) 0f else (viewport.width - bitmap.width * scale) / 2f
    val offsetY = if (bitmap == null) 0f else (viewport.height - bitmap.height * scale) / 2f
    for (region in regions) {
        if (region.isEmpty || viewport.isEmpty) continue
        for (x in 0 until 5) for (y in 0 until 3) {
            val localX = region.left + region.width * (x + 0.5f) / 5f - viewport.left
            val localY = region.top + region.height * (y + 0.5f) / 3f - viewport.top
            val pixel = if (bitmap == null) fallback else Color(bitmap.getPixel(
                ((localX - offsetX) / scale).toInt().coerceIn(0, bitmap.width - 1),
                ((localY - offsetY) / scale).toInt().coerceIn(0, bitmap.height - 1)))
            val background = pixel.copy(alpha = pixel.alpha * artworkAlpha).compositeOver(fallback)
            luminances += wash.compositeOver(background).luminance()
        }
    }
    if (luminances.isEmpty()) luminances += wash.compositeOver(fallback).luminance()
    luminances.sort()
    // Compare robust lower-tail contrast for each ink, so a texture highlight cannot
    // dictate the whole row. Android exposes one status-bar appearance for both sides.
    val low = luminances[((luminances.size - 1) * 0.2f).toInt()]
    val high = luminances[((luminances.size - 1) * 0.8f).toInt()]
    return if ((low + 0.05f) / 0.05f >= 1.05f / (high + 0.05f)) Color.Black else Color.White
}

private data class HeaderContrastFrame(val bitmap: Bitmap?, val bounds: Rect, val alpha: Float,
    val wash: Color, val fallback: Color, val statusBarHeight: Int)

internal class HeaderArtworkContrastState(private val fallback: Color) {
    private var frame by mutableStateOf<HeaderContrastFrame?>(null)
    fun publish(bitmap: Bitmap?, bounds: Rect, alpha: Float, wash: Color, fallback: Color, statusBarHeight: Int) {
        frame = HeaderContrastFrame(bitmap, bounds, alpha, wash, fallback, statusBarHeight)
    }
    fun inkAt(bounds: Rect): Color {
        val current = frame ?: return headerInkForRegions(null, Rect.Zero, emptyList(), fallback)
        return headerInkForRegions(current.bitmap, current.bounds, listOf(bounds), current.fallback, current.alpha, current.wash)
    }
    val statusBarDarkIcons: Boolean get() {
        val current = frame ?: return inkAt(Rect.Zero) == Color.Black
        val b = current.bounds
        val top = current.statusBarHeight * 0.15f
        val bottom = current.statusBarHeight * 0.85f
        return headerInkForRegions(current.bitmap, b, listOf(
            Rect(b.width * 0.02f, top, b.width * 0.20f, bottom),
            Rect(b.width * 0.63f, top, b.width * 0.99f, bottom)
        ), current.fallback, current.alpha, current.wash) == Color.Black
    }
}

internal val LocalHeaderArtworkContrast = staticCompositionLocalOf<HeaderArtworkContrastState?> { null }

/** Uses the actual component position and the same center-crop mapping as the artwork. */
@Composable
internal fun AdaptiveHeaderForeground(modifier: Modifier = Modifier, content: @Composable (Color) -> Unit) {
    val source = LocalHeaderArtworkContrast.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val ink = source?.inkAt(bounds) ?: Color.White
    Box(modifier.onGloballyPositioned { bounds = it.boundsInRoot() }) { content(ink) }
}
