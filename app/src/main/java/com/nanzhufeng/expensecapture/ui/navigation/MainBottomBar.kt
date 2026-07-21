package com.nanzhufeng.expensecapture.ui.navigation

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient as AndroidLinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.Shader as AndroidShader
import android.graphics.SweepGradient as AndroidSweepGradient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.isCompactPhoneWidth
import com.nanzhufeng.expensecapture.ui.common.liquidGlassRefraction
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild

internal const val BottomBarGlassTintAlpha = 0.48f
internal const val BottomBarStableColorAlpha = 0.38f
internal const val BottomBarStableTopcoatAlpha = 0.78f
internal const val BottomBarStableToneLift = 0.34f
internal const val BottomBarSelectionFoundationAlpha = 0.86f
internal const val CenterOrbSurfaceAlpha = 0.86f
internal const val BottomBarFrostBlurRadius = 19.20f
internal const val BottomBarHighlightPeakAlpha = 0.82f
internal const val CenterOrbHighlightPeakAlpha = 0.50f
internal const val CenterOrbEdgeShadeAlpha = 0.045f
private val CenterOrbDiameter = 58.dp
private val CenterNotchRadius = 27.25.dp
internal val MainBottomNavigationContentInset = 74.dp
internal const val BottomBarEdgeShadeAlpha = 0.11f
private val BottomBarInnerShade = Color.Black.copy(alpha = BottomBarEdgeShadeAlpha)

private fun BottomBarGlassOverlay(navColor: Color): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.14f),
        0.035f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.22f),
        0.075f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.34f),
        0.12f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.42f),
        0.19f to navColor.copy(alpha = BottomBarStableColorAlpha + 0.03f),
        0.30f to navColor.copy(alpha = BottomBarStableColorAlpha),
        0.58f to navColor.copy(alpha = BottomBarStableColorAlpha + 0.02f),
        0.84f to navColor.copy(alpha = BottomBarStableColorAlpha + 0.04f),
        0.94f to navColor.copy(alpha = BottomBarStableColorAlpha + 0.06f),
        1f to navColor.copy(alpha = BottomBarStableColorAlpha + 0.025f)
    )
)

private class CenterNotchedPillShape(
    private val notchRadius: Dp = CenterNotchRadius,
    private val notchCenterY: Dp = 4.dp
) : Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cornerRadius = size.height / 2f
        val notchRadiusPx = with(density) { notchRadius.toPx() }
        val notchCenterYPx = with(density) { notchCenterY.toPx() }
        return Outline.Generic(
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, size.width, size.height),
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                    )
                )
                addOval(
                    Rect(
                        left = size.width / 2f - notchRadiusPx,
                        top = notchCenterYPx - notchRadiusPx,
                        right = size.width / 2f + notchRadiusPx,
                        bottom = notchCenterYPx + notchRadiusPx
                    )
                )
            }
        )
    }
}

private fun Modifier.glassSpecularRim(
    shape: Shape,
    centerGap: Dp = 0.dp
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val rimPath = Path().apply {
        when (outline) {
            is Outline.Generic -> addPath(outline.path)
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
        }
    }
    val rimGlowBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.050f),
            0.24f to Color.White.copy(alpha = 0.038f),
            0.58f to Color.White.copy(alpha = 0.016f),
            0.82f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.025f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val rimSoftBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.060f),
            0.12f to Color.White.copy(alpha = 0.048f),
            0.32f to Color.White.copy(alpha = 0.030f),
            0.56f to Color.White.copy(alpha = 0.020f),
            0.74f to Color.Transparent,
            0.88f to Color.Black.copy(alpha = 0.04f),
            1f to Color.Black.copy(alpha = 0.10f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    onDrawBehind {
        val centerGapPx = centerGap.toPx()
        fun DrawScope.drawSoftRim() {
            drawPath(
                path = rimPath,
                brush = rimGlowBrush,
                style = Stroke(width = 6.4.dp.toPx())
            )
            drawPath(
                path = rimPath,
                brush = rimSoftBrush,
                style = Stroke(width = 1.35.dp.toPx())
            )
        }
        if (centerGapPx > 0f) {
            val leftEdge = size.width / 2f - centerGapPx
            val rightEdge = size.width / 2f + centerGapPx
            clipRect(right = leftEdge) { drawSoftRim() }
            clipRect(left = rightEdge) { drawSoftRim() }
        } else {
            drawSoftRim()
        }
    }
}

