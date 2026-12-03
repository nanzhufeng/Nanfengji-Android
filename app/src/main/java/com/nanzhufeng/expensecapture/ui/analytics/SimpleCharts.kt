package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppForwardIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.FluidSpring
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.common.softLayerShadow
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import kotlin.math.abs

internal val PieLegendRowSpacing = 10.5.dp
internal val ExpandedScreenDonutMaxWidth = 380.dp

@Composable
fun DonutChart(
    title: String,
    total: Double,
    rows: List<Pair<String, Double>>,
    onRowClick: (String) -> Unit = {},
    onCreateExpense: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val chartPalette = colors.chartPalette
    val haptics = rememberAppHapticFeedback()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        if (rows.isEmpty() || total <= 0.0) {
            EmptyChart(onCreateExpense)
            return@Column
        }

        var selectedIndex by remember(rows) { mutableStateOf(0) }
        if (selectedIndex !in rows.indices) selectedIndex = 0
        val segments = remember(rows, total) { pieSegments(rows, total) }
        val selectedSegment = segments.getOrNull(selectedIndex) ?: segments.first()
        val rotation = remember(rows) { Animatable(90f - selectedSegment.centerAngle) }
        val selectionEmphasis = remember(rows) { Animatable(0.32f) }
        var liveRotation by remember { mutableStateOf<Float?>(null) }
        LaunchedEffect(selectedIndex, segments) {
            if (liveRotation == null) {
                rotation.animateTo(targetRotationFor(selectedSegment), animationSpec = FluidSpring)
            }
        }
        LaunchedEffect(selectedIndex) {
            selectionEmphasis.snapTo(0.32f)
            selectionEmphasis.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            selectionEmphasis.animateTo(
                targetValue = 0.32f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        val wheelRotation = liveRotation ?: rotation.value
        val dragState = rememberDraggableState { delta ->
            // 不使用 Canvas rotate；只改变扇形角度，避开当前模拟器 qemu 崩溃路径。
            val nextRotation = (liveRotation ?: rotation.value) - delta * 0.34f
            liveRotation = nextRotation
            val nextIndex = nearestSegmentIndex(segments, nextRotation)
            if (nextIndex != selectedIndex) {
                selectedIndex = nextIndex
                haptics.perform(AppHapticEvent.SNAP)
            }
        }
        val selectedColor = chartPalette[selectedIndex % chartPalette.size]
        val selectedRow = rows[selectedIndex]

        Box(
            modifier = Modifier
                .widthIn(max = ExpandedScreenDonutMaxWidth)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .aspectRatio(1.25f)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        rotation.stop()
                        liveRotation = rotation.value
                    },
                    onDragStopped = {
                        val currentRotation = liveRotation ?: rotation.value
                        val nearestIndex = nearestSegmentIndex(segments, currentRotation)
                        selectedIndex = nearestIndex
                        rotation.snapTo(currentRotation)
                        liveRotation = null
                        rotation.animateTo(targetRotationFor(segments[nearestIndex]), animationSpec = FluidSpring)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                val diameter = size.minDimension * 0.72f
                val radius = diameter / 2f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val arcSize = Size(diameter, diameter)
                val ringWidth = radius * 0.37f
                val outerRadius = radius + ringWidth / 2f
                val innerRadius = radius - ringWidth / 2f
                val diskRadius = innerRadius + 1.5.dp.toPx()

                // 接触阴影只从圆环最底部向下扩散：接触处最深、最窄，越远越宽、越淡、越模糊。
                val contactShadowY = center.y + outerRadius - 5.dp.toPx()
                val broadShadowCenter = Offset(center.x, contactShadowY + outerRadius * 0.16f)
                withTransform({ scale(1f, 0.18f, broadShadowCenter) }) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.050f),
                                0.34f to Color.Black.copy(alpha = 0.030f),
                                0.68f to Color.Black.copy(alpha = 0.010f),
                                1.00f to Color.Transparent
                            ),
                            center = broadShadowCenter,
                            radius = outerRadius * 1.46f
                        ),
                        radius = outerRadius * 1.46f,
                        center = broadShadowCenter
                    )
                }
                val mediumShadowCenter = Offset(center.x, contactShadowY + outerRadius * 0.07f)
                withTransform({ scale(1f, 0.13f, mediumShadowCenter) }) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.098f),
                                0.40f to Color.Black.copy(alpha = 0.052f),
                                0.76f to Color.Black.copy(alpha = 0.015f),
                                1.00f to Color.Transparent
                            ),
                            center = mediumShadowCenter,
                            radius = outerRadius * 1.02f
                        ),
                        radius = outerRadius * 1.02f,
                        center = mediumShadowCenter
                    )
                }
                val contactShadowCenter = Offset(center.x, contactShadowY + outerRadius * 0.015f)
                withTransform({ scale(1f, 0.07f, contactShadowCenter) }) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.172f),
                                0.46f to Color.Black.copy(alpha = 0.086f),
                                0.80f to Color.Black.copy(alpha = 0.022f),
                                1.00f to Color.Transparent
                            ),
                            center = contactShadowCenter,
                            radius = outerRadius * 0.70f
                        ),
                        radius = outerRadius * 0.70f,
                        center = contactShadowCenter
                    )
                }

                // 环体不再使用上下明暗渐变。体积由径向通透层次和沿完整外圆周的细长高光塑造。
                segments.forEachIndexed { index, segment ->
                    val isSelected = index == selectedIndex
                    val emphasis = if (isSelected) selectionEmphasis.value.coerceAtLeast(0f) else 0f
                    val selectedExpansion = 2.2.dp.toPx() * emphasis
                    val segmentTopLeft = Offset(topLeft.x - selectedExpansion, topLeft.y - selectedExpansion)
                    val segmentArcSize = Size(
                        arcSize.width + selectedExpansion * 2f,
                        arcSize.height + selectedExpansion * 2f
                    )
                    val segmentRingWidth = ringWidth + 1.6.dp.toPx() * emphasis
                    val color = lerp(
                        chartPalette[index % chartPalette.size],
                        Color.White,
                        0.035f + 0.050f * emphasis
                    )
                    drawArc(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to color,
                                (innerRadius / outerRadius - 0.04f) to lerp(color, Color.Black, 0.045f),
                                (innerRadius / outerRadius + 0.05f) to color,
                                0.86f to lerp(color, Color.White, if (isSelected) 0.10f else 0.075f),
                                0.95f to lerp(color, Color.White, if (isSelected) 0.20f else 0.15f),
                                1.00f to lerp(color, Color.White, if (isSelected) 0.30f else 0.23f)
                            ),
                            center = center,
                            radius = outerRadius
                        ),
                        startAngle = segment.startAngle + wheelRotation - 0.16f,
                        sweepAngle = segment.sweepAngle + 0.32f,
                        useCenter = false,
                        topLeft = segmentTopLeft,
                        size = segmentArcSize,
                        style = Stroke(width = segmentRingWidth)
                    )
                }

                // 沿完整外圆周添加一圈细长高光。先铺柔和羽化，再加窄而连续的高光芯。
                val outerHighlightWidth = maxOf(1.25.dp.toPx(), ringWidth * 0.045f)
                val outerHighlightDiameter = diameter + ringWidth - outerHighlightWidth
                segments.forEachIndexed { index, segment ->
                    val isSelected = index == selectedIndex
                    val emphasis = if (isSelected) selectionEmphasis.value.coerceAtLeast(0f) else 0f
                    val selectedExpansion = 2.2.dp.toPx() * emphasis
                    val segmentHighlightDiameter = outerHighlightDiameter + selectedExpansion * 2f
                    val segmentHighlightTopLeft = Offset(
                        center.x - segmentHighlightDiameter / 2f,
                        center.y - segmentHighlightDiameter / 2f
                    )
                    val segmentHighlightSize = Size(segmentHighlightDiameter, segmentHighlightDiameter)
                    val edgeTint = lerp(chartPalette[index % chartPalette.size], Color.White, 0.76f)
                    drawArc(
                        color = edgeTint.copy(alpha = 0.034f + 0.030f * emphasis),
                        startAngle = segment.startAngle + wheelRotation - 0.14f,
                        sweepAngle = segment.sweepAngle + 0.28f,
                        useCenter = false,
                        topLeft = segmentHighlightTopLeft,
                        size = segmentHighlightSize,
                        style = Stroke(width = outerHighlightWidth * (4.2f + 0.8f * emphasis))
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.00f to edgeTint.copy(alpha = 0.115f),
                                0.18f to edgeTint.copy(alpha = 0.165f),
                                0.26f to edgeTint.copy(alpha = 0.040f),
                                0.42f to edgeTint.copy(alpha = 0.135f),
                                0.66f to edgeTint.copy(alpha = 0.085f),
                                0.84f to edgeTint.copy(alpha = 0.145f),
                                1.00f to edgeTint.copy(alpha = 0.115f)
                            ),
                            center = center
                        ),
                        startAngle = segment.startAngle + wheelRotation - 0.12f,
                        sweepAngle = segment.sweepAngle + 0.24f,
                        useCenter = false,
                        topLeft = segmentHighlightTopLeft,
                        size = segmentHighlightSize,
                        style = Stroke(width = outerHighlightWidth * (1f + 0.28f * emphasis))
                    )
                }

                // 中心球继承当前皮肤白卡的轻微色相，不跟随选中分类变色。
                // 明度从亮心到暗边连续、单调地铺满整个半径，增强球体感并避免灰色硬圈。
                val centerDiskBase = lerp(colors.surface, colors.surfaceRaised, 0.38f)
                val centerDiskCore = lerp(centerDiskBase, colors.decorativeSurface, 0.34f)
                val centerDiskGlow = lerp(centerDiskCore, centerDiskBase, 0.28f)
                val centerDiskTransition = lerp(centerDiskCore, centerDiskBase, 0.62f)
                val centerDiskEdgeSoft = lerp(centerDiskBase, colors.textPrimary, 0.028f)
                val centerDiskEdgeMid = lerp(centerDiskBase, colors.textPrimary, 0.064f)
                val centerDiskEdgeDeep = lerp(centerDiskBase, colors.textPrimary, 0.118f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to centerDiskCore,
                            0.18f to lerp(centerDiskCore, centerDiskGlow, 0.44f),
                            0.36f to centerDiskGlow,
                            0.54f to centerDiskTransition,
                            0.68f to centerDiskBase,
                            0.79f to lerp(centerDiskBase, centerDiskEdgeSoft, 0.58f),
                            0.87f to centerDiskEdgeSoft,
                            0.94f to centerDiskEdgeMid,
                            1.00f to centerDiskEdgeDeep
                        ),
                        center = center,
                        radius = diskRadius
                    ),
                    radius = diskRadius,
                    center = center
                )
            }
            Box(
                modifier = Modifier
                    .size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        selectedRow.first.take(8),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Text(
                        MoneyText.cny(selectedRow.second),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        "%.1f%%".format(selectedRow.second / total * 100.0),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                }
            }
        }

        SelectedPieSummary(
            label = selectedRow.first,
            value = selectedRow.second,
            percent = selectedRow.second / total,
            color = selectedColor,
            onClick = { onRowClick(selectedRow.first) }
        )
        LegendRows(
            rows = rows.take(13),
            total = total,
            selectedIndex = selectedIndex,
            onSelect = {
                if (it != selectedIndex) {
                    selectedIndex = it
                    haptics.perform(AppHapticEvent.SNAP)
                }
            },
            onOpen = onRowClick
        )
    }
}

