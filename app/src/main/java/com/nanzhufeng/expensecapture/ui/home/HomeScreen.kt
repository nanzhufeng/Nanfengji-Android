package com.nanzhufeng.expensecapture.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.nanzhufeng.expensecapture.viewmodel.HomeReadStatus
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.nanzhufeng.expensecapture.ui.capture.LedgerDateFilter
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.common.GroupedActionCard
import com.nanzhufeng.expensecapture.ui.common.GroupedActionItem
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.FluidSpring
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.isExpandedScreenWidth
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomNavigationContentInset
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.theme.forHomeCardSurfaces
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe
import com.nanzhufeng.expensecapture.viewmodel.HomeUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

internal val HomeHorizontalMargin = 16.dp
internal val HomeExpandedMaxWidth = 1040.dp
internal val HomeCardShape = RoundedCornerShape(18.dp)

internal fun homeContentWidthFor(screenWidth: Dp): Dp {
    val availableWidth = maxOf(0.dp, screenWidth - HomeHorizontalMargin * 2)
    return if (isExpandedScreenWidth(screenWidth)) {
        minOf(availableWidth, HomeExpandedMaxWidth)
    } else {
        availableWidth
    }
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    calendarState: SpendingCalendarUiState,
    onOpenLedger: (LedgerDateFilter) -> Unit,
    onOpenHomeSpendingLedger: (LedgerDateFilter) -> Unit,
    onCalendarRangeChange: (SpendingCalendarDateRange) -> Unit,
    onOpenLedgerDetails: (SpendingPeriodItem) -> Unit,
    onOpenCaptureReviews: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val recipe = LocalAppSkinVisualRecipe.current
    val density = LocalDensity.current
    var mastheadHeight by remember { mutableIntStateOf(0) }
    var selectedTrendDay by rememberSaveable(state.currentDate) { mutableIntStateOf(state.currentDate.dayOfMonth) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val contentWidth = homeContentWidthFor(maxWidth)
        val sideBySide = contentWidth >= 740.dp
        val fadeTail = 112.dp
        val artworkHeight = with(density) { mastheadHeight.toDp() } + fadeTail
        Box(Modifier.fillMaxWidth().height(artworkHeight)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fadeStart = (mastheadHeight - 28.dp.toPx()).coerceAtLeast(0f)
                // Fade the artwork itself to transparency so the existing page surface
                // shows through. A solid target color creates a seam over its gradient.
                val alphaStops = Array(17) { index ->
                    val t = index / 16f
                    t to Color.Black.copy(alpha = 1f - t * t * (3f - 2f * t))
                }
                drawRect(Brush.verticalGradient(colorStops = alphaStops,
                    startY = fadeStart, endY = size.height.coerceAtLeast(fadeStart + 1f)),
                    blendMode = BlendMode.DstIn)
            }) {
            AppSkinHeaderArtwork(recipe, Modifier.fillMaxSize(), trackHeaderContrast = true)

        }
        Column(Modifier.fillMaxSize()) {
            HomeMasthead(state, Modifier.onSizeChanged { mastheadHeight = it.height })
            CompositionLocalProvider(LocalAppSkinTokens provides remember(colors) { colors.forHomeCardSurfaces() }) {
                LazyColumn(
                    modifier = Modifier.width(contentWidth).weight(1f).align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(top = 12.dp, bottom = MainBottomNavigationContentInset + 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { HomeSpendingOverview(state, onOpenLedger, onOpenHomeSpendingLedger) }
                    if (state.status == HomeReadStatus.ERROR) {
                        item { Text(state.errorMessage ?: "暂时无法读取账本", color = colors.error, style = MaterialTheme.typography.bodySmall) }
                    }
                    if (state.pendingReviewCount > 0) {
                        item { PendingReviewEntry(state.pendingReviewCount, onOpenCaptureReviews) }
                    }
                    if (sideBySide) {
                        item {
                            val calendarResult = SpendingCalendarAggregator.items(
                                state.calendarDailyAmounts,
                                calendarState.granularity,
                                calendarState.anchorDate
                            )
                            MatchedHomeCardRow(
                                calendarRows = spendingCalendarRowCount(calendarResult.items, calendarState.granularity),
                                calendarColumns = spendingCalendarColumnCount(calendarState.granularity),
                                calendar = { SpendingCalendarCard(state.calendarDailyAmounts, calendarState, onCalendarRangeChange, onOpenLedgerDetails) },
                                trend = { MonthlyDailySpendCard(state.currentMonthDailyAmounts, state.currentDate, selectedTrendDay, { selectedTrendDay = it }, stretchChart = true) }
                            )
                        }
                    } else {
                        item { SpendingCalendarCard(state.calendarDailyAmounts, calendarState, onCalendarRangeChange, onOpenLedgerDetails) }
                        item { MonthlyDailySpendCard(state.currentMonthDailyAmounts, state.currentDate, selectedTrendDay, { selectedTrendDay = it }) }
                    }
                }
            }
        }
    }
}