private fun Modifier.glassCausticHighlights(centerGap: Dp = 0.dp): Modifier = drawWithCache {
    val gapPx = centerGap.toPx()
    val center = size.width / 2f
    val leftHighlightStartX = 8.dp.toPx()
    val leftHighlightEndX = center - gapPx
    val rightHighlightStartX = center + gapPx
    val rightHighlightEndX = size.width - 8.dp.toPx()
    val leftCoreStartX = size.width * 0.07f
    val leftCoreEndX = size.width * 0.42f
    val rightCoreStartX = size.width * 0.59f
    val rightCoreEndX = size.width * 0.93f
    val leftCoreBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.10f to Color.White.copy(alpha = 0.035f),
            0.28f to Color.White.copy(alpha = 0.18f),
            0.48f to Color.White.copy(alpha = BottomBarHighlightPeakAlpha),
            0.62f to Color.White.copy(alpha = 0.46f),
            0.80f to Color.White.copy(alpha = 0.09f),
            1f to Color.Transparent
        ),
        startX = leftCoreStartX,
        endX = leftCoreEndX
    )
    val rightCoreBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.16f to Color.White.copy(alpha = 0.035f),
            0.40f to Color.White.copy(alpha = 0.16f),
            0.58f to Color.White.copy(alpha = 0.42f),
            0.74f to Color.White.copy(alpha = 0.20f),
            0.88f to Color.White.copy(alpha = 0.055f),
            1f to Color.Transparent
        ),
        startX = rightCoreStartX,
        endX = rightCoreEndX
    )
    val lowerShade = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.22f to Color.Black.copy(alpha = 0.018f),
            0.56f to Color.Black.copy(alpha = 0.072f),
            0.84f to Color.Black.copy(alpha = 0.028f),
            1f to Color.Transparent
        )
    )
    val leftGlowBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.18f to Color.White.copy(alpha = 0.025f),
            0.45f to Color.White.copy(alpha = 0.15f),
            0.72f to Color.White.copy(alpha = 0.055f),
            1f to Color.Transparent
        ),
        startX = leftHighlightStartX,
        endX = leftHighlightEndX
    )
    val rightGlowBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.20f to Color.White.copy(alpha = 0.025f),
            0.52f to Color.White.copy(alpha = 0.085f),
            0.74f to Color.White.copy(alpha = 0.14f),
            0.90f to Color.White.copy(alpha = 0.035f),
            1f to Color.Transparent
        ),
        startX = rightHighlightStartX,
        endX = rightHighlightEndX
    )
    fun blurredHighlightPaint(startX: Float, endX: Float, peakAlpha: Float) =
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        shader = AndroidLinearGradient(
            startX,
            0f,
            endX,
            0f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb((255f * peakAlpha * 0.18f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * peakAlpha).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * peakAlpha * 0.32f).toInt(), 255, 255, 255),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.18f, 0.48f, 0.76f, 1f),
            AndroidShader.TileMode.CLAMP
        )
        style = AndroidPaint.Style.STROKE
        strokeWidth = 3.8.dp.toPx()
        strokeCap = AndroidPaint.Cap.ROUND
        maskFilter = BlurMaskFilter(4.2.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    val leftHighlightBlurPaint = blurredHighlightPaint(
        startX = leftHighlightStartX,
        endX = leftHighlightEndX,
        peakAlpha = 0.16f
    )
    val rightHighlightBlurPaint = blurredHighlightPaint(
        startX = rightHighlightStartX,
        endX = rightHighlightEndX,
        peakAlpha = 0.14f
    )
    val leftEdgeStartY = size.height * 0.30f
    val leftEdgeEndY = size.height * 0.74f
    val rightEdgeStartY = size.height * 0.16f
    val rightEdgeEndY = size.height * 0.58f
    val leftEdgeHalo = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.22f to Color.White.copy(alpha = 0.045f),
            0.48f to Color.White.copy(alpha = 0.12f),
            0.78f to Color.White.copy(alpha = 0.035f),
            1f to Color.Transparent
        ),
        startY = leftEdgeStartY,
        endY = leftEdgeEndY
    )
    val rightEdgeHalo = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.24f to Color.White.copy(alpha = 0.035f),
            0.50f to Color.White.copy(alpha = 0.10f),
            0.78f to Color.White.copy(alpha = 0.028f),
            1f to Color.Transparent
        ),
        startY = rightEdgeStartY,
        endY = rightEdgeEndY
    )
    val leftEdgeCore = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.18f to Color.White.copy(alpha = 0.06f),
            0.46f to Color.White.copy(alpha = 0.34f),
            0.76f to Color.White.copy(alpha = 0.07f),
            1f to Color.Transparent
        ),
        startY = leftEdgeStartY,
        endY = leftEdgeEndY
    )
    val rightEdgeCore = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.20f to Color.White.copy(alpha = 0.045f),
            0.48f to Color.White.copy(alpha = 0.23f),
            0.78f to Color.White.copy(alpha = 0.05f),
            1f to Color.Transparent
        ),
        startY = rightEdgeStartY,
        endY = rightEdgeEndY
    )
    onDrawBehind {
        val topY = 1.2.dp.toPx()
        val bottomY = size.height - 1.5.dp.toPx()
        val leftHighlight = Path().apply {
            moveTo(8.dp.toPx(), topY + 3.dp.toPx())
            cubicTo(
                size.width * 0.17f,
                topY - 0.4.dp.toPx(),
                size.width * 0.34f,
                topY + 0.8.dp.toPx(),
                center - gapPx,
                topY + 2.2.dp.toPx()
            )
        }
        val rightHighlight = Path().apply {
            moveTo(center + gapPx, topY + 2.2.dp.toPx())
            cubicTo(
                size.width * 0.69f,
                topY + 1.0.dp.toPx(),
                size.width * 0.86f,
                topY - 0.5.dp.toPx(),
                size.width - 8.dp.toPx(),
                topY + 3.dp.toPx()
            )
        }
        val leftCoreHighlight = Path().apply {
            moveTo(size.width * 0.07f, topY + 1.9.dp.toPx())
            cubicTo(
                size.width * 0.16f,
                topY + 0.2.dp.toPx(),
                size.width * 0.29f,
                topY + 0.5.dp.toPx(),
                size.width * 0.42f,
                topY + 1.8.dp.toPx()
            )
        }
        val rightCoreHighlight = Path().apply {
            moveTo(size.width * 0.59f, topY + 1.8.dp.toPx())
            cubicTo(
                size.width * 0.70f,
                topY + 0.7.dp.toPx(),
                size.width * 0.82f,
                topY + 0.1.dp.toPx(),
                size.width * 0.93f,
                topY + 2.0.dp.toPx()
            )
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(leftHighlight.asAndroidPath(), leftHighlightBlurPaint)
            canvas.nativeCanvas.drawPath(rightHighlight.asAndroidPath(), rightHighlightBlurPaint)
        }
        drawPath(leftHighlight, leftGlowBrush, style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(rightHighlight, rightGlowBrush, style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(leftCoreHighlight, leftCoreBrush, style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round))
        drawPath(rightCoreHighlight, rightCoreBrush, style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round))
        val leftEdgeGlint = Path().apply {
            moveTo(1.8.dp.toPx(), size.height * 0.30f)
            cubicTo(
                0.4.dp.toPx(), size.height * 0.42f,
                0.6.dp.toPx(), size.height * 0.62f,
                3.1.dp.toPx(), size.height * 0.74f
            )
        }
        val rightEdgeGlint = Path().apply {
            moveTo(size.width - 2.4.dp.toPx(), size.height * 0.16f)
            cubicTo(
                size.width - 0.5.dp.toPx(), size.height * 0.30f,
                size.width - 0.8.dp.toPx(), size.height * 0.48f,
                size.width - 3.0.dp.toPx(), size.height * 0.58f
            )
        }
        drawPath(
            leftEdgeGlint,
            leftEdgeHalo,
            style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            rightEdgeGlint,
            rightEdgeHalo,
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            leftEdgeGlint,
            leftEdgeCore,
            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            rightEdgeGlint,
            rightEdgeCore,
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
        )
        drawLine(
            brush = lowerShade,
            start = Offset(12.dp.toPx(), bottomY),
            end = Offset(size.width - 12.dp.toPx(), bottomY),
            strokeWidth = 6.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * A broad inner bevel and off-axis lens sheen. These are deliberately soft and clipped inside the
 * pill: the rim supplies thickness, while the backdrop shader remains responsible for distortion.
 */
private fun Modifier.glassVolumeDepth(shape: Shape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val rimPath = Path().apply {
        when (outline) {
            is Outline.Generic -> addPath(outline.path)
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
        }
    }
    val innerBevelHalo = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.050f),
            0.18f to Color.White.copy(alpha = 0.032f),
            0.42f to Color.White.copy(alpha = 0.022f),
            0.70f to Color.Transparent,
            0.88f to Color.Black.copy(alpha = 0.018f),
            1f to Color.Black.copy(alpha = 0.040f)
        )
    )
    val innerBevelCore = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.14f),
            0.10f to Color.White.copy(alpha = 0.10f),
            0.26f to Color.White.copy(alpha = 0.055f),
            0.46f to Color.White.copy(alpha = 0.025f),
            0.66f to Color.Transparent,
            0.84f to Color.Black.copy(alpha = 0.024f),
            1f to Color.Black.copy(alpha = 0.070f)
        )
    )
    val lensSheen = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.11f),
            Color.White.copy(alpha = 0.045f),
            Color.White.copy(alpha = 0.012f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.24f, size.height * 0.02f),
        radius = size.width * 0.72f
    )
    onDrawBehind {
        drawRect(brush = lensSheen)
        drawPath(
            path = rimPath,
            brush = innerBevelHalo,
            style = Stroke(width = 9.2.dp.toPx())
        )
        drawPath(
            path = rimPath,
            brush = innerBevelCore,
            alpha = 0.48f,
            style = Stroke(width = 5.6.dp.toPx())
        )
    }
}

