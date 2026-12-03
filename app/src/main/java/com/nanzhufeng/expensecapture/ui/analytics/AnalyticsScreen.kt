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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.height
import com.nanzhufeng.expensecapture.ui.home.AppSkinHeaderArtwork
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe
import com.nanzhufeng.expensecapture.ui.common.MaterialPageHeader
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.repository.ExpenseRankingSort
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
    onBack: () -> Unit,
    state: AnalyticsUiState,
    onRangeChange: (ReportRange, String, String) -> Unit,
    onChartModeChange: (ChartMode) -> Unit,
    onBarModeChange: (BarMode) -> Unit,
    onOpenDetail: (ReportDrilldown) -> Unit,
    onCreateExpense: () -> Unit,
    modifier: Modifier = Modifier,
    onRankingSortChange: (ExpenseRankingSort) -> Unit = {},
    onPreviousRankingPage: () -> Unit = {},
    onNextRankingPage: () -> Unit = {},
    onRetryRanking: () -> Unit = {},
    onOpenExpense: (ExpenseEntity) -> Unit = {}
) {
    val colors = LocalAppSkinTokens.current
    val recipe = LocalAppSkinVisualRecipe.current
    val density = LocalDensity.current
    var heroHeight by remember { mutableIntStateOf(0) }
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
    val contentScroll = rememberScrollState()
    var lastRankingScrollKey by rememberSaveable { mutableStateOf("") }
    val rankingScrollKey = "${state.rankingRequest.sort}:${state.rankingRequest.offset}:$range:$customStart:$customEnd"
    LaunchedEffect(chartMode, rankingScrollKey) {
        if (chartMode == ChartMode.RANKING && rankingScrollKey != lastRankingScrollKey) {
            contentScroll.scrollTo(0)
            lastRankingScrollKey = rankingScrollKey
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        AppSkinHeaderArtwork(recipe = recipe, trackHeaderContrast = true,
            modifier = Modifier.fillMaxWidth().height(with(density) { heroHeight.toDp() } + 24.dp)
                .blur(radius = sheetBackdropBlur, edgeTreatment = BlurredEdgeTreatment.Unbounded))
        Column(
            modifier = Modifier.fillMaxSize().blur(radius = sheetBackdropBlur, edgeTreatment = BlurredEdgeTreatment.Unbounded)
        ) {
            Column(Modifier.onSizeChanged { heroHeight = it.height }) {
                MaterialPageHeader(title = chartMode.label, onBack = onBack, circleBackButton = true) {}
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(colors.surface)
                    .verticalScroll(contentScroll)
                    .padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state.status) {
                    AnalyticsReadStatus.LOADING -> Text(if (chartMode == ChartMode.RANKING) "正在更新排行…" else "正在更新图表…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    AnalyticsReadStatus.ERROR -> Text(state.errorMessage ?: "图表读取失败", color = colors.error, style = MaterialTheme.typography.bodySmall)
                    AnalyticsReadStatus.READY, AnalyticsReadStatus.EMPTY -> Unit
                }
                Crossfade(targetState = chartMode, label = "report-chart-mode") { mode ->
                    val chartRows = reportRowsFor(state, barMode)
                    when (mode) {
                        ChartMode.PIE -> DonutChart(
                            title = if (barMode == BarMode.CATEGORY) "分类支出" else "${barMode.shortLabel}支出", total = state.totalCny, rows = chartRows,
                            onCreateExpense = onCreateExpense,
                            onRowClick = { label -> onOpenDetail(ReportDrilldown("$label 明细", state.detailQuery(barMode, label))) }
                        )
                        ChartMode.BAR -> if (state.status == AnalyticsReadStatus.READY || state.status == AnalyticsReadStatus.EMPTY) {
                            val rows = if (barMode == BarMode.SUBCATEGORY) {
                                state.subcategoryDistribution.map { row ->
                                    val parentLabel = row.category.l1.label
                                    BarChartRow(row.label, row.amountCny, subtitle = parentLabel) {
                                        onOpenDetail(
                                            ReportDrilldown("$parentLabel · ${row.label}", state.detailQuery(row.category))
                                        )
                                    }
                                }
                            } else {
                                chartRows.map { (label, amount) ->
                                    BarChartRow(label, amount) {
                                        onOpenDetail(ReportDrilldown("$label 明细", state.detailQuery(barMode, label)))
                                    }
                                }
                            }
                            val hasPendingRates = barMode == BarMode.SUBCATEGORY && state.pendingForeignRateCount > 0
                            if (hasPendingRates) {
                                Text(
                                    "${state.pendingForeignRateCount} 笔外币待补汇率，暂不计入金额",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            HorizontalBarChart(
                                title = barMode.label,
                                rows = rows,
                                onCreateExpense = onCreateExpense,
                                emptyMessage = if (barMode == BarMode.SUBCATEGORY && state.recordCount > 0) {
                                    "当前范围内暂无可统计的二级支出"
                                } else null
                            )
                        }
                        ChartMode.RANKING -> ExpenseRankingList(
                            state = state, onOpenExpense = onOpenExpense,
                            onPrevious = onPreviousRankingPage, onNext = onNextRankingPage, onRetry = onRetryRanking
                        )
                    }
                }
            }
        }

        ReportBottomFilterBar(
            range = reportRangeLabel(range, customStart, customEnd),
            chartMode = chartMode.label,
            dimension = when {
                chartMode == ChartMode.RANKING -> state.rankingRequest.sort.label
                chartMode == ChartMode.PIE && barMode == BarMode.CATEGORY -> "分类"
                else -> barMode.shortLabel
            },
            ranking = chartMode == ChartMode.RANKING,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .blur(
                    radius = sheetBackdropBlur,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded
                )
                .padding(horizontal = 16.dp)
                .padding(bottom = 6.dp),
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
                rankingSort = state.rankingRequest.sort,
                onRankingSort = { onRankingSortChange(it); dismissSheet() },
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
    ranking: Boolean,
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
                onOpen(if (ranking) ReportFilterSheet.SORT else ReportFilterSheet.DIMENSION)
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
    rankingSort: ExpenseRankingSort,
    onRankingSort: (ExpenseRankingSort) -> Unit,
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
                ReportFilterSheet.SORT -> ExpenseRankingSort.entries.forEach { item ->
                    ReportSheetOption(item.label, item == rankingSort, colors.primaryAccent, FlatIconKind.STATS_ALL) { onRankingSort(item) }
                }
                ReportFilterSheet.DIMENSION -> BarMode.entries.filter { item ->
                    item != BarMode.MERCHANT && (item != BarMode.SUBCATEGORY || chartMode == ChartMode.BAR)
                }.forEach { item ->
                    val label = if (item == BarMode.CATEGORY && chartMode == ChartMode.PIE) "分类排行" else item.label
                    ReportSheetOption(label, item == barMode, barModeAccent(item), iconKindForBarMode(item)) { onBarMode(item) }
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

private fun reportSheetAccent(sheet: ReportFilterSheet): Color = when (sheet) {
    ReportFilterSheet.RANGE -> SuishoujiColors.WarmOrange
    ReportFilterSheet.CHART -> SuishoujiColors.MossGreen
    ReportFilterSheet.DIMENSION, ReportFilterSheet.SORT -> SuishoujiColors.MistBlue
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
    CHART("展示方式"),
    DIMENSION("统计维度"),
    SORT("金额排序")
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
internal fun ReportDetailLoadTrigger(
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

private fun chartModeMark(mode: ChartMode): String = when (mode) {
    ChartMode.PIE -> "图"
    ChartMode.BAR -> "条"
    ChartMode.RANKING -> "榜"
}

private fun chartModeAccent(mode: ChartMode): Color = when (mode) {
    ChartMode.PIE -> SuishoujiColors.MossGreen
    ChartMode.BAR -> SuishoujiColors.MistBlue
    ChartMode.RANKING -> SuishoujiColors.WarmOrange
}

private fun barModeMark(mode: BarMode): String = when (mode) {
    BarMode.CATEGORY, BarMode.SUBCATEGORY -> "类"
    BarMode.MERCHANT -> "商"
    BarMode.SOURCE -> "源"
    BarMode.CURRENCY -> "币"
}

private fun barModeAccent(mode: BarMode): Color = when (mode) {
    BarMode.CATEGORY, BarMode.SUBCATEGORY -> SuishoujiColors.MistBlue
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
    when (mode) {
        ChartMode.PIE -> SelectionIconKey.PIE
        ChartMode.BAR -> SelectionIconKey.BAR
        ChartMode.RANKING -> SelectionIconKey.ALL
    }
)

private fun iconKindForBarMode(mode: BarMode): FlatIconKind = iconKindForSelection(
    when (mode) {
        BarMode.CATEGORY, BarMode.SUBCATEGORY -> SelectionIconKey.CATEGORY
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
    BarMode.SUBCATEGORY -> emptyList()
    BarMode.MERCHANT -> state.merchantRanking
    BarMode.SOURCE -> state.sourceRanking
    BarMode.CURRENCY -> state.currencyDistribution
}