/** Measure the calendar first, then give the trend its exact height in the same layout pass. */
@Composable
private fun MatchedHomeCardRow(
    calendarRows: Int,
    calendarColumns: Int,
    calendar: @Composable () -> Unit,
    trend: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val chartLayout = homeChartLayout((maxWidth - 12.dp) / 2, calendarRows, calendarColumns)
    CompositionLocalProvider(LocalHomeChartLayout provides chartLayout) {
    Layout(content = { calendar(); trend() }, modifier = Modifier.fillMaxWidth()) { children, constraints ->
        val gap = 12.dp.roundToPx()
        val calendarWidth = (constraints.maxWidth - gap) / 2
        val trendWidth = constraints.maxWidth - gap - calendarWidth
        val calendarCard = children[0].measure(Constraints(
            minWidth = calendarWidth, maxWidth = calendarWidth,
            minHeight = 0, maxHeight = Constraints.Infinity
        ))
        val trendCard = children[1].measure(Constraints.fixed(trendWidth, calendarCard.height))
        layout(constraints.maxWidth, calendarCard.height) {
            calendarCard.placeRelative(0, 0)
            trendCard.placeRelative(calendarWidth + gap, 0)
        }
    }
    }
    }
}

@Composable
private fun HomeMasthead(state: HomeUiState, modifier: Modifier = Modifier) {
    // The home masthead is a brand composition, not a centered navigation title.
    Box(modifier.fillMaxWidth()) {
        AdaptiveHeaderForeground { ink ->
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("南枫记", color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${state.currentDate.year}年${state.currentDate.monthValue}月",
                    color = ink.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun PendingReviewEntry(count: Int, onClick: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.warning.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.32f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("待核对 $count 笔", fontWeight = FontWeight.Bold, color = colors.warning)
            Text("查看识别问题，并决定是否录入", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HomeSpendingOverview(
    state: HomeUiState,
    onOpenLedger: (LedgerDateFilter) -> Unit,
    onOpenHomeSpendingLedger: (LedgerDateFilter) -> Unit
) {
    val ranges = homeSpendingRangeLabels(state.currentDate)
    fun amount(value: Double) = if (state.status == HomeReadStatus.LOADING) "—" else MoneyText.cny(value)
    val items = listOf(
        GroupedActionItem(
            key = "today",
            title = "今天消费",
            supportingText = ranges.today,
            compactSupportingText = ranges.compactToday,
            valueText = amount(state.todayTotal),
            accent = SuishoujiColors.DustyRed,
            icon = {
                FlatIcon(
                    FlatIconKind.STATS_TODAY,
                    SuishoujiColors.DustyRed,
                    Modifier.fillMaxSize()
                )
            },
            onClick = { onOpenHomeSpendingLedger(LedgerDateFilter.TODAY) }
        ),
        GroupedActionItem(
            key = "week",
            title = "本周消费",
            supportingText = ranges.week,
            compactSupportingText = ranges.compactWeek,
            valueText = amount(state.weekTotal),
            accent = SuishoujiColors.WarmOrange,
            icon = {
                FlatIcon(
                    FlatIconKind.STATS_WEEK,
                    SuishoujiColors.WarmOrange,
                    Modifier.fillMaxSize()
                )
            },
            onClick = { onOpenHomeSpendingLedger(LedgerDateFilter.WEEK) }
        ),
        GroupedActionItem(
            key = "month",
            title = "本月消费",
            supportingText = ranges.month,
            compactSupportingText = ranges.compactMonth,
            valueText = amount(state.monthTotal),
            accent = SuishoujiColors.MistBlue,
            icon = {
                FlatIcon(
                    FlatIconKind.CALENDAR,
                    SuishoujiColors.MistBlue,
                    Modifier.fillMaxSize()
                )
            },
            onClick = { onOpenHomeSpendingLedger(LedgerDateFilter.MONTH) }
        ),
        GroupedActionItem(
            key = "year",
            title = "本年消费",
            supportingText = ranges.year,
            compactSupportingText = ranges.compactYear,
            valueText = amount(state.yearTotal),
            accent = SuishoujiColors.MossGreen,
            icon = {
                FlatIcon(
                    FlatIconKind.STATS_YEAR,
                    SuishoujiColors.MossGreen,
                    Modifier.fillMaxSize()
                )
            },
            onClick = { onOpenLedger(LedgerDateFilter.YEAR) }
        )
    )

    GroupedActionCard(
        items = items,
        horizontalOuterPadding = 0.dp
    )
}

internal data class HomeSpendingRangeLabels(
    val today: String,
    val week: String,
    val month: String,
    val year: String,
    val compactToday: String,
    val compactWeek: String,
    val compactMonth: String,
    val compactYear: String
)

internal fun homeSpendingRangeLabels(today: LocalDate): HomeSpendingRangeLabels {
    val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val weekEnd = weekStart.plusDays(6)
    val monthStart = today.withDayOfMonth(1)
    val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
    val yearStart = today.withDayOfYear(1)
    val yearEnd = today.withDayOfYear(today.lengthOfYear())
    fun LocalDate.label(): String = format(CHINESE_DATE_FORMAT)
    fun between(start: LocalDate, end: LocalDate): String = "${start.label()}—${end.label()}"
    return HomeSpendingRangeLabels(
        today = today.label(),
        week = between(weekStart, weekEnd),
        month = between(monthStart, monthEnd),
        year = between(yearStart, yearEnd),
        compactToday = "${today.monthValue}月${today.dayOfMonth}日",
        compactWeek = "${weekStart.monthValue}/${weekStart.dayOfMonth}—${weekEnd.monthValue}/${weekEnd.dayOfMonth}",
        compactMonth = "${today.year}年${today.monthValue}月",
        compactYear = "${today.year}年"
    )
}

private val CHINESE_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

@Composable
private fun MonthlyDailySpendCard(
    dailyAmounts: Map<LocalDate, Double>,
    currentDate: LocalDate,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    stretchChart: Boolean = false
) {
    val colors = LocalAppSkinTokens.current
    val chartLayout = LocalHomeChartLayout.current
    val haptics = rememberAppHapticFeedback()
    val currentSelectedDay by rememberUpdatedState(selectedDay)
    val currentOnSelectDay by rememberUpdatedState(onSelectDay)
    val dailyRows = buildMonthlyDailySpend(dailyAmounts, currentDate)
    val selectedDaySafe = selectedDay.coerceIn(1, dailyRows.size.coerceAtLeast(1))
    val selectedAmount = dailyRows.getOrNull(selectedDaySafe - 1)?.amount ?: 0.0
    val selectedGlow by animateFloatAsState(
        targetValue = if (selectedAmount > 0.0) 1.08f else 0.92f,
        animationSpec = FluidSpring,
        label = "monthly-daily-selected-glow"
    )
    val shape = HomeCardShape
    val density = LocalDensity.current
    fun selectDayFromX(x: Float, chartWidth: Int) {
        val left = with(density) { (if (chartLayout != null) 42.dp else 18.dp).toPx() }
        val right = chartWidth.toFloat() - with(density) { (if (chartLayout != null) 4.dp else 12.dp).toPx() }
        val usableWidth = (right - left).coerceAtLeast(1f)
        val fraction = ((x - left) / usableWidth).coerceIn(0f, 1f)
        val nextDay = (fraction * (dailyRows.size - 1).coerceAtLeast(1)).roundToInt() + 1
        if (nextDay != currentSelectedDay) {
            currentOnSelectDay(nextDay)
            haptics.perform(AppHapticEvent.SNAP)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .whiteCardShadow(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (stretchChart) Modifier.fillMaxHeight() else Modifier)
                .background(colors.calendarSurface)
                .padding(horizontal = if (chartLayout != null) 12.dp else 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(if (chartLayout != null) Modifier.height(chartLayout.headerHeight).fillMaxWidth() else Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("本月趋势", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("${currentDate.monthValue}月${selectedDaySafe}日", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                Text(MoneyText.cny(selectedAmount), style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartLayout?.bodyHeight ?: 280.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .then(if (chartLayout == null) Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 26.dp) else Modifier)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(dailyRows.size, currentDate) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                selectDayFromX(down.position.x, size.width)
                                do {
                                    val event = awaitPointerEvent()
                                    val activeChange = event.changes.firstOrNull { it.pressed }
                                    if (activeChange != null) {
                                        val horizontalDrag = abs(activeChange.position.x - activeChange.previousPosition.x) >=
                                            abs(activeChange.position.y - activeChange.previousPosition.y)
                                        if (horizontalDrag) {
                                            selectDayFromX(activeChange.position.x, size.width)
                                            activeChange.consume()
                                        }
                                    }
                                }
                                while (event.changes.any { it.pressed })
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (chartLayout != null) Modifier.height(chartLayout.plotHeight) else Modifier.weight(1f))
                    ) {
                        MonthlyLineChart(
                            rows = dailyRows,
                            selectedDay = selectedDaySafe,
                            selectedAmount = selectedAmount,
                            selectedGlow = selectedGlow,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    MonthlyAxisLabels(
                        rows = dailyRows,
                        selectedDay = selectedDaySafe,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyLineChart(
    rows: List<DailySpend>,
    selectedDay: Int,
    selectedAmount: Double,
    selectedGlow: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val chartLayout = LocalHomeChartLayout.current
    val maxAmount = (rows.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    Canvas(modifier = modifier.semantics { contentDescription = "本月消费趋势图" }) {
        val left = (if (chartLayout != null) 42.dp else 18.dp).toPx()
        val right = size.width - (if (chartLayout != null) 4.dp else 12.dp).toPx()
        val top = 26.dp.toPx()
        val bottom = size.height - 22.dp.toPx()
        val chartHeight = (bottom - top).coerceAtLeast(1f)
        val chartWidth = (right - left).coerceAtLeast(1f)
        val count = rows.size.coerceAtLeast(1)

        repeat(4) { index ->
            val y = top + chartHeight * index / 3f
            drawLine(
                color = colors.divider.copy(alpha = if (index == 3) 0.70f else 0.46f),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val points = rows.mapIndexed { index, row ->
            val x = left + chartWidth * index / (count - 1).coerceAtLeast(1).toFloat()
            val y = bottom - (row.amount / maxAmount).toFloat() * chartHeight
            Offset(x, y)
        }

        if (points.isNotEmpty()) {
            val areaPath = Path().apply {
                moveTo(points.first().x, bottom)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, bottom)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    listOf(
                        colors.primaryAccent.copy(alpha = 0.18f),
                        colors.primaryAccent.copy(alpha = 0.035f),
                        Color.Transparent
                    ),
                    startY = top,
                    endY = bottom
                )
            )

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = linePath,
                color = colors.primaryAccent.copy(alpha = 0.16f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = linePath,
                color = colors.primaryAccent,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            val highlight = points.getOrNull((selectedDay - 1).coerceIn(0, points.lastIndex)) ?: points.last()
            drawLine(
                color = colors.primaryAccent.copy(alpha = 0.30f),
                start = Offset(highlight.x, top),
                end = Offset(highlight.x, bottom),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(
                color = colors.primaryAccent.copy(alpha = if (selectedAmount > 0.0) 0.18f else 0.10f),
                radius = 12.dp.toPx() * selectedGlow,
                center = highlight
            )
            drawCircle(
                color = colors.surface,
                radius = 6.5.dp.toPx() * selectedGlow,
                center = highlight
            )
            drawCircle(
                color = if (selectedAmount > 0.0) colors.primaryAccent else colors.textSecondary.copy(alpha = 0.40f),
                radius = 3.8.dp.toPx() * selectedGlow,
                center = highlight
            )
        }
    }
}

@Composable
private fun ChartTooltip(amount: Double, modifier: Modifier = Modifier) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.heavySurface.copy(alpha = 0.78f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(colors.primaryAccent, CircleShape)
        )
        Text("支出 ${MoneyText.plain(amount)}", style = MaterialTheme.typography.labelSmall, color = colors.textOnHeavy)
    }
}

@Composable
private fun MonthlyAxisLabels(
    rows: List<DailySpend>,
    selectedDay: Int,
    modifier: Modifier = Modifier
) {
    val wide = LocalHomeChartLayout.current != null
    val denominator = (rows.size - 1).coerceAtLeast(1).toFloat()
    HomeChartDateAxis(
        labels = rows.filter { it.day == 1 || it.day == rows.size || (it.day - 1) % 3 == 0 }
            .map { (it.day - 1) / denominator to "%02d".format(it.day) },
        selectedFraction = (selectedDay - 1) / denominator,
        selectedLabel = "%02d".format(selectedDay),
        modifier = modifier,
        plotLeft = if (wide) 42.dp else 18.dp,
        plotRight = if (wide) 4.dp else 12.dp
    )
}

@Composable
private fun MonthAxisLabel(text: String) {
    val colors = LocalAppSkinTokens.current
    Text(text, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary.copy(alpha = 0.72f))
}

private data class DailySpend(
    val day: Int,
    val amount: Double
)

private fun buildMonthlyDailySpend(
    dailyAmounts: Map<LocalDate, Double>,
    currentDate: LocalDate
): List<DailySpend> {
    val firstDay = currentDate.withDayOfMonth(1)
    val totals = dailyAmounts
        .filterKeys { date -> date.year == currentDate.year && date.month == currentDate.month }
        .mapKeys { (date, _) -> date.dayOfMonth }

    return (1..firstDay.lengthOfMonth()).map { day ->
        DailySpend(day = day, amount = totals[day] ?: 0.0)
    }
}
