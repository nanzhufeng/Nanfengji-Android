package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.ui.capture.ExpenseCard
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.capture.SelectionIconKey
import com.nanzhufeng.expensecapture.ui.capture.iconKindForSelection
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.FilterBar
import com.nanzhufeng.expensecapture.ui.common.FilterBarItemSpec
import com.nanzhufeng.expensecapture.ui.common.SelectionSheetOption
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomFilterBarBottomInset
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomNavigationContentInset
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsUiState
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsReadStatus
import com.nanzhufeng.expensecapture.viewmodel.BarMode
import com.nanzhufeng.expensecapture.viewmodel.ChartMode
import com.nanzhufeng.expensecapture.viewmodel.ReportDetailUiState
import com.nanzhufeng.expensecapture.viewmodel.ReportRange
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ReportDrilldown(
    val title: String,
    val query: LedgerQuery
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: AnalyticsUiState,
    onRangeChange: (ReportRange, String, String) -> Unit,
    onChartModeChange: (ChartMode) -> Unit,
    onBarModeChange: (BarMode) -> Unit,
    onOpenDetail: (ReportDrilldown) -> Unit,
    onCreateExpense: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var activeSheet by rememberSaveable { mutableStateOf<ReportFilterSheet?>(null) }
    var sheetBackdropVisible by rememberSaveable { mutableStateOf(false) }
    val sheetBackdropProgress by animateFloatAsState(
        targetValue = if (sheetBackdropVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (sheetBackdropVisible) 210 else 140,
            easing = if (sheetBackdropVisible) {
                CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            } else {
                CubicBezierEasing(0.40f, 0f, 1f, 1f)
            }
        ),
        label = "analytics-sheet-backdrop"
    )
    val sheetBackdropBlur = 1.dp * sheetBackdropProgress
    val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    val dismissSheet: () -> Unit = {
        sheetBackdropVisible = false
        sheetScope.launch {
            filterSheetState.hide()
            activeSheet = null
        }
    }
    val range = state.range
    val customStart = state.customStart
    val customEnd = state.customEnd
    val chartMode = state.chartMode
    val barMode = state.barMode

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .blur(
                    radius = sheetBackdropBlur,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 40.dp, bottom = MainBottomNavigationContentInset + 58.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text("图表", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            when (state.status) {
                AnalyticsReadStatus.LOADING -> Text("正在更新图表…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                AnalyticsReadStatus.ERROR -> Text(state.errorMessage ?: "图表读取失败", color = colors.error, style = MaterialTheme.typography.bodySmall)
                AnalyticsReadStatus.READY, AnalyticsReadStatus.EMPTY -> Unit
            }

            ReportTotalCard(
                total = state.totalCny,
                count = state.recordCount,
                rangeLabel = reportRangeLabel(range, customStart, customEnd),
                onClick = {
                    onOpenDetail(
                        ReportDrilldown(
                            title = "总支出明细",
                            query = state.query
                        )
                    )
                }
            )

            Crossfade(targetState = chartMode, label = "report-chart-mode") { mode ->
                when (mode) {
                    ChartMode.PIE -> ReportCard {
                        val chartRows = reportRowsFor(state, barMode)
                        DonutChart(
                            title = "${barMode.shortLabel}支出",
                            total = state.totalCny,
                            rows = chartRows,
                            onCreateExpense = onCreateExpense,
                            onRowClick = { label ->
                                onOpenDetail(
                                    ReportDrilldown(
                                        title = "$label 明细",
                                        query = state.detailQuery(barMode, label)
                                    )
                                )
                            }
                        )
                    }

                    ChartMode.BAR -> ReportCard {
                        val chartRows = reportRowsFor(state, barMode)
                        HorizontalBarChart(
                            title = barMode.label,
                            rows = chartRows,
                            onCreateExpense = onCreateExpense,
                            onRowClick = { label ->
                                onOpenDetail(ReportDrilldown(title = "$label 明细", query = state.detailQuery(barMode, label)))
                            }
                        )
                    }
                }
            }
        }

        ReportBottomFilterBar(
            range = reportRangeLabel(range, customStart, customEnd),
            chartMode = chartMode.label,
            dimension = barMode.shortLabel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .blur(
                    radius = sheetBackdropBlur,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded
                )
                .padding(horizontal = 16.dp)
                .padding(bottom = MainBottomFilterBarBottomInset),
            onOpen = {
                activeSheet = it
                sheetBackdropVisible = true
            }
        )

        if (sheetBackdropProgress > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.scrim.copy(alpha = 0.38f * sheetBackdropProgress))
            )
        }

        activeSheet?.let { sheet ->
            ReportFilterSheet(
                sheet = sheet,
                range = range,
                chartMode = chartMode,
                barMode = barMode,
                customStart = customStart,
                customEnd = customEnd,
                sheetState = filterSheetState,
                onDismiss = dismissSheet,
                onRange = {
                    onRangeChange(it, customStart, customEnd)
                    if (it != ReportRange.CUSTOM) dismissSheet()
                },
                onChartMode = {
                    onChartModeChange(it)
                    dismissSheet()
                },
                onBarMode = {
                    onBarModeChange(it)
                    dismissSheet()
                },
                onCustomStart = { onRangeChange(ReportRange.CUSTOM, it, customEnd) },
                onCustomEnd = { onRangeChange(ReportRange.CUSTOM, customStart, it) }
            )
        }
    }
}

