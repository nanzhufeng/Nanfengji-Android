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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.nanzhufeng.expensecapture.ui.common.FluidSpring
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.ExpandedReadingMaxWidth
import com.nanzhufeng.expensecapture.ui.common.GroupedActionCard
import com.nanzhufeng.expensecapture.ui.common.GroupedActionItem
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.isExpandedScreenWidth
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomNavigationContentInset
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe
import com.nanzhufeng.expensecapture.viewmodel.HomeUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

internal val HeroCardHeight = 148.dp
internal const val HeroArtworkAspectRatio = 1983f / 793f
internal val HeroExpandedMaxWidth = ExpandedReadingMaxWidth
internal val HomeHorizontalMargin = 16.dp
internal val HeroCardShape = RoundedCornerShape(24.dp)
internal val HeroContentPadding = 17.dp

internal fun homeContentWidthFor(screenWidth: Dp): Dp {
    val availableWidth = maxOf(0.dp, screenWidth - HomeHorizontalMargin * 2)
    return if (isExpandedScreenWidth(screenWidth)) {
        minOf(availableWidth, ExpandedReadingMaxWidth)
    } else {
        availableWidth
    }
}

internal fun heroCardWidthFor(screenWidth: Dp, contentWidth: Dp): Dp =
    if (isExpandedScreenWidth(screenWidth)) minOf(contentWidth, HeroExpandedMaxWidth) else contentWidth

internal fun heroCardHeightFor(screenWidth: Dp, cardWidth: Dp): Dp =
    if (isExpandedScreenWidth(screenWidth)) cardWidth / HeroArtworkAspectRatio * (2f / 3f) else HeroCardHeight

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
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val contentWidth = homeContentWidthFor(screenWidth)
        LazyColumn(
            modifier = Modifier
                .width(contentWidth)
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .padding(top = 40.dp),
            contentPadding = PaddingValues(bottom = MainBottomNavigationContentInset + 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item { NanzhufengHero(screenWidth) }
            item {
                HomeSpendingOverview(
                    state = state,
                    onOpenLedger = onOpenLedger,
                    onOpenHomeSpendingLedger = onOpenHomeSpendingLedger
                )
            }
            if (state.pendingReviewCount > 0) {
                item { PendingReviewEntry(state.pendingReviewCount, onOpenCaptureReviews) }
            }
            item {
                SpendingCalendarCard(
                    dailyAmounts = state.calendarDailyAmounts,
                    state = calendarState,
                    onCalendarRangeChange = onCalendarRangeChange,
                    onOpenLedgerDetails = onOpenLedgerDetails
                )
            }
            item {
                MonthlyDailySpendCard(
                    dailyAmounts = state.currentMonthDailyAmounts,
                    currentDate = state.currentDate
                )
            }
        }
    }
}

