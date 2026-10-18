package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import com.nanzhufeng.expensecapture.ui.home.AppSkinHeaderArtwork
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe
import com.nanzhufeng.expensecapture.ui.theme.forMutedPageBackground
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.nanzhufeng.expensecapture.ui.common.AppBackIcon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.domain.finance.cnyAmountOrNull
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.FilterBar
import com.nanzhufeng.expensecapture.ui.common.FilterBarItemSpec
import com.nanzhufeng.expensecapture.ui.common.SelectionSheetOption
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.common.categoryAccent
import com.nanzhufeng.expensecapture.ui.common.categoryMark
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.common.softLayerShadow
import com.nanzhufeng.expensecapture.ui.common.sourceAccent
import com.nanzhufeng.expensecapture.ui.common.sourceMark
import com.nanzhufeng.expensecapture.ui.common.filterChipSurface
import com.nanzhufeng.expensecapture.ui.common.tintedListBorder
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.viewmodel.LedgerGroupMode
import com.nanzhufeng.expensecapture.viewmodel.LedgerGroupSummary
import com.nanzhufeng.expensecapture.viewmodel.LedgerPresentationMode
import com.nanzhufeng.expensecapture.viewmodel.LedgerReadStatus
import com.nanzhufeng.expensecapture.viewmodel.LedgerUiState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun CapturePanelScreen(
    onBack: () -> Unit,
    state: LedgerUiState,
    interactionState: LedgerInteractionState,
    selectedDateFilter: LedgerDateFilter,
    onDateFilterChange: (LedgerDateFilter) -> Unit,
    onGroupModeChange: (LedgerGroupMode) -> Unit,
    onSourceFilterChange: (Set<SourceType>) -> Unit,
    onCategoryFilterChange: (L1Category?) -> Unit,
    onSearch: () -> Unit,
    onExpandGroup: (String) -> Unit,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetryPage: () -> Unit,
    onRetryRead: () -> Unit,
    onCreateExpense: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier,
    pendingActionIds: Set<Long> = emptySet()
) {
    val colors = LocalAppSkinTokens.current
    val groupMode = interactionState.groupMode
    val sourceFilter = interactionState.sourceFilter
    val categoryFilter = interactionState.categoryFilter
    val customStart = interactionState.customStart
    val customEnd = interactionState.customEnd
    val listState = interactionState.listState
    val scope = rememberCoroutineScope()
    val isFlatDailySpending = state.presentationMode == LedgerPresentationMode.FLAT_DAILY_SPENDING
    val isDailyList = !isFlatDailySpending && groupMode == LedgerGroupMode.DAY
    val isSearchResults = state.filters.searchText.isNotBlank()
    var heroHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val recipe = LocalAppSkinVisualRecipe.current
    val groups = remember(state.groups, state.expandedGroupKey, state.window.items, groupMode) {
        state.groups.map { summary ->
            summary.toLedgerGroup(
                mode = groupMode,
                rows = if (summary.key == state.expandedGroupKey) state.window.items else emptyList()
            )
        }
    }
    val windowIndexById = remember(state.window.items) {
        state.window.items.mapIndexed { index, expense -> expense.id to index }.toMap()
    }

    LaunchedEffect(groups.firstOrNull()?.key, state.expandedGroupKey, isFlatDailySpending, isDailyList, isSearchResults) {
        val firstKey = groups.firstOrNull()?.key
        if (!isFlatDailySpending && !isDailyList && !isSearchResults && !interactionState.hasInitializedExpansion && state.expandedGroupKey == null && firstKey != null) {
            interactionState.expandedGroupKey = firstKey
            interactionState.hasInitializedExpansion = true
            onExpandGroup(firstKey)
        }
    }

    fun resetExpansion() {
        interactionState.resetExpansion()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        AppSkinHeaderArtwork(
            recipe = recipe,
            trackHeaderContrast = true,
            modifier = Modifier.fillMaxWidth().height(with(density) { heroHeight.toDp() } + 24.dp)
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.onSizeChanged { heroHeight = it.height }) {
                LedgerHeader(
                    onBack = onBack,
                    onSearch = onSearch,
                    summary = state.summary,
                    summaryAvailable = state.status == LedgerReadStatus.READY || state.status == LedgerReadStatus.EMPTY
                )


            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = if (isFlatDailySpending) 12.dp else 64.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                // The viewport owns the continuous surface and outline, not recycled rows.
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(colors.surface)
            ) {
                if (isSearchResults || isDailyList) {
                    searchResultContent(
                        state = state,
                        search = isSearchResults,
                        windowIndexById = windowIndexById,
                        onLoadMore = onLoadMore,
                        onRetryPage = onRetryPage,
                        onRetryRead = onRetryRead,
                        onOpenEditor = onOpenEditor,
                        onDuplicateExpense = onDuplicateExpense,
                        onRefundExpense = onRefundExpense,
                        onDeleteExpense = onDeleteExpense,
                        pendingActionIds = pendingActionIds
                    )
                } else if (isFlatDailySpending) {
                    flatDailySpendingContent(
                        state = state,
                        windowIndexById = windowIndexById,
                        onLoadMore = onLoadMore,
                        onRetryPage = onRetryPage,
                        onRetryRead = onRetryRead,
                        onCreateExpense = onCreateExpense,
                        onOpenEditor = onOpenEditor,
                        onDuplicateExpense = onDuplicateExpense,
                        onRefundExpense = onRefundExpense,
                        onDeleteExpense = onDeleteExpense,
                        pendingActionIds = pendingActionIds
                    )
                } else {
                if (groups.isEmpty() || state.status == LedgerReadStatus.ERROR) {
                    item {
                        when (state.status) {
                            LedgerReadStatus.LOADING -> LedgerReadStateHint("正在读取流水…")
                            LedgerReadStatus.ERROR -> LedgerReadStateHint(
                                state.errorMessage ?: "读取失败，可重试",
                                onClick = onRetryRead
                            )
                            LedgerReadStatus.EMPTY, LedgerReadStatus.READY -> {
                                if (state.filters.searchText.isNotBlank()) {
                                    LedgerReadStateHint("没有找到“${state.filters.searchText.trim()}”，换个关键词试试")
                                } else {
                                    EmptyLedgerHint(onCreateExpense)
                                }
                            }
                        }
                    }
                }
                if (state.errorMessage != null && state.status != LedgerReadStatus.ERROR) {
                    item(key = "ledger-refresh-error") {
                        LedgerReadStateHint(state.errorMessage, onClick = onRetryRead)
                    }
                }

                groups.forEachIndexed { groupIndex, group ->
                    item(key = "group-${group.key}") {
                        LedgerGroupCard(
                            group = group,
                            first = groupIndex == 0,
                            expanded = state.expandedGroupKey == group.key,
                            onClick = {
                                val currentExpandedKey = state.expandedGroupKey
                                val targetIndex = groupHeaderIndex(groups, group.key)
                                interactionState.expandedGroupKey = if (currentExpandedKey == group.key) null else group.key
                                interactionState.hasInitializedExpansion = true
                                onExpandGroup(group.key)
                                scope.launch {
                                    listState.animateScrollToItem(targetIndex)
                                }
                            }
                        )
                    }

                    if (state.expandedGroupKey == group.key) {
                        group.rows.groupBy { dayKey(it.timestamp) }.forEach { (day, dayRows) ->
                            item(key = "day-${group.key}-$day") {
                                DaySectionHeader(dayRows.first().timestamp, dayRows)
                            }
                            itemsIndexed(dayRows, key = { _, expense -> expenseStableKey(group.key, expense) }) { _, expense ->
                                LedgerWindowLoadTrigger(
                                    index = windowIndexById[expense.id] ?: 0,
                                    size = state.window.items.size,
                                    onLoadMore = onLoadMore
                                )
                                ExpenseCard(
                                    expense = expense,
                                    onClick = { onOpenEditor(expense) },
                                    onCopy = { onDuplicateExpense(expense) },
                                    onRefund = { onRefundExpense(expense) },
                                    onDelete = { onDeleteExpense(expense) },
                                    busy = expense.id in pendingActionIds,
                                    embedded = true,
                                    sectionEnd = expense == group.rows.lastOrNull()
                                )
                            }
                        }
                        if (state.loadingDirection != null || state.pageError != null) {
                            item(key = "page-state-${group.key}") {
                                LedgerPageStateHint(
                                    loading = state.loadingDirection != null,
                                    error = state.pageError,
                                    onRetry = onRetryPage
                                )
                            }
                        }
                    }
                }
                }
            }

        }

        if (!isFlatDailySpending) {
            LedgerBottomFilterBar(
                groupMode = groupMode,
                sourceFilter = sourceFilter,
                categoryFilter = categoryFilter,
                range = selectedDateFilter,
                rangeLabel = ledgerRangeLabel(selectedDateFilter, customStart, customEnd),
                onOpen = { interactionState.activeSheet = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 6.dp)
            )
        }

        interactionState.activeSheet?.let { sheet ->
            LedgerFilterSheet(
                sheet = sheet,
                groupMode = groupMode,
                sourceFilter = sourceFilter,
                categoryFilter = categoryFilter,
                range = selectedDateFilter,
                customStart = customStart,
                customEnd = customEnd,
                onDismiss = { interactionState.activeSheet = null },
                onGroupMode = {
                    interactionState.groupMode = it
                    resetExpansion()
                    onGroupModeChange(it)
                    interactionState.activeSheet = null
                },
                onRange = {
                    onDateFilterChange(it)
                    resetExpansion()
                    if (it != LedgerDateFilter.CUSTOM) interactionState.activeSheet = null
                },
                onCustomStart = {
                    interactionState.customStart = it
                    if (selectedDateFilter != LedgerDateFilter.CUSTOM) onDateFilterChange(LedgerDateFilter.CUSTOM)
                    resetExpansion()
                },
                onCustomEnd = {
                    interactionState.customEnd = it
                    if (selectedDateFilter != LedgerDateFilter.CUSTOM) onDateFilterChange(LedgerDateFilter.CUSTOM)
                    resetExpansion()
                },
                onSource = {
                    interactionState.sourceFilter = it
                    resetExpansion()
                    onSourceFilterChange(it.toLedgerSourceSet())
                    interactionState.activeSheet = null
                },
                onCategory = {
                    interactionState.categoryFilter = it
                    resetExpansion()
                    onCategoryFilterChange(it)
                    interactionState.activeSheet = null
                }
            )
        }
    }
}

