package com.nanzhufeng.expensecapture.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
internal const val BottomBarSelectionFoundationAlpha = 0.62f
internal const val BottomBarFrostBlurRadius = 19.20f
internal val BottomBarContainerHeight = 74.dp
internal val BottomBarVerticalPadding = 2.dp
internal val BottomBarPillHeight = 58.dp
internal val CenterOrbDiameter = 58.dp
internal val CenterOrbOffsetY = (-9).dp
internal val CenterNotchRadius = 27.25.dp
internal val CenterNotchCenterY =
    CenterOrbOffsetY + CenterOrbDiameter / 2f -
        (BottomBarContainerHeight - BottomBarVerticalPadding * 2f - BottomBarPillHeight)
internal val MainBottomNavigationContentInset = BottomBarContainerHeight
internal val MainBottomFilterBarBottomInset = MainBottomNavigationContentInset - 3.dp
internal const val BottomBarEdgeShadeAlpha = 0.11f
private val BottomBarInnerShade = Color.Black.copy(alpha = BottomBarEdgeShadeAlpha)

internal fun isCenterActionHit(
    x: Float,
    y: Float,
    width: Float,
    height: Float
): Boolean {
    if (width <= 0f || height <= 0f) return false
    val radius = minOf(width, height) / 2f
    val deltaX = x - width / 2f
    val deltaY = y - height / 2f
    return deltaX * deltaX + deltaY * deltaY <= radius * radius
}

private fun Modifier.consumeBottomNavigationBlankInput(): Modifier =
    pointerInput(Unit) {
        detectTapGestures(onTap = {})
    }

@Composable
private fun RowScope.NavigationBlankSpace() {
    Spacer(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
    )
}

private fun Modifier.exactCircularCreateAction(onCreate: () -> Unit): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = "记一笔"
        role = Role.Button
        onClick {
            onCreate()
            true
        }
    }.pointerInput(onCreate) {
        detectTapGestures { tap ->
            if (
                isCenterActionHit(
                    x = tap.x,
                    y = tap.y,
                    width = size.width.toFloat(),
                    height = size.height.toFloat()
                )
            ) {
                onCreate()
            }
        }
    }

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
    private val notchCenterY: Dp = CenterNotchCenterY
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

private fun Modifier.glassCausticHighlights(): Modifier = drawWithCache {
    val lowerShade = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.22f to Color.Black.copy(alpha = 0.018f),
            0.56f to Color.Black.copy(alpha = 0.072f),
            0.84f to Color.Black.copy(alpha = 0.028f),
            1f to Color.Transparent
        )
    )
    val rightEdgeStartY = size.height * 0.16f
    val rightEdgeEndY = size.height * 0.58f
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
        val bottomY = size.height - 1.5.dp.toPx()
        val rightEdgeGlint = Path().apply {
            moveTo(size.width - 2.4.dp.toPx(), size.height * 0.16f)
            cubicTo(
                size.width - 0.5.dp.toPx(), size.height * 0.30f,
                size.width - 0.8.dp.toPx(), size.height * 0.48f,
                size.width - 3.0.dp.toPx(), size.height * 0.58f
            )
        }
        drawPath(
            rightEdgeGlint,
            rightEdgeHalo,
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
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

private fun Modifier.selectedNavGlassDepth(): Modifier = drawWithCache {
    val lensSheen = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.075f),
            Color.White.copy(alpha = 0.024f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.30f, size.height * 0.04f),
        radius = size.width * 0.88f
    )
    val bottomShade = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            0.26f to Color.Black.copy(alpha = 0.004f),
            0.58f to Color.Black.copy(alpha = 0.010f),
            0.82f to Color.Black.copy(alpha = 0.004f),
            1f to Color.Transparent
        )
    )
    onDrawBehind {
        drawRect(lensSheen)
        drawLine(
            brush = bottomShade,
            start = Offset(size.width * 0.16f, size.height - 2.0.dp.toPx()),
            end = Offset(size.width * 0.84f, size.height - 2.0.dp.toPx()),
            strokeWidth = 2.6.dp.toPx(),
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
    navColor: Color,
    isDark: Boolean
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (isDark) navColor.copy(alpha = 0.94f)
                else lerp(navColor, Color.White, BottomBarStableToneLift)
                    .copy(alpha = BottomBarStableTopcoatAlpha)
            )
    )
}

private fun selectedGlassOverlay(selectedColor: Color): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to Color.White.copy(alpha = 0.035f),
        0.18f to Color.White.copy(alpha = 0.060f),
        0.42f to selectedColor.copy(alpha = 0.045f),
        0.72f to selectedColor.copy(alpha = 0.090f),
        1f to Color.Black.copy(alpha = 0.006f)
    )
)

private fun selectedGlassFoundation(navColor: Color, selectedColor: Color): Color =
    lerp(
        lerp(navColor, selectedColor, 0.38f),
        Color.White,
        0.12f
    ).copy(alpha = BottomBarSelectionFoundationAlpha)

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
        background = colors.centerAction,
        lightCandidate = colors.textOnHeavy,
        darkCandidate = colors.textPrimary
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(BottomBarContainerHeight)
    ) {
        val horizontalInset = bottomBarHorizontalInsetFor(maxWidth)
        val itemHorizontalPadding = bottomBarItemHorizontalPaddingFor(maxWidth)
        val barShape = CenterNotchedPillShape()
        // 整块导航占用区只保留一个空白输入所有者；高层标签与圆球仍处理自己的动作。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .consumeBottomNavigationBlankInput()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .padding(horizontal = horizontalInset, vertical = BottomBarVerticalPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BottomBarPillHeight)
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
                    navColor = colors.navContainer,
                    isDark = colors.isDark
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (colors.isDark) 0.18f else 1f }
                        .clip(barShape)
                        .glassOpticalBody(colors.navContainer)
                        .glassCausticHighlights()
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    BottomItem(MainTab.HOME, selectedTab, onSelect, itemHorizontalPadding)
                    NavigationBlankSpace()
                    BottomItem(MainTab.LEDGER, selectedTab, onSelect, itemHorizontalPadding)
                    NavigationBlankSpace()
                    Box(
                        modifier = Modifier
                            .size(CenterOrbDiameter)
                    )
                    NavigationBlankSpace()
                    BottomItem(MainTab.REPORTS, selectedTab, onSelect, itemHorizontalPadding)
                    NavigationBlankSpace()
                    BottomItem(MainTab.SETTINGS, selectedTab, onSelect, itemHorizontalPadding)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = CenterOrbOffsetY)
                    .size(CenterOrbDiameter),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .exactCircularCreateAction(onCreate)
                        .background(colors.centerAction),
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
    val itemContentColor = if (colors.isDark) {
        if (selected) colors.textPrimary else colors.textSecondary
    } else accessibleContentColor(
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
                        elevation = 1.2.dp,
                        shape = RoundedCornerShape(18.dp),
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.012f),
                        spotColor = Color.Black.copy(alpha = 0.024f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (selected) {
                    Modifier.background(
                        if (colors.isDark) colors.navSelected
                        else selectedGlassFoundation(
                            navColor = colors.navContainer,
                            selectedColor = colors.navSelected
                        )
                    )
                } else {
                    Modifier
                }
            )
            .background(
                if (selected && !colors.isDark) selectedGlassOverlay(colors.navSelected)
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(
                if (selected && !colors.isDark) {
                    Modifier.selectedNavGlassDepth()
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