private fun Modifier.glassOpticalBody(navColor: Color): Modifier = drawWithCache {
    val upperLens = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.17f),
            Color.White.copy(alpha = 0.055f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.18f, size.height * 0.02f),
        radius = size.width * 0.58f
    )
    val lowerLens = Brush.radialGradient(
        colors = listOf(
            navColor.copy(alpha = 0.11f),
            navColor.copy(alpha = 0.035f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.82f, size.height * 1.02f),
        radius = size.width * 0.62f
    )
    val centerRibbon = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.34f to Color.White.copy(alpha = 0.035f),
            0.52f to Color.White.copy(alpha = 0.095f),
            0.70f to Color.Transparent
        ),
        start = Offset(size.width * 0.08f, size.height),
        end = Offset(size.width * 0.92f, 0f)
    )
    onDrawBehind {
        drawRect(upperLens)
        drawRect(lowerLens)
        drawRect(centerRibbon)
    }
}

/** Continuous spherical lift for the create orb; the outer third carries most of the volume. */
private fun Modifier.centerOrbDepth(): Modifier = drawWithCache {
    val broadSheen = Brush.radialGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = CenterOrbHighlightPeakAlpha * 0.62f),
            0.30f to Color.White.copy(alpha = 0.18f),
            0.58f to Color.White.copy(alpha = 0.075f),
            0.78f to Color.White.copy(alpha = 0.015f),
            1f to Color.Transparent
        ),
        center = Offset(size.width * 0.40f, size.height * 0.33f),
        radius = size.width * 0.76f
    )
    val edgeVolume = Brush.radialGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.48f to Color.Transparent,
            0.64f to Color.Black.copy(alpha = 0.006f),
            0.76f to Color.Black.copy(alpha = 0.014f),
            0.88f to Color.Black.copy(alpha = 0.026f),
            0.95f to Color.Black.copy(alpha = 0.036f),
            1f to Color.Black.copy(alpha = CenterOrbEdgeShadeAlpha)
        ),
        center = Offset(size.width / 2f, size.height / 2f),
        radius = size.minDimension / 2f
    )
    val lowerBounce = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.045f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.55f, size.height * 0.94f),
        radius = size.width * 0.48f
    )
    onDrawBehind {
        drawRect(brush = broadSheen)
        drawRect(brush = lowerBounce)
        drawRect(brush = edgeVolume)
    }
}