@Composable
private fun ReportBottomFilterBar(
    range: String,
    chartMode: String,
    dimension: String,
    modifier: Modifier = Modifier,
    onOpen: (ReportFilterSheet) -> Unit
) {
    FilterBar(
        modifier = modifier,
        items = listOf(
            FilterBarItemSpec("range", range, SuishoujiColors.WarmOrange) {
                onOpen(ReportFilterSheet.RANGE)
            },
            FilterBarItemSpec("chart", chartMode, SuishoujiColors.MossGreen) {
                onOpen(ReportFilterSheet.CHART)
            },
            FilterBarItemSpec("dimension", dimension, SuishoujiColors.MistBlue) {
                onOpen(ReportFilterSheet.DIMENSION)
            }
        )
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ReportFilterSheet(
    sheet: ReportFilterSheet,
    range: ReportRange,
    chartMode: ChartMode,
    barMode: BarMode,
    customStart: String,
    customEnd: String,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onRange: (ReportRange) -> Unit,
    onChartMode: (ChartMode) -> Unit,
    onBarMode: (BarMode) -> Unit,
    onCustomStart: (String) -> Unit,
    onCustomEnd: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.modalSurface,
        scrimColor = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(sheet.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            when (sheet) {
                ReportFilterSheet.RANGE -> {
                    ReportRange.entries.forEach { item ->
                        ReportSheetOption(item.label, item == range, reportRangeAccent(item), iconKindForReportRange(item)) {
                            onRange(item)
                        }
                    }
                    if (range == ReportRange.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CalendarDateButton(
                                label = "开始",
                                value = customStart,
                                onValueChange = onCustomStart,
                                fallback = LocalDate.now().withDayOfYear(1),
                                modifier = Modifier.weight(1f)
                            )
                            CalendarDateButton(
                                label = "结束",
                                value = customEnd,
                                onValueChange = onCustomEnd,
                                fallback = LocalDate.now(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                ReportFilterSheet.CHART -> ChartMode.entries.forEach { item ->
                    ReportSheetOption(item.label, item == chartMode, chartModeAccent(item), iconKindForChartMode(item)) { onChartMode(item) }
                }
                ReportFilterSheet.DIMENSION -> BarMode.entries.forEach { item ->
                    ReportSheetOption(item.label, item == barMode, barModeAccent(item), iconKindForBarMode(item)) { onBarMode(item) }
                }
            }
        }
    }
}

@Composable
private fun ReportSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconKind: FlatIconKind,
    onClick: () -> Unit
) = SelectionSheetOption(
    label = label,
    selected = selected,
    accent = accent,
    icon = { FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(18.dp)) },
    onClick = onClick
)

@Composable
private fun ReportTotalCard(
    total: Double,
    count: Int,
    rangeLabel: String,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.surfaceRaised,
                            colors.surface,
                            colors.background
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("总支出", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                Text(
                    MoneyText.cny(total),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricPill("范围", rangeLabel, SuishoujiColors.WarmOrange)
                    ReportMetricPill("流水", "${count}条", SuishoujiColors.MossGreen)
                    ReportMetricPill("口径", "人民币", SuishoujiColors.MistBlue)
                }
            }
        }
    }
}

@Composable
private fun ReportMetricPill(label: String, value: String, accent: Color) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(colors.surfaceRaised)
            .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent.copy(alpha = 0.92f), fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary.copy(alpha = 0.88f), fontWeight = FontWeight.Bold)
    }
}

private fun reportSheetAccent(sheet: ReportFilterSheet): Color = when (sheet) {
    ReportFilterSheet.RANGE -> SuishoujiColors.WarmOrange
    ReportFilterSheet.CHART -> SuishoujiColors.MossGreen
    ReportFilterSheet.DIMENSION -> SuishoujiColors.MistBlue
}

private fun reportRangeLabel(range: ReportRange, customStart: String, customEnd: String): String {
    if (range != ReportRange.CUSTOM) return range.label
    return when {
        customStart.isNotBlank() && customEnd.isNotBlank() -> "自定义"
        else -> "自定义"
    }
}

private enum class ReportFilterSheet(val title: String) {
    RANGE("时间范围"),
    CHART("图表类型"),
    DIMENSION("统计维度")
}