@Composable
private fun LedgerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(16.dp)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focusRequester.requestFocus(); keyboard?.show() }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(colors.primaryAccent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(44.dp)
            .focusRequester(focusRequester)
            .whiteCardShadow(shape)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.62f), shape)
            .padding(horizontal = 14.dp),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isBlank()) {
                        Text(
                            "搜索备注或分类",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary.copy(alpha = 0.72f)
                        )
                    }
                    innerTextField()
                }
                if (query.isNotBlank()) {
                    Text(
                        "清除",
                        modifier = Modifier.clickable { onQueryChange("") },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    )
}

class LedgerInteractionState(
    val listState: LazyListState
) {
    var groupMode by mutableStateOf(LedgerGroupMode.MONTH)
    var sourceFilter by mutableStateOf<SourceType?>(null)
    var categoryFilter by mutableStateOf<L1Category?>(null)
    var customStart by mutableStateOf("")
    var customEnd by mutableStateOf("")
    var activeSheet by mutableStateOf<LedgerSheet?>(null)
    var expandedGroupKey by mutableStateOf<String?>(null)
    var hasInitializedExpansion by mutableStateOf(false)

    fun resetExpansion() {
        expandedGroupKey = null
        hasInitializedExpansion = false
    }

    fun resetToDefaults() {
        groupMode = LedgerGroupMode.MONTH
        sourceFilter = null
        categoryFilter = null
        customStart = ""
        customEnd = ""
        activeSheet = null
        resetExpansion()
    }
}