/**
 * Irregular raised-glass highlight for the create orb. It deliberately avoids a complete outline:
 * broad, soft light establishes thickness, while two short cores catch the strongest reflections.
 */
private fun Modifier.centerOrbSpecularVolume(): Modifier = drawWithCache {
    val lightRadius = size.minDimension / 2f - 2.3.dp.toPx()
    val center = Offset(size.width / 2f, size.height / 2f)
    val orbGlowPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        shader = AndroidSweepGradient(
            center.x,
            center.y,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb((255f * 0.025f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * 0.12f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * 0.035f).toInt(), 255, 255, 255),
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.556f, 0.590f, 0.670f, 0.775f, 0.861f, 1f)
        )
        style = AndroidPaint.Style.STROKE
        strokeWidth = 5.8.dp.toPx()
        strokeCap = AndroidPaint.Cap.ROUND
        maskFilter = BlurMaskFilter(4.6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    onDrawBehind {
        val orbGlowPath = Path().apply {
            addArc(
                Rect(
                    left = size.width / 2f - lightRadius,
                    top = size.height / 2f - lightRadius,
                    right = size.width / 2f + lightRadius,
                    bottom = size.height / 2f + lightRadius
                ),
                200f,
                110f
            )
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(orbGlowPath.asAndroidPath(), orbGlowPaint)
        }
    }
}