@Composable
private fun NanzhufengHero(screenWidth: Dp) {
    val colors = LocalAppSkinTokens.current
    val recipe = LocalAppSkinVisualRecipe.current
    BoxWithConstraints(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val cardWidth = heroCardWidthFor(screenWidth, maxWidth)
        val cardHeight = heroCardHeightFor(screenWidth, cardWidth)
        Card(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight),
            shape = HeroCardShape,
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, recipe.headerChromeColor.copy(alpha = 0.26f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                AppSkinHeaderArtwork(recipe, Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    recipe.headerTextScrimColor.copy(alpha = recipe.headerTextScrimAlpha),
                                    recipe.headerTextScrimColor.copy(alpha = recipe.headerTextScrimAlpha * 0.62f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(HeroContentPadding)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = "南枫记",
                            style = MaterialTheme.typography.titleMedium,
                            color = recipe.headerContentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "轻量记账 · 平台消费自动归集",
                            style = MaterialTheme.typography.bodySmall,
                            color = recipe.headerContentColor.copy(alpha = 0.86f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroPill("自动归集", colors.primaryAccent, recipe.headerContentColor, recipe.headerChromeColor)
                            HeroPill("统一人民币", colors.secondaryAccent, recipe.headerContentColor, recipe.headerChromeColor)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        colors.textOnHeavy.copy(alpha = 0.34f),
                                        colors.surface.copy(alpha = 0.12f)
                                    )
                                )
                            )
                            .border(1.dp, recipe.headerChromeColor.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 15.dp, vertical = 9.dp)
                    ) {
                        Text(
                            "NZF",
                            color = recipe.headerContentColor,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, accent: Color, contentColor: Color, chromeColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.24f))
            .border(1.dp, chromeColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = contentColor.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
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
    val items = listOf(
        GroupedActionItem(
            key = "today",
            title = "今天消费",
            supportingText = ranges.today,
            compactSupportingText = ranges.compactToday,
            valueText = MoneyText.cny(state.todayTotal),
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
            valueText = MoneyText.cny(state.weekTotal),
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
            valueText = MoneyText.cny(state.monthTotal),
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
            valueText = MoneyText.cny(state.yearTotal),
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
    currentDate: LocalDate
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val dailyRows = buildMonthlyDailySpend(dailyAmounts, currentDate)
    val total = dailyRows.sumOf { it.amount }
    var selectedDay by remember(dailyRows.size, currentDate.dayOfMonth) {
        mutableStateOf(currentDate.dayOfMonth.coerceIn(1, dailyRows.size.coerceAtLeast(1)))
    }
    val selectedDaySafe = selectedDay.coerceIn(1, dailyRows.size.coerceAtLeast(1))
    val selectedAmount = dailyRows.getOrNull(selectedDaySafe - 1)?.amount ?: 0.0
    val selectedGlow by animateFloatAsState(
        targetValue = if (selectedAmount > 0.0) 1.08f else 0.92f,
        animationSpec = FluidSpring,
        label = "monthly-daily-selected-glow"
    )
    val shape = RoundedCornerShape(24.dp)
    val density = LocalDensity.current
    fun selectDayFromX(x: Float, chartWidth: Int) {
        val left = with(density) { 18.dp.toPx() }
        val right = chartWidth.toFloat() - with(density) { 12.dp.toPx() }
        val usableWidth = (right - left).coerceAtLeast(1f)
        val fraction = ((x - left) / usableWidth).coerceIn(0f, 1f)
        val nextDay = (fraction * (dailyRows.size - 1).coerceAtLeast(1)).roundToInt() + 1
        if (nextDay != selectedDay) {
            selectedDay = nextDay
            haptics.perform(AppHapticEvent.SNAP)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .whiteCardShadow(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(colors.calendarSurface, colors.calendarSurface)
                    )
                )
                .padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("本月每日支出统计", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("${currentDate.monthValue}月 · 总支出 ${MoneyText.cny(total)}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.secondaryAccent.copy(alpha = 0.22f),
                                    colors.error.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .border(1.dp, colors.secondaryAccent.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(MoneyText.cny(selectedAmount), style = MaterialTheme.typography.bodySmall, color = colors.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.85f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.primaryAccent.copy(alpha = 0.030f),
                                colors.secondaryAccent.copy(alpha = 0.018f),
                                colors.surface.copy(alpha = 0.98f)
                            )
                        )
                    )
                    .border(1.dp, colors.outline.copy(alpha = 0.58f), RoundedCornerShape(18.dp))
                    .padding(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(dailyRows.size) {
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
                            .weight(1f)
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
    val maxAmount = (rows.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    Canvas(modifier = modifier) {
        val left = 18.dp.toPx()
        val right = size.width - 12.dp.toPx()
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
    val colors = LocalAppSkinTokens.current
    val count = rows.size.coerceAtLeast(1)
    val selectedFraction = (selectedDay - 1).toFloat() / (count - 1).coerceAtLeast(1).toFloat()
    BoxWithConstraints(
        modifier = modifier.height(25.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            rows.filter { row ->
                row.day == 1 || row.day == rows.size || (row.day - 1) % 3 == 0
            }.forEach { row ->
                MonthAxisLabel("%02d".format(row.day))
            }
        }

        Box(
            modifier = Modifier
                .offset(x = (maxWidth - 30.dp) * selectedFraction)
                .width(30.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.secondaryAccent.copy(alpha = 0.18f))
                .border(1.dp, colors.secondaryAccent.copy(alpha = 0.22f), RoundedCornerShape(11.dp))
                .padding(vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "%02d".format(selectedDay),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryAccent,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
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