@Composable
fun rememberLedgerInteractionState(): LedgerInteractionState {
    val listState = rememberLazyListState()
    return remember(listState) { LedgerInteractionState(listState) }
}

@Composable
private fun LedgerHeader(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    summary: LedgerSummary,
    summaryAvailable: Boolean
) {
    LedgerHeroHeader(
        summary = summary,
        summaryAvailable = summaryAvailable,
        onBack = onBack,
        onSearch = onSearch
    )
}

@Composable
private fun LedgerGroupExpander(expanded: Boolean, label: String) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(8.dp)
    val ink = colors.readableAccent(colors.secondaryAccent)
    val fill = lerp(colors.surface, ink, if (expanded) 0.14f else 0.065f)
    val outline = lerp(colors.outline, ink, if (expanded) 0.40f else 0.22f)
    // The whole summary card owns the tap target and pressed indication.
    Box(
        modifier = Modifier
            .size(25.6.dp)
            .softLayerShadow(shape = shape, elevation = 1.6.dp, ambientAlpha = 0x06, spotAlpha = 0x0A)
            .clip(shape)
            .background(fill)
            .border(0.8.dp, outline, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (expanded) Icons.Rounded.KeyboardDoubleArrowUp else Icons.Rounded.KeyboardDoubleArrowDown,
            contentDescription = label,
            tint = ink,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun LedgerGroupCard(
    group: LedgerGroup,
    first: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(
        topStart = 24.dp, topEnd = 24.dp,
        bottomStart = if (expanded) 0.dp else 24.dp,
        bottomEnd = if (expanded) 0.dp else 24.dp
    )
    val expenseAccent = colors.secondaryAccent
    // Expanded summaries join the embedded bill surface; collapsed summaries remain cards.
    Box(
        Modifier.fillMaxWidth()
            .background(colors.forMutedPageBackground().background)
            .padding(top = if (first) 0.dp else 4.dp, bottom = if (expanded) 0.dp else 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        group.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(group.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary.copy(alpha = 0.78f))
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "支出 ${MoneyText.plain(group.expense)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = expenseAccent
                    )
                    Text(
                        "收入 ${MoneyText.plain(group.income)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                LedgerGroupExpander(
                    expanded = expanded,
                    label = if (expanded) "收起${group.title}" else "展开${group.title}"
                )
            }
        }
    }
}

