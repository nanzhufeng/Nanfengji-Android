package com.nanzhufeng.expensecapture.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.isCompactPhoneWidth

internal data class HomeChartLayout(val headerHeight: Dp, val plotHeight: Dp, val bodyHeight: Dp, val summaryHeight: Dp)
internal val LocalHomeChartLayout = staticCompositionLocalOf<HomeChartLayout?> { null }

@Composable
internal fun homeChartLayout(
    columnWidth: Dp,
    calendarRows: Int,
    calendarColumns: Int
): HomeChartLayout {
    val density = LocalDensity.current
    val titleHeight = with(density) { MaterialTheme.typography.titleSmall.lineHeight.toDp() + MaterialTheme.typography.labelSmall.lineHeight.toDp() * 2 }
    val summaryHeight = with(density) { (MaterialTheme.typography.labelMedium.lineHeight * 2).toDp() }
    val compact = isCompactPhoneWidth(columnWidth)
    val tileGap = if (compact) 3.dp else 4.dp
    val rowGap = if (compact) 5.dp else 10.dp
    val plotHeight = (columnWidth / 1.85f).coerceIn(160.dp, 240.dp)
    val axisHeight = with(density) { (MaterialTheme.typography.labelSmall.lineHeight * 2).toDp() } + 14.dp
    val chartBody = plotHeight + axisHeight + 8.dp
    val gridBody = calendarRows.let { rows ->
        val tileWidth = (columnWidth - 24.dp - tileGap * (calendarColumns - 1)) / calendarColumns
        val weekdayHeader = with(density) { 20.sp.toDp() }
        if (calendarColumns == 7) {
            weekdayHeader + rowGap * rows + tileWidth * rows + 2.dp
        } else {
            rowGap * (rows - 1).coerceAtLeast(0) + tileWidth * rows + 2.dp
        }
    }
    // Both visual modes share the current period's capacity. Extra space belongs to the
    // card body, never to the plot: switching modes must not resize either card or curve.
    val bodyHeight = maxOf(gridBody, chartBody)
    return HomeChartLayout(titleHeight + 90.dp, plotHeight, bodyHeight, summaryHeight)
}

/** Both charts reserve a separate highlight row, tick row and the same plot insets. */
@Composable
internal fun HomeChartDateAxis(
    labels: List<Pair<Float, String>>,
    selectedFraction: Float?,
    selectedLabel: String?,
    modifier: Modifier = Modifier,
    plotLeft: Dp = 42.dp,
    plotRight: Dp = 4.dp
) {
    val colors = LocalAppSkinTokens.current
    val density = LocalDensity.current
    val textStyle = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    val lineHeight = with(density) { textStyle.lineHeight.toDp() }
    fun labelWidth(label: String): Dp = maxOf(30.dp, with(density) { measurer.measure(label, textStyle).size.width.toDp() } + 12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(lineHeight + 6.dp)) {
            if (selectedFraction != null && selectedLabel != null) {
                val width = labelWidth(selectedLabel)
                val x = (plotLeft + (maxWidth - plotLeft - plotRight) * selectedFraction - width / 2).coerceIn(0.dp, maxOf(0.dp, maxWidth - width))
                Box(Modifier.offset(x = x).width(width).clip(RoundedCornerShape(11.dp))
                    .background(colors.secondaryAccent.copy(alpha = .18f))
                    .border(1.dp, colors.secondaryAccent.copy(alpha = .22f), RoundedCornerShape(11.dp))
                    .padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text(selectedLabel, style = MaterialTheme.typography.labelSmall, color = colors.secondaryAccent,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(lineHeight)) {
            val positions = labels.map { (fraction, label) ->
                val width = labelWidth(label)
                val x = (plotLeft + (maxWidth - plotLeft - plotRight) * fraction - width / 2).coerceIn(0.dp, maxOf(0.dp, maxWidth - width))
                Triple(x, width, label)
            }
            var previousRight = (-10).dp
            val lastStart = positions.lastOrNull()?.first ?: maxWidth
            positions.forEachIndexed { index, (x, width, label) ->
                val last = index == positions.lastIndex
                if (last || (x >= previousRight + 4.dp && x + width + 4.dp <= lastStart)) {
                    Text(label, Modifier.offset(x = x).width(width), textAlign = TextAlign.Center,
                        style = textStyle, color = colors.textSecondary.copy(alpha = .72f), maxLines = 1)
                    previousRight = x + width
                }
            }
        }
    }
}