private fun Modifier.selectedNavGlassDepth(shape: Shape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val rimPath = Path().apply {
        when (outline) {
            is Outline.Generic -> addPath(outline.path)
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
        }
    }
    val rimGlowBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.065f),
            0.28f to Color.White.copy(alpha = 0.040f),
            0.62f to Color.White.copy(alpha = 0.016f),
            0.84f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.008f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val rimSoftBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.070f),
            0.14f to Color.White.copy(alpha = 0.052f),
            0.38f to Color.White.copy(alpha = 0.032f),
            0.62f to Color.White.copy(alpha = 0.020f),
            0.78f to Color.Transparent,
            0.90f to Color.Black.copy(alpha = 0.012f),
            1f to Color.Black.copy(alpha = 0.025f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val innerBevel = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.13f),
            0.34f to Color.White.copy(alpha = 0.045f),
            0.66f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.025f)
        )
    )
    val lensSheen = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.035f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.28f, size.height * 0.10f),
        radius = size.width * 0.78f
    )
    val topGlint = Path().apply {
        moveTo(size.width * 0.12f, 2.2.dp.toPx())
        cubicTo(
            size.width * 0.30f, 0.6.dp.toPx(),
            size.width * 0.54f, 1.4.dp.toPx(),
            size.width * 0.72f, 2.7.dp.toPx()
        )
    }
    val topGlintStartX = size.width * 0.12f
    val topGlintEndX = size.width * 0.72f
    val topGlintCore = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.16f to Color.White.copy(alpha = 0.06f),
            0.42f to Color.White.copy(alpha = 0.44f),
            0.64f to Color.White.copy(alpha = 0.20f),
            0.86f to Color.White.copy(alpha = 0.045f),
            1f to Color.Transparent
        ),
        startX = topGlintStartX,
        endX = topGlintEndX
    )
    val topGlintBlurPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        shader = AndroidLinearGradient(
            topGlintStartX,
            0f,
            topGlintEndX,
            0f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb((255f * 0.035f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * 0.14f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((255f * 0.045f).toInt(), 255, 255, 255),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.18f, 0.46f, 0.76f, 1f),
            AndroidShader.TileMode.CLAMP
        )
        style = AndroidPaint.Style.STROKE
        strokeWidth = 2.8.dp.toPx()
        strokeCap = AndroidPaint.Cap.ROUND
        maskFilter = BlurMaskFilter(3.4.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    val bottomShade = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.24f to Color.Black.copy(alpha = 0.025f),
            0.62f to Color.Black.copy(alpha = 0.025f),
            1f to Color.Transparent
        )
    )
    onDrawBehind {
        drawRect(lensSheen)
        drawPath(rimPath, innerBevel, alpha = 0.42f, style = Stroke(width = 5.2.dp.toPx()))
        drawPath(rimPath, rimGlowBrush, alpha = 0.35f, style = Stroke(width = 4.8.dp.toPx()))
        drawPath(rimPath, rimSoftBrush, alpha = 0.30f, style = Stroke(width = 1.0.dp.toPx()))
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(topGlint.asAndroidPath(), topGlintBlurPaint)
        }
        drawPath(
            topGlint,
            topGlintCore,
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
        )
        drawLine(
            brush = bottomShade,
            start = Offset(size.width * 0.12f, size.height - 2.2.dp.toPx()),
            end = Offset(size.width * 0.88f, size.height - 2.2.dp.toPx()),
            strokeWidth = 4.8.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun GlassBackgroundLayer(
    modifier: Modifier,
    shape: Shape,
    hazeState: HazeState,
    tint: Color,
    overlay: Brush,
    refractionStrength: Dp,
    blurRadius: Dp,
    shadowElevation: Dp = 13.dp
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.12f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .clip(shape)
            .liquidGlassRefraction(strength = refractionStrength)
            .hazeChild(
                state = hazeState,
                shape = shape,
                style = HazeStyle(
                    tint = tint,
                    blurRadius = blurRadius,
                    noiseFactor = 0.008f
                )
            )
            .background(overlay)
    )
}