@Composable
private fun DaySectionHeader(timestamp: Long, rows: List<ExpenseEntity>, startCard: Boolean = false) {
    val colors = LocalAppSkinTokens.current
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    val spendingRows = rows.filter { it.eventType != EventType.INCOME && it.includedInSpending }
    val expense = spendingRows.mapNotNull(ExpenseEntity::cnyAmountOrNull).sum()
    val hasPendingRate = spendingRows.any { it.currencyCode != "CNY" && it.rateStatus == RateStatus.PENDING }
    LedgerDateSeparator(
        date = date,
        startCard = startCard,
        expenseLabel = if (hasPendingRate) {
            "支出 ${MoneyText.plain(expense)} · 汇率同步中"
        } else {
            "支出 ${MoneyText.plain(expense)}"
        }
    )
}

@Composable
private fun LedgerDateSeparator(date: LocalDate, expenseLabel: String, startCard: Boolean = false) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${date.dayOfMonth}日 ${weekdayLabel(date.dayOfWeek)}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primaryAccent,
            fontWeight = FontWeight.SemiBold
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .weight(1f)
                .height(1.dp)
                .background(colors.divider.copy(alpha = 0.82f), RoundedCornerShape(1.dp))
        )
        Text(
            expenseLabel,
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryAccent,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun LazyListScope.flatDailySpendingContent(
    state: LedgerUiState,
    windowIndexById: Map<Long, Int>,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetryPage: () -> Unit,
    onRetryRead: () -> Unit,
    onCreateExpense: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    pendingActionIds: Set<Long>
) {
    if (state.status == LedgerReadStatus.ERROR) {
        item { LedgerReadStateHint(state.errorMessage ?: "读取失败，可重试", onClick = onRetryRead) }
        if (state.window.items.isEmpty()) return
    }
    if (state.window.items.isEmpty() && state.pageError != null) {
        item { LedgerReadStateHint(state.pageError, onClick = onRetryPage) }
        return
    }
    if (state.window.items.isEmpty() && state.loadingDirection != null) {
        item { LedgerReadStateHint("正在读取消费明细…") }
        return
    }
    val rowsByDay = state.window.items.groupBy { dayKey(it.timestamp) }
    val dailySpending = state.groups.associate { summary ->
        Instant.ofEpochMilli(summary.startInclusive ?: 0L)
            .atZone(ZoneId.systemDefault())
            .toLocalDate() to summary.spendingCny
    }
    val dates = flatDailyDates(state)
    if (dates.isEmpty()) {
        item { EmptyLedgerHint(onCreateExpense) }
        return
    }
    dates.forEachIndexed { dateIndex, date ->
        val rows = rowsByDay[date.format(DateTimeFormatter.ISO_LOCAL_DATE)].orEmpty()
        item(key = "flat-day-$date") {
            FlatDailySectionHeader(date, dailySpending[date], startCard = dateIndex == 0)
        }
        items(rows, key = { expenseStableKey("flat-$date", it) }) { expense ->
            LedgerWindowLoadTrigger(
                index = windowIndexById[expense.id] ?: 0,
                size = state.window.items.size,
                onLoadMore = onLoadMore
            )
            ExpenseCard(
                expense = expense,
                onClick = { onOpenEditor(expense) },
                onCopy = { onDuplicateExpense(expense) },
                onRefund = { onRefundExpense(expense) },
                onDelete = { onDeleteExpense(expense) },
                                    busy = expense.id in pendingActionIds,
                embedded = true,
                sectionEnd = expense == state.window.items.lastOrNull()
            )
        }
    }
    if (state.loadingDirection != null || state.pageError != null) {
        item(key = "flat-page-state") {
            LedgerPageStateHint(
                loading = state.loadingDirection != null,
                error = state.pageError,
                onRetry = onRetryPage
            )
        }
    }
}

private fun LazyListScope.searchResultContent(
    state: LedgerUiState,
    search: Boolean,
    windowIndexById: Map<Long, Int>,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetryPage: () -> Unit,
    onRetryRead: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    pendingActionIds: Set<Long>
) {
    when {
        state.status == LedgerReadStatus.ERROR -> {
            item { LedgerReadStateHint(state.errorMessage ?: "搜索失败，可重试", onClick = onRetryRead) }
            if (state.window.items.isEmpty()) return
        }
        state.status == LedgerReadStatus.EMPTY -> {
            item { LedgerReadStateHint("没有找到“${state.filters.searchText.trim()}”，换个关键词试试") }
            return
        }
        state.window.items.isEmpty() -> {
            item { LedgerReadStateHint("正在搜索“${state.filters.searchText.trim()}”…") }
        }
    }

    if (search && state.summary.recordCount > 0 && state.window.items.isNotEmpty()) {
        item(key = "search-result-summary") {
            Text(
                if (state.window.items.size < state.summary.recordCount) {
                    "找到 ${state.summary.recordCount} 笔 · 已加载 ${state.window.items.size} 笔，继续下滑查看更多"
                } else {
                    "找到 ${state.summary.recordCount} 笔"
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                color = LocalAppSkinTokens.current.textSecondary
            )
        }
    }

    state.window.items
        .groupBy { dayKey(it.timestamp) }
        .entries.forEachIndexed { dayIndex, (day, rows) ->
            item(key = "search-day-$day") {
                DaySectionHeader(rows.first().timestamp, rows, startCard = dayIndex == 0)
            }
            items(rows, key = { expenseStableKey("search-$day", it) }) { expense ->
                LedgerWindowLoadTrigger(
                    index = windowIndexById[expense.id] ?: 0,
                    size = state.window.items.size,
                    onLoadMore = onLoadMore
                )
                ExpenseCard(
                    expense = expense,
                    onClick = { onOpenEditor(expense) },
                    onCopy = { onDuplicateExpense(expense) },
                    onRefund = { onRefundExpense(expense) },
                    onDelete = { onDeleteExpense(expense) },
                                    busy = expense.id in pendingActionIds,
                    embedded = true,
                    sectionEnd = expense == state.window.items.lastOrNull()
                )
            }
        }

    if (state.loadingDirection != null || state.pageError != null) {
        item(key = "search-page-state") {
            LedgerPageStateHint(
                loading = state.loadingDirection != null,
                error = state.pageError,
                onRetry = onRetryPage
            )
        }
    }
}

@Composable
private fun FlatDailySectionHeader(date: LocalDate, expense: Double?, startCard: Boolean = false) {
    LedgerDateSeparator(date = date, startCard = startCard, expenseLabel = expense?.let { "支出 ${MoneyText.plain(it)}" } ?: "统计中")
}

internal fun flatDailyDates(state: LedgerUiState): List<LocalDate> {
    val zone = ZoneId.systemDefault()
    val summaryDates = state.groups.asSequence()
        .filter { it.spendingCny > 0.0 }
        .mapNotNull { it.startInclusive }
        .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val loadedExpenseDates = state.window.items.asSequence()
        .filter {
            it.eventType == EventType.EXPENSE &&
                it.includedInSpending &&
                (it.amount - it.refundAmount.coerceAtLeast(0.0)) > 0.0
        }
        .map { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
    return (summaryDates + loadedExpenseDates)
        .distinct()
        .sortedDescending()
        .toList()
}

@Composable
private fun LedgerBottomFilterBar(
    groupMode: LedgerGroupMode,
    sourceFilter: SourceType?,
    categoryFilter: L1Category?,
    range: LedgerDateFilter,
    rangeLabel: String,
    onOpen: (LedgerSheet) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterBar(
        modifier = modifier,
        items = listOf(
            FilterBarItemSpec("time", groupMode.label, SuishoujiColors.WarmOrange) {
                onOpen(LedgerSheet.TIME)
            },
            FilterBarItemSpec(
                "category",
                categoryFilter?.label ?: "全部分类",
                SuishoujiColors.MossGreen
            ) { onOpen(LedgerSheet.CATEGORY) },
            FilterBarItemSpec(
                "source",
                sourceFilter?.displayLabel() ?: "全部平台",
                SuishoujiColors.MistBlue
            ) { onOpen(LedgerSheet.SOURCE) },
            FilterBarItemSpec("range", rangeLabel, SuishoujiColors.WarmOrange) {
                onOpen(LedgerSheet.MORE)
            }
        )
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun LedgerFilterSheet(
    sheet: LedgerSheet,
    groupMode: LedgerGroupMode,
    sourceFilter: SourceType?,
    categoryFilter: L1Category?,
    range: LedgerDateFilter,
    customStart: String,
    customEnd: String,
    onDismiss: () -> Unit,
    onGroupMode: (LedgerGroupMode) -> Unit,
    onRange: (LedgerDateFilter) -> Unit,
    onCustomStart: (String) -> Unit,
    onCustomEnd: (String) -> Unit,
    onSource: (SourceType?) -> Unit,
    onCategory: (L1Category?) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = sheet == LedgerSheet.SOURCE || sheet == LedgerSheet.CATEGORY
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.modalSurface,
        scrimColor = colors.scrim
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(sheet.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            when (sheet) {
                LedgerSheet.TIME -> LedgerGroupMode.entries.forEach {
                    LedgerSheetOption(it.label, it == groupMode, SuishoujiColors.WarmOrange, iconKindForLedgerGroup(it)) { onGroupMode(it) }
                }
                LedgerSheet.CATEGORY -> {
                    LedgerSheetOption("全部分类", categoryFilter == null, SuishoujiColors.Sage, iconKindForSelection(SelectionIconKey.ALL)) { onCategory(null) }
                    CategoryCatalog.expenseL1Categories.forEach {
                        LedgerSheetOption(it.label, it == categoryFilter, categoryAccent(it), primaryCategoryIcon(it)) { onCategory(it) }
                    }
                }
                LedgerSheet.SOURCE -> {
                    LedgerSheetOption("全部平台", sourceFilter == null, SuishoujiColors.Sage, iconKindForSelection(SelectionIconKey.PLATFORM)) { onSource(null) }
                    ledgerSourceOptions().forEach {
                        LedgerSheetOption(it.displayLabel(), it == sourceFilter, sourceAccent(it), iconKindForSource(it)) { onSource(it) }
                    }
                }
                LedgerSheet.MORE -> {
                    if (range == LedgerDateFilter.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LedgerDateButton(
                                label = "开始日期",
                                value = customStart,
                                fallback = LocalDate.now().withDayOfYear(1),
                                accent = SuishoujiColors.WarmOrange,
                                onValueChange = onCustomStart,
                                modifier = Modifier.weight(1f)
                            )
                            LedgerDateButton(
                                label = "结束日期",
                                value = customEnd,
                                fallback = LocalDate.now(),
                                accent = SuishoujiColors.WarmOrange,
                                onValueChange = onCustomEnd,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    LedgerDateFilter.entries.forEach {
                        LedgerSheetOption(it.label, it == range, dateFilterAccent(it), iconKindForLedgerDateFilter(it)) { onRange(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconKind: FlatIconKind,
    onClick: () -> Unit
) = SelectionSheetOption(
    label = label,
    selected = selected,
    accent = accent,
    iconContainerShape = CircleShape,
    icon = { FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(18.dp)) },
    onClick = onClick
)

@Composable
private fun LedgerDateButton(
    label: String,
    value: String,
    fallback: LocalDate,
    accent: Color,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val datePickerColors = appDatePickerColors()
    val datePickerState = rememberAppDatePickerState()
    val formatter = DateTimeFormatter.ISO_LOCAL_DATE
    val date = runCatching { LocalDate.parse(value, formatter) }.getOrDefault(fallback)
    AppDatePickerHost(datePickerState, datePickerColors)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(filterChipSurface(accent, true, colors.surface))
            .border(1.dp, tintedListBorder(accent, true, colors.outline), RoundedCornerShape(18.dp))
            .clickable {
                datePickerState.showAppDatePicker(date) { year, month, dayOfMonth ->
                    onValueChange(LocalDate.of(year, month + 1, dayOfMonth).format(formatter))
                }
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        Text(value.ifBlank { fallback.format(formatter) }, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
    }
}

private fun ledgerSheetAccent(sheet: LedgerSheet): Color = when (sheet) {
    LedgerSheet.TIME -> SuishoujiColors.WarmOrange
    LedgerSheet.CATEGORY -> SuishoujiColors.Sage
    LedgerSheet.SOURCE -> SuishoujiColors.MossGreen
    LedgerSheet.MORE -> SuishoujiColors.DeepInk
}

@Composable
private fun EmptyLedgerHint(onCreateExpense: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("当前筛选下暂无流水", color = colors.textSecondary)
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
}

@Composable
private fun LedgerReadStateHint(message: String, onClick: (() -> Unit)? = null) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, color = if (onClick == null) colors.textSecondary else colors.error)
    }
}

@Composable
private fun LedgerWindowLoadTrigger(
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
private fun LedgerPageStateHint(
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Text(
        text = if (loading) "正在加载更多…" else error.orEmpty(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = error != null, onClick = onRetry)
            .padding(vertical = 10.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (error == null) colors.textSecondary else colors.error,
        fontWeight = if (error == null) FontWeight.Normal else FontWeight.SemiBold
    )
}

private data class LedgerGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val rows: List<ExpenseEntity>,
    val income: Double,
    val expense: Double
)

private fun groupHeaderIndex(groups: List<LedgerGroup>, targetKey: String): Int =
    groups.indexOfFirst { it.key == targetKey }.coerceAtLeast(0)

private fun expenseStableKey(groupKey: String, expense: ExpenseEntity): String {
    val rowKey = if (expense.id != 0L) {
        "id-${expense.id}"
    } else {
        "draft-${expense.dedupGroupId}-${expense.timestamp}-${expense.amount}"
    }
    return "expense-$groupKey-$rowKey"
}

enum class LedgerSheet(val title: String) {
    TIME("时间列表"),
    CATEGORY("分类筛选"),
    SOURCE("平台列表"),
    MORE("范围筛选")
}

enum class LedgerDateFilter(val label: String) {
    ALL("全部"),
    TODAY("今天"),
    WEEK("本周"),
    MONTH("本月"),
    YEAR("本年"),
    CUSTOM("自定义")
}

private fun LedgerGroupSummary.toLedgerGroup(
    mode: LedgerGroupMode,
    rows: List<ExpenseEntity>,
    zoneId: ZoneId = ZoneId.systemDefault()
): LedgerGroup {
    val anchor = startInclusive ?: rows.firstOrNull()?.timestamp ?: 0L
    return LedgerGroup(
        key = key,
        title = groupTitle(anchor, mode, zoneId),
        subtitle = groupSubtitle(anchor, recordCount, mode, zoneId),
        rows = rows,
        income = incomeCny,
        expense = spendingCny
    )
}

private fun groupTitle(timestamp: Long, mode: LedgerGroupMode, zoneId: ZoneId): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
    return when (mode) {
        LedgerGroupMode.YEAR -> "${date.year}年"
        LedgerGroupMode.QUARTER -> "${date.year}年 第${date.get(IsoFields.QUARTER_OF_YEAR)}季"
        LedgerGroupMode.MONTH -> "${date.monthValue}月"
        LedgerGroupMode.WEEK -> "${date.monthValue}月 第${date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}周"
        LedgerGroupMode.DAY -> "${date.monthValue}月${date.dayOfMonth}日"
    }
}

private fun groupSubtitle(timestamp: Long, count: Int, mode: LedgerGroupMode, zoneId: ZoneId): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
    return when (mode) {
        LedgerGroupMode.YEAR -> "${date.year} · ${count}条流水"
        LedgerGroupMode.QUARTER -> "${date.year} · ${count}条流水"
        LedgerGroupMode.MONTH -> "${date.year} · ${count}条流水"
        LedgerGroupMode.WEEK -> "周内 $count 条流水"
        LedgerGroupMode.DAY -> weekdayLabel(date.dayOfWeek) + " · ${count}条流水"
    }
}

private fun dayKey(timestamp: Long): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ISO_LOCAL_DATE)
}

private fun weekdayLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun dateFilterAccent(filter: LedgerDateFilter): Color = when (filter) {
    LedgerDateFilter.ALL -> SuishoujiColors.DeepInk
    LedgerDateFilter.TODAY -> SuishoujiColors.DustyRed
    LedgerDateFilter.WEEK -> SuishoujiColors.WarmOrange
    LedgerDateFilter.MONTH -> SuishoujiColors.MistBlue
    LedgerDateFilter.YEAR -> SuishoujiColors.MossGreen
    LedgerDateFilter.CUSTOM -> SuishoujiColors.SoftPurple
}

private fun dateFilterMark(filter: LedgerDateFilter): String = when (filter) {
    LedgerDateFilter.ALL -> "全"
    LedgerDateFilter.TODAY -> "今"
    LedgerDateFilter.WEEK -> "周"
    LedgerDateFilter.MONTH -> "月"
    LedgerDateFilter.YEAR -> "年"
    LedgerDateFilter.CUSTOM -> "自"
}

private fun iconKindForLedgerGroup(mode: LedgerGroupMode): FlatIconKind = iconKindForSelection(
    when (mode) {
        LedgerGroupMode.YEAR -> SelectionIconKey.YEAR
        LedgerGroupMode.QUARTER -> SelectionIconKey.QUARTER
        LedgerGroupMode.MONTH -> SelectionIconKey.MONTH
        LedgerGroupMode.WEEK -> SelectionIconKey.WEEK
        LedgerGroupMode.DAY -> SelectionIconKey.DAY
    }
)

private fun iconKindForLedgerDateFilter(filter: LedgerDateFilter): FlatIconKind = iconKindForSelection(
    when (filter) {
        LedgerDateFilter.ALL -> SelectionIconKey.ALL
        LedgerDateFilter.TODAY -> SelectionIconKey.TODAY
        LedgerDateFilter.WEEK -> SelectionIconKey.WEEK
        LedgerDateFilter.MONTH -> SelectionIconKey.MONTH
        LedgerDateFilter.YEAR -> SelectionIconKey.YEAR
        LedgerDateFilter.CUSTOM -> SelectionIconKey.CUSTOM
    }
)

private fun ledgerRangeLabel(filter: LedgerDateFilter, customStart: String, customEnd: String): String {
    if (filter != LedgerDateFilter.CUSTOM) return filter.label
    return when {
        customStart.isNotBlank() && customEnd.isNotBlank() -> "${customStart.take(7)}~${customEnd.take(7)}"
        customStart.isNotBlank() -> "${customStart.take(7)}起"
        customEnd.isNotBlank() -> "${customEnd.take(7)}止"
        else -> filter.label
    }
}

private fun ledgerSourceOptions(): List<SourceType> = listOf(
    SourceType.WECHAT_PAY,
    SourceType.ALIPAY,
    SourceType.BANK_CARD,
    SourceType.CREDIT_CARD,
    SourceType.JD_BAITIAO,
    SourceType.MEITUAN_MONTHLY_PAY,
    SourceType.TAOBAO,
    SourceType.PINDUODUO,
    SourceType.CSV,
    SourceType.IMAGE,
    SourceType.MANUAL
)

private fun SourceType?.toLedgerSourceSet(): Set<SourceType> = when (this) {
    null -> emptySet()
    SourceType.CSV -> setOf(SourceType.CSV, SourceType.XLSX)
    else -> setOf(this)
}


@Composable
fun LedgerSearchScreen(
    state: LedgerUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetryPage: () -> Unit,
    onRetryRead: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    pendingActionIds: Set<Long>,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val listState = rememberLazyListState()
    LaunchedEffect(state.filters.searchText) { listState.scrollToItem(0) }
    val indices = remember(state.window.items) { state.window.items.mapIndexed { index, row -> row.id to index }.toMap() }
    Column(modifier.fillMaxSize().background(colors.entryBackground).statusBarsPadding().navigationBarsPadding().imePadding().padding(top = com.nanzhufeng.expensecapture.ui.common.AppPageHeaderTopPadding)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).clip(CircleShape)) {
                Icon(AppBackIcon, "返回", tint = colors.textPrimary)
            }
            LedgerSearchField(state.filters.searchText, onQueryChange, Modifier.weight(1f))
        }
        if (state.filters.searchText.isBlank()) {
            Text("搜索备注、分类或交易对象", Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.weight(1f)) {
                searchResultContent(state, true, indices, onLoadMore, onRetryPage, onRetryRead,
                    onOpenEditor, onDuplicateExpense, onRefundExpense, onDeleteExpense, pendingActionIds)
            }
        }
    }
}