@Composable
private fun CalendarDateButton(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    fallback: LocalDate,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val datePickerColors = appDatePickerColors()
    val datePickerState = rememberAppDatePickerState()
    val formatter = DateTimeFormatter.ISO_LOCAL_DATE
    val date = runCatching { LocalDate.parse(value, formatter) }.getOrDefault(fallback)
    AppDatePickerHost(datePickerState, datePickerColors)
    GlassCard(
        modifier = modifier.clickable {
            datePickerState.showAppDatePicker(date) { year, month, dayOfMonth ->
                onValueChange(LocalDate.of(year, month + 1, dayOfMonth).format(formatter))
            }
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text(
                text = value.ifBlank { fallback.format(formatter) },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ReportDetailScreen(
    state: ReportDetailUiState,
    onBack: () -> Unit,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetry: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var recordClickEnabled by remember(state.title) { mutableStateOf(false) }
    LaunchedEffect(state.title) {
        delay(350)
        recordClickEnabled = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary, modifier = Modifier.clickable(onClick = onBack))
            Column {
                Text(state.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("${state.totalCount} 条流水", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (state.errorMessage != null) {
                item {
                    Text(
                        state.errorMessage,
                        color = colors.error,
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onRetry).padding(10.dp)
                    )
                }
            }
            itemsIndexed(items = state.window.items) { index, expense ->
                ReportDetailLoadTrigger(index, state.window.items.size, onLoadMore)
                ExpenseCard(
                    expense = expense,
                    onClick = { if (recordClickEnabled) onOpenEditor(expense) },
                    onCopy = { onDuplicateExpense(expense) },
                    onRefund = { onRefundExpense(expense) },
                    onDelete = { onDeleteExpense(expense) }
                )
            }
        }
    }
}

@Composable
private fun ReportDetailLoadTrigger(
    index: Int,
    size: Int,
    onLoadMore: (LedgerPageDirection) -> Unit
) {
    LaunchedEffect(index, size) {
        if (size == 0) return@LaunchedEffect
        if (index <= 8) onLoadMore(LedgerPageDirection.NEWER)
        if (index >= size - 9) onLoadMore(LedgerPageDirection.OLDER)
    }
}

@Composable
private fun ReportCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        val contentModifier = if (onClick != null) {
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(14.dp)
        } else {
            Modifier.padding(14.dp)
        }
        Column(
            modifier = contentModifier,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            content()
        }
    }
}

private fun chartModeMark(mode: ChartMode): String = when (mode) {
    ChartMode.PIE -> "图"
    ChartMode.BAR -> "条"
}

private fun chartModeAccent(mode: ChartMode): Color = when (mode) {
    ChartMode.PIE -> SuishoujiColors.MossGreen
    ChartMode.BAR -> SuishoujiColors.MistBlue
}

private fun barModeMark(mode: BarMode): String = when (mode) {
    BarMode.CATEGORY -> "类"
    BarMode.MERCHANT -> "商"
    BarMode.SOURCE -> "源"
    BarMode.CURRENCY -> "币"
}

private fun barModeAccent(mode: BarMode): Color = when (mode) {
    BarMode.CATEGORY -> SuishoujiColors.MistBlue
    BarMode.MERCHANT -> SuishoujiColors.WarmOrange
    BarMode.SOURCE -> SuishoujiColors.MossGreen
    BarMode.CURRENCY -> SuishoujiColors.SoftPurple
}

private fun reportRangeMark(range: ReportRange): String = when (range) {
    ReportRange.TODAY -> "今"
    ReportRange.WEEK -> "周"
    ReportRange.MONTH -> "月"
    ReportRange.YEAR -> "年"
    ReportRange.ALL -> "全"
    ReportRange.CUSTOM -> "自"
}

private fun iconKindForReportRange(range: ReportRange): FlatIconKind = iconKindForSelection(
    when (range) {
        ReportRange.TODAY -> SelectionIconKey.TODAY
        ReportRange.WEEK -> SelectionIconKey.WEEK
        ReportRange.MONTH -> SelectionIconKey.MONTH
        ReportRange.YEAR -> SelectionIconKey.YEAR
        ReportRange.ALL -> SelectionIconKey.ALL
        ReportRange.CUSTOM -> SelectionIconKey.CUSTOM
    }
)

private fun iconKindForChartMode(mode: ChartMode): FlatIconKind = iconKindForSelection(
    if (mode == ChartMode.PIE) SelectionIconKey.PIE else SelectionIconKey.BAR
)

private fun iconKindForBarMode(mode: BarMode): FlatIconKind = iconKindForSelection(
    when (mode) {
        BarMode.CATEGORY -> SelectionIconKey.CATEGORY
        BarMode.MERCHANT -> SelectionIconKey.MERCHANT
        BarMode.SOURCE -> SelectionIconKey.PLATFORM
        BarMode.CURRENCY -> SelectionIconKey.CURRENCY
    }
)

private fun reportRangeAccent(range: ReportRange): Color = when (range) {
    ReportRange.TODAY -> SuishoujiColors.DustyRed
    ReportRange.WEEK -> SuishoujiColors.WarmOrange
    ReportRange.MONTH -> SuishoujiColors.MistBlue
    ReportRange.YEAR -> SuishoujiColors.MossGreen
    ReportRange.ALL -> SuishoujiColors.WarmOrange
    ReportRange.CUSTOM -> SuishoujiColors.SoftPurple
}

private fun reportRowsFor(state: AnalyticsUiState, mode: BarMode): List<Pair<String, Double>> = when (mode) {
    BarMode.CATEGORY -> state.categoryDistribution
    BarMode.MERCHANT -> state.merchantRanking
    BarMode.SOURCE -> state.sourceRanking
    BarMode.CURRENCY -> state.currencyDistribution
}