/**
 * A low-opacity, low-blur optical pass above the frosted base. The base supplies diffusion while
 * this pass keeps displaced edges visible, matching thick glass instead of a uniformly blurred
 * acrylic strip. It remains below labels and selected controls, so foreground text stays sharp.
 */
@Composable
private fun GlassRefractionDetailLayer(
    modifier: Modifier,
    shape: Shape,
    hazeState: HazeState,
    refractionStrength: Dp
) {
    Box(
        modifier = modifier
            .graphicsLayer { alpha = 0.34f }
            .clip(shape)
            .liquidGlassRefraction(
                strength = refractionStrength,
                chromaticShift = 0.12.dp
            )
            .hazeChild(
                state = hazeState,
                shape = shape,
                style = HazeStyle(
                    tint = Color.Transparent,
                    blurRadius = 1.40.dp,
                    noiseFactor = 0f
                )
            )
    )
}

/**
 * A page-independent skin-colour veil above the refracted backdrop. The underlying page may bend
 * and magnify through the lens, but it must never change the navigation's perceived opacity or
 * colour when switching tabs.
 */
@Composable
private fun GlassStableColorLayer(
    modifier: Modifier,
    shape: Shape,
    navColor: Color
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                lerp(navColor, Color.White, BottomBarStableToneLift)
                    .copy(alpha = BottomBarStableTopcoatAlpha)
            )
    )
}

private fun selectedGlassOverlay(selectedColor: Color): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to Color.White.copy(alpha = 0.12f),
        0.04f to Color.White.copy(alpha = 0.20f),
        0.085f to Color.White.copy(alpha = 0.34f),
        0.13f to Color.White.copy(alpha = 0.43f),
        0.20f to Color.White.copy(alpha = 0.30f),
        0.30f to Color.White.copy(alpha = 0.16f),
        0.46f to selectedColor.copy(alpha = 0.12f),
        0.74f to selectedColor.copy(alpha = 0.24f),
        0.90f to Color.Black.copy(alpha = 0.032f),
        1f to Color.Black.copy(alpha = 0.010f)
    )
)

private fun selectedGlassFoundation(navColor: Color, selectedColor: Color): Color =
    lerp(
        lerp(navColor, selectedColor, 0.38f),
        Color.White,
        0.20f
    ).copy(alpha = BottomBarSelectionFoundationAlpha)

private fun centerGlassOverlay(): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to Color.White.copy(alpha = 0.055f),
        0.38f to Color.White.copy(alpha = 0.018f),
        1f to Color.Transparent
    )
)

/**
 * A page-independent underpainting keeps the translucent orb visually identical on every tab.
 * It matches the page/skin rather than exposing sharp card or navigation boundaries behind it.
 */
private fun centerOrbBackdrop(backgroundColor: Color, selectedColor: Color): Brush =
    Brush.verticalGradient(
        colorStops = arrayOf(
            0f to lerp(backgroundColor, selectedColor, 0.10f),
            0.48f to lerp(backgroundColor, selectedColor, 0.12f),
            0.76f to lerp(backgroundColor, selectedColor, 0.15f),
            1f to lerp(backgroundColor, selectedColor, 0.18f)
        )
    )

private fun centerOrbFill(selectedColor: Color): Brush = Brush.radialGradient(
    colorStops = arrayOf(
        0f to lerp(selectedColor, Color.White, 0.11f).copy(alpha = CenterOrbSurfaceAlpha),
        0.34f to lerp(selectedColor, Color.White, 0.075f).copy(alpha = CenterOrbSurfaceAlpha),
        0.68f to lerp(selectedColor, Color.White, 0.028f).copy(alpha = CenterOrbSurfaceAlpha),
        1f to selectedColor.copy(alpha = CenterOrbSurfaceAlpha)
    )
)