private data class PieSegment(
    val startAngle: Float,
    val sweepAngle: Float,
    val centerAngle: Float
)

private fun pieSegments(rows: List<Pair<String, Double>>, total: Double): List<PieSegment> {
    var startAngle = -90f
    return rows.map { row ->
        val sweep = ((row.second / total).toFloat() * 360f).coerceAtLeast(1.5f)
        PieSegment(
            startAngle = startAngle,
            sweepAngle = sweep,
            centerAngle = startAngle + sweep / 2f
        ).also {
            startAngle += sweep
        }
    }
}

private fun targetRotationFor(segment: PieSegment): Float = 90f - segment.centerAngle

private fun nearestSegmentIndex(segments: List<PieSegment>, rotation: Float): Int {
    val pointerAngle = normalizeAngle(90f - rotation)
    return segments.indices.minByOrNull { index ->
        angularDistance(pointerAngle, normalizeAngle(segments[index].centerAngle))
    } ?: 0
}

private fun normalizeAngle(angle: Float): Float {
    val normalized = angle % 360f
    return if (normalized < 0f) normalized + 360f else normalized
}

private fun angularDistance(a: Float, b: Float): Float {
    val diff = abs(a - b)
    return if (diff > 180f) 360f - diff else diff
}

@Composable
private fun SelectedPieSummary(
    label: String,
    value: Double,
    percent: Double,
    color: Color,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Text("%.2f%%".format(percent * 100.0), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        Text(MoneyText.cny(value), style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Icon(AppForwardIcon, "查看分类明细", Modifier.size(18.dp), tint = colors.textSecondary)
    }
}

data class BarChartRow(
    val label: String,
    val value: Double,
    val subtitle: String? = null,
    val onClick: () -> Unit
)

@Composable
fun HorizontalBarChart(
    title: String,
    rows: List<BarChartRow>,
    onCreateExpense: () -> Unit = {},
    modifier: Modifier = Modifier,
    emptyMessage: String? = null
) {
    val colors = LocalAppSkinTokens.current
    val chartPalette = colors.chartPalette
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        if (rows.isEmpty()) {
            if (emptyMessage == null) EmptyChart(onCreateExpense)
            else Text(emptyMessage, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            return@Column
        }

        val total = rows.sumOf { it.value }.takeIf { it > 0.0 } ?: 1.0
        val max = rows.maxOf { it.value }
        rows.forEachIndexed { index, row ->
            BarRow(
                label = row.label,
                value = row.value,
                subtitle = row.subtitle,
                percent = row.value / total,
                fraction = chartBarFraction(row.value, max),
                color = chartPalette[index % chartPalette.size],
                onClick = row.onClick
            )
        }
    }
}

@Composable
private fun LegendRows(
    rows: List<Pair<String, Double>>,
    total: Double,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val chartPalette = colors.chartPalette
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
    val percentStyle = MaterialTheme.typography.labelSmall
    val widths = remember(rows, total, labelStyle, percentStyle, density) {
        fun measured(text: String, style: TextStyle) = with(density) { measurer.measure(text, style).size.width.toDp() } + 2.dp
        Triple(
            rows.maxOfOrNull { measured(it.first, labelStyle) } ?: 48.dp,
            rows.maxOfOrNull { measured(MoneyText.cny(it.second), labelStyle) } ?: 0.dp,
            rows.maxOfOrNull { measured("%.1f%%".format(it.second / total * 100.0), percentStyle) } ?: 0.dp
        )
    }
    val maximum = rows.maxOfOrNull { it.second.takeIf(Double::isFinite) ?: 0.0 } ?: 0.0
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val labelWidth = minOf(maxWidth * .32f, maxOf(48.dp, widths.first))
    Column(verticalArrangement = Arrangement.spacedBy(PieLegendRowSpacing)) {
        rows.forEachIndexed { index, row ->
            val color = chartPalette[index % chartPalette.size]
            val selected = index == selectedIndex
            val fraction = chartBarFraction(row.second, maximum)
            PressableRow(onClick = { onSelect(index) }) {
                Text(
                    row.first, modifier = Modifier.width(labelWidth),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) color else colors.textPrimary
                )
                Box(Modifier.weight(1f).height(10.dp)) {
                    // Keep one shared scale while leaving breathing room after the longest bar.
                    Box(Modifier.fillMaxWidth(0.88f)) {
                    if (fraction > 0f) Box(
                        Modifier.fillMaxWidth(fraction).height(10.dp)
                            .clip(RoundedCornerShape(percent = 50)).background(color)
                            .semantics { contentDescription = "${row.first}金额比例条" }
                    )
                }
                }
                Text("%.1f%%".format(row.second / total * 100.0), Modifier.width(widths.third),
                    style = percentStyle, color = colors.textSecondary, textAlign = TextAlign.End)
                Text(
                    MoneyText.cny(row.second),
                    modifier = Modifier.width(widths.second).clickable { onOpen(row.first) },
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End,
                    color = if (selected) color else colors.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
    }
}

@Composable
private fun BarRow(
    label: String,
    value: Double,
    subtitle: String?,
    percent: Double,
    fraction: Float,
    color: Color,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    PressableColumn(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
            Text(MoneyText.cny(value), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.divider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
        Text("%.1f%%".format(percent * 100.0), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}

@Composable
private fun PressableRow(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, animationSpec = FluidSpring, label = "legend-press")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun PressableColumn(onClick: () -> Unit, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, animationSpec = FluidSpring, label = "bar-press")
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    ) {
        content()
    }
}

@Composable
private fun EmptyChart(onCreateExpense: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("暂无数据，记一笔后即可生成图表", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(
            "记一笔",
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primaryAccent)
                .clickable(onClick = onCreateExpense)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            color = accessibleContentColor(
                background = colors.primaryAccent,
                lightCandidate = colors.textOnHeavy,
                darkCandidate = colors.textPrimary
            ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