internal fun bottomBarHorizontalInsetFor(width: Dp): Dp = when {
    width < 360.dp -> 8.dp
    isCompactPhoneWidth(width) -> 12.dp
    width < 440.dp -> 18.dp
    else -> 44.dp
}

internal fun bottomBarItemHorizontalPaddingFor(width: Dp): Dp = when {
    width < 360.dp -> 8.dp
    isCompactPhoneWidth(width) -> 12.dp
    width < 440.dp -> 18.dp
    else -> 30.dp
}

@Composable
internal fun MainBottomBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    onCreate: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val createContentColor = accessibleContentColor(
        background = colors.navSelected,
        lightCandidate = colors.textOnHeavy,
        darkCandidate = colors.textPrimary
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(74.dp)
    ) {
        val horizontalInset = bottomBarHorizontalInsetFor(maxWidth)
        val itemHorizontalPadding = bottomBarItemHorizontalPaddingFor(maxWidth)
        val barShape = CenterNotchedPillShape()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalInset, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .align(Alignment.BottomCenter)
            ) {
                GlassBackgroundLayer(
                    modifier = Modifier.fillMaxSize(),
                    shape = barShape,
                    hazeState = hazeState,
                    tint = colors.navContainer.copy(alpha = BottomBarGlassTintAlpha),
                    overlay = BottomBarGlassOverlay(colors.navContainer),
                    refractionStrength = 24.dp,
                    blurRadius = BottomBarFrostBlurRadius.dp
                )
                GlassRefractionDetailLayer(
                    modifier = Modifier.fillMaxSize(),
                    shape = barShape,
                    hazeState = hazeState,
                    refractionStrength = 40.dp
                )
                GlassStableColorLayer(
                    modifier = Modifier.fillMaxSize(),
                    shape = barShape,
                    navColor = colors.navContainer
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(barShape)
                        .glassOpticalBody(colors.navContainer)
                        .glassVolumeDepth(barShape)
                        .glassSpecularRim(barShape, centerGap = CenterNotchRadius)
                        .glassCausticHighlights(centerGap = CenterNotchRadius)
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BottomItem(MainTab.HOME, selectedTab, onSelect, itemHorizontalPadding)
                    BottomItem(MainTab.LEDGER, selectedTab, onSelect, itemHorizontalPadding)
                    Box(modifier = Modifier.size(CenterOrbDiameter))
                    BottomItem(MainTab.REPORTS, selectedTab, onSelect, itemHorizontalPadding)
                    BottomItem(MainTab.SETTINGS, selectedTab, onSelect, itemHorizontalPadding)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-9).dp)
                    .size(CenterOrbDiameter),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .clickable(onClick = onCreate)
                        .background(centerOrbBackdrop(colors.background, colors.navSelected))
                        .background(centerOrbFill(colors.navSelected))
                        .background(centerGlassOverlay())
                        .centerOrbDepth()
                        .centerOrbSpecularVolume(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = createContentColor)
                }
            }
        }
    }
}

@Composable
private fun BottomItem(
    tab: MainTab,
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    itemHorizontalPadding: Dp
) {
    val colors = LocalAppSkinTokens.current
    val selected = selectedTab == tab
    val itemContentColor = accessibleContentColor(
        background = if (selected) colors.navSelected else colors.navContainer,
        lightCandidate = colors.textOnHeavy,
        darkCandidate = colors.textPrimary
    )
    Text(
        text = tab.label,
        modifier = Modifier
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 2.5.dp,
                        shape = RoundedCornerShape(18.dp),
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.025f),
                        spotColor = Color.Black.copy(alpha = 0.045f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (selected) {
                    Modifier.background(
                        selectedGlassFoundation(
                            navColor = colors.navContainer,
                            selectedColor = colors.navSelected
                        )
                    )
                } else {
                    Modifier
                }
            )
            .background(
                if (selected) selectedGlassOverlay(colors.navSelected)
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(
                if (selected) {
                    Modifier.selectedNavGlassDepth(RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onSelect(tab) }
            .padding(horizontal = itemHorizontalPadding, vertical = 9.dp),
        color = itemContentColor,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
    )
}
