package com.nanzhufeng.expensecapture.ui.home

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.common.isCompactPhoneWidth
import com.nanzhufeng.expensecapture.ui.common.AppBackIcon
import com.nanzhufeng.expensecapture.ui.common.AppForwardIcon
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SpendingVisual { CALENDAR, BAR_CHART }

private val CalendarControlShape = RoundedCornerShape(percent = 50)

internal const val CalendarTileOuterGapWeight = 1f
internal const val CalendarTileMiddleGapWeight = 0.8f
internal const val CalendarTileAspectRatio = 1f

internal data class SpendingCalendarUiSnapshot(
    val visual: String,
    val granularity: String,
    val displayMode: String,
    val anchorDate: String,
    val selectedLabel: String,
    val selectedStartDate: String,
    val selectedEndDate: String,
    val selectedAmount: Double,
    val selectedPercentage: Double,
    val hasSelection: Boolean
)

class SpendingCalendarUiState(initialDate: LocalDate = LocalDate.now()) {
    var visual by mutableStateOf(SpendingVisual.CALENDAR)
    var granularity by mutableStateOf(SpendingCalendarGranularity.DAY)
    var displayMode by mutableStateOf(SpendingDisplayMode.AMOUNT)
    var anchorDate by mutableStateOf(initialDate)
    var selectedItem by mutableStateOf<SpendingPeriodItem?>(null)

    fun resetToDefaults(today: LocalDate = LocalDate.now()) {
        visual = SpendingVisual.CALENDAR
        granularity = SpendingCalendarGranularity.DAY
        displayMode = SpendingDisplayMode.AMOUNT
        anchorDate = today
        selectedItem = null
    }

    fun selectDate(date: LocalDate) {
        anchorDate = date
        selectedItem = null
    }

    internal fun snapshot(): SpendingCalendarUiSnapshot {
        val selected = selectedItem
        return SpendingCalendarUiSnapshot(
            visual = visual.name,
            granularity = granularity.name,
            displayMode = displayMode.name,
            anchorDate = anchorDate.toString(),
            selectedLabel = selected?.label.orEmpty(),
            selectedStartDate = selected?.startDate?.toString().orEmpty(),
            selectedEndDate = selected?.endDate?.toString().orEmpty(),
            selectedAmount = selected?.amount ?: 0.0,
            selectedPercentage = selected?.percentage ?: 0.0,
            hasSelection = selected != null
        )
    }

    companion object {
        internal fun restore(snapshot: SpendingCalendarUiSnapshot): SpendingCalendarUiState =
            SpendingCalendarUiState(LocalDate.parse(snapshot.anchorDate)).apply {
                visual = enumValueOf(snapshot.visual)
                granularity = enumValueOf(snapshot.granularity)
                displayMode = enumValueOf(snapshot.displayMode)
                selectedItem = if (snapshot.hasSelection) {
                    SpendingPeriodItem(
                        label = snapshot.selectedLabel,
                        startDate = LocalDate.parse(snapshot.selectedStartDate),
                        endDate = LocalDate.parse(snapshot.selectedEndDate),
                        amount = snapshot.selectedAmount,
                        percentage = snapshot.selectedPercentage
                    )
                } else {
                    null
                }
            }
    }
}

internal fun LocalDate.toDatePickerUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun datePickerUtcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

internal val SpendingCalendarUiStateSaver: Saver<SpendingCalendarUiState, Any> = mapSaver(
    save = { state ->
        state.snapshot().let { snapshot ->
            mapOf(
                "visual" to snapshot.visual,
                "granularity" to snapshot.granularity,
                "displayMode" to snapshot.displayMode,
                "anchorDate" to snapshot.anchorDate,
                "selectedLabel" to snapshot.selectedLabel,
                "selectedStartDate" to snapshot.selectedStartDate,
                "selectedEndDate" to snapshot.selectedEndDate,
                "selectedAmount" to snapshot.selectedAmount,
                "selectedPercentage" to snapshot.selectedPercentage,
                "hasSelection" to snapshot.hasSelection
            )
        }
    },
    restore = { values ->
        SpendingCalendarUiState.restore(
            SpendingCalendarUiSnapshot(
                visual = values.getValue("visual") as String,
                granularity = values.getValue("granularity") as String,
                displayMode = values.getValue("displayMode") as String,
                anchorDate = values.getValue("anchorDate") as String,
                selectedLabel = values.getValue("selectedLabel") as String,
                selectedStartDate = values.getValue("selectedStartDate") as String,
                selectedEndDate = values.getValue("selectedEndDate") as String,
                selectedAmount = values.getValue("selectedAmount") as Double,
                selectedPercentage = values.getValue("selectedPercentage") as Double,
                hasSelection = values.getValue("hasSelection") as Boolean
            )
        )
    }
)

@Composable
fun rememberSpendingCalendarUiState(): SpendingCalendarUiState = rememberSaveable(
    saver = SpendingCalendarUiStateSaver
) {
    SpendingCalendarUiState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendingCalendarCard(
    dailyAmounts: Map<LocalDate, Double>,
    state: SpendingCalendarUiState,
    onCalendarRangeChange: (SpendingCalendarDateRange) -> Unit,
    onOpenLedgerDetails: (SpendingPeriodItem) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val chartLayout = LocalHomeChartLayout.current
    var visual by state::visual
    var granularity by state::granularity
    var displayMode by state::displayMode
    var anchorDate by state::anchorDate
    var selectedItem by state::selectedItem
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val result = SpendingCalendarAggregator.items(dailyAmounts, granularity, anchorDate)
    val titleDate = SpendingCalendarCyclePolicy.title(granularity, anchorDate)

    LaunchedEffect(granularity, anchorDate) {
        onCalendarRangeChange(SpendingCalendarCyclePolicy.visibleRange(granularity, anchorDate))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), propagateMinConstraints = true) {
        val expandedLayout = maxWidth >= 440.dp
        val compactLayout = isCompactPhoneWidth(maxWidth)
        val cardShape = RoundedCornerShape(18.dp)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .whiteCardShadow(cardShape),
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(if (chartLayout != null) Modifier.fillMaxWidth().height(chartLayout.headerHeight) else Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text("消费日历", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("$titleDate · 总支出 ${formatCalendarSummaryAmount(result.total)}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SegmentedIconGroup(visual = visual, onVisualChange = {
                    visual = it
                    selectedItem = null
                })
                Spacer(Modifier.width(8.dp))
                GranularityGroup(granularity = granularity, modifier = Modifier.weight(1f)) {
                    granularity = it
                    selectedItem = null
                }
                Spacer(Modifier.width(8.dp))
                DisplayModeGroup(displayMode = displayMode, onDisplayModeChange = { displayMode = it })
            }

            PeriodNavigator(
                title = titleDate,
                onTitleClick = { showDatePicker = true },
                onPrevious = {
                    anchorDate = SpendingCalendarCyclePolicy.previousAnchor(granularity, anchorDate)
                    selectedItem = null
                },
                onNext = {
                    anchorDate = SpendingCalendarCyclePolicy.nextAnchor(granularity, anchorDate)
                    selectedItem = null
                }
            )

            }

            if (showDatePicker) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = anchorDate.toDatePickerUtcMillis()
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    colors = DatePickerDefaults.colors(containerColor = colors.modalSurface),
                    confirmButton = {
                        TextButton(
                            enabled = datePickerState.selectedDateMillis != null,
                            onClick = {
                                datePickerState.selectedDateMillis?.let { millis ->
                                    state.selectDate(datePickerUtcMillisToLocalDate(millis))
                                }
                                showDatePicker = false
                            }
                        ) {
                            Text("确定")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) {
                            Text("取消")
                        }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }

            Box(if (chartLayout != null) Modifier.fillMaxWidth().height(chartLayout.bodyHeight) else Modifier.fillMaxWidth()) {
            if (visual == SpendingVisual.CALENDAR) {
                SpendingCalendarGrid(
                    result = result,
                    granularity = granularity,
                    mode = displayMode,
                    expandedLayout = expandedLayout,
                    compactLayout = compactLayout,
                    selectedItem = selectedItem,
                    onSelect = { selectedItem = it },
                    onOpenDetails = onOpenLedgerDetails
                )
            } else {
                VerticalSpendingBarChart(result, granularity, selectedItem) { selectedItem = it }
            }
            }

            Box(if (chartLayout != null) Modifier.fillMaxWidth().height(chartLayout.summaryHeight) else Modifier.fillMaxWidth()) {
            selectedItem?.let { item ->
                Text(
                    text = selectedSummary(item, displayMode),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
            }
            }
        }
    }
    }
}

@Composable
private fun SegmentedIconGroup(visual: SpendingVisual, onVisualChange: (SpendingVisual) -> Unit) {
    val colors = LocalAppSkinTokens.current
    GroupSurface(colors.surfaceRaised) {
        IconSegment(SpendingVisual.CALENDAR, visual == SpendingVisual.CALENDAR, colors.secondaryAccent) { onVisualChange(SpendingVisual.CALENDAR) }
        IconSegment(SpendingVisual.BAR_CHART, visual == SpendingVisual.BAR_CHART, colors.secondaryAccent) { onVisualChange(SpendingVisual.BAR_CHART) }
    }
}

@Composable
private fun DisplayModeGroup(displayMode: SpendingDisplayMode, onDisplayModeChange: (SpendingDisplayMode) -> Unit) {
    val colors = LocalAppSkinTokens.current
    GroupSurface(colors.surfaceRaised) {
        TextSegment("¥", displayMode == SpendingDisplayMode.AMOUNT, Modifier.width(34.dp), colors.secondaryAccent) { onDisplayModeChange(SpendingDisplayMode.AMOUNT) }
        TextSegment("%", displayMode == SpendingDisplayMode.PERCENTAGE, Modifier.width(34.dp), colors.secondaryAccent) { onDisplayModeChange(SpendingDisplayMode.PERCENTAGE) }
    }
}

@Composable
private fun GroupSurface(containerColor: Color, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .clip(CalendarControlShape)
            .background(containerColor)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        content = content
    )
}

@Composable
private fun IconSegment(visual: SpendingVisual, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = Modifier
            .width(36.dp)
            .height(32.dp)
            .clip(CalendarControlShape)
            .background(if (selected) accent else Color.Transparent)
            .semantics { contentDescription = if (visual == SpendingVisual.CALENDAR) "日历视图" else "条形图视图" }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val iconColor = if (selected) colors.textOnHeavy else accent
        if (visual == SpendingVisual.CALENDAR) CalendarToggleGlyph(iconColor) else BarToggleGlyph(iconColor)
    }
}

@Composable
private fun CalendarToggleGlyph(color: Color) {
    Canvas(Modifier.size(17.dp)) {
        val stroke = 1.6.dp.toPx()
        drawRoundRect(color, Offset(size.width * 0.16f, size.height * 0.23f), Size(size.width * 0.68f, size.height * 0.62f), CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = Stroke(stroke))
        drawLine(color, Offset(size.width * 0.16f, size.height * 0.42f), Offset(size.width * 0.84f, size.height * 0.42f), stroke)
        drawCircle(color, size.width * 0.055f, Offset(size.width * 0.38f, size.height * 0.62f))
        drawCircle(color, size.width * 0.055f, Offset(size.width * 0.62f, size.height * 0.62f))
    }
}

@Composable
private fun BarToggleGlyph(color: Color) {
    Canvas(Modifier.size(17.dp)) {
        val stroke = 1.7.dp.toPx()
        listOf(0.28f, 0.50f, 0.72f).forEach { y ->
            drawCircle(color, size.width * 0.07f, Offset(size.width * 0.22f, size.height * y))
            drawLine(color, Offset(size.width * 0.38f, size.height * y), Offset(size.width * 0.82f, size.height * y), stroke)
        }
    }
}

@Composable
private fun GranularityGroup(
    granularity: SpendingCalendarGranularity,
    modifier: Modifier = Modifier,
    onSelect: (SpendingCalendarGranularity) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    GroupSurface(colors.surfaceRaised, modifier) {
        SpendingCalendarGranularity.entries.forEach { item ->
            TextSegment(item.label, item == granularity, Modifier.weight(1f), colors.primaryAccent) { onSelect(item) }
        }
    }
}

@Composable
private fun TextSegment(label: String, selected: Boolean, modifier: Modifier, accent: Color, onClick: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(CalendarControlShape)
            .background(if (selected) accent else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.textOnHeavy else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PeriodNavigator(title: String, onTitleClick: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(40.dp).height(32.dp).clip(CalendarControlShape)
                .background(colors.surfaceRaised).clickable(role = Role.Button, onClick = onPrevious),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(AppBackIcon, contentDescription = "上一周期", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .clip(CalendarControlShape)
                .background(colors.surfaceRaised)
                .semantics { contentDescription = "选择日期，当前为$title" }
                .clickable(role = Role.Button, onClick = onTitleClick),
            contentAlignment = Alignment.Center
        ) {
            Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
        }
        Box(
            Modifier.width(40.dp).height(32.dp).clip(CalendarControlShape)
                .background(colors.surfaceRaised).clickable(role = Role.Button, onClick = onNext),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(AppForwardIcon, contentDescription = "下一周期", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SpendingCalendarGrid(
    result: SpendingCalendarResult,
    granularity: SpendingCalendarGranularity,
    mode: SpendingDisplayMode,
    expandedLayout: Boolean,
    compactLayout: Boolean,
    selectedItem: SpendingPeriodItem?,
    onSelect: (SpendingPeriodItem) -> Unit,
    onOpenDetails: (SpendingPeriodItem) -> Unit
) {
    val columnCount = spendingCalendarColumnCount(granularity)
    Column(verticalArrangement = Arrangement.spacedBy(if (compactLayout) 5.dp else 10.dp)) {
        if (granularity == SpendingCalendarGranularity.DAY) WeekdayHeader()
        val leadingBlankCount = if (granularity == SpendingCalendarGranularity.DAY) {
            result.items.firstOrNull()?.startDate?.dayOfWeek?.value?.minus(1) ?: 0
        } else 0
        val trailingBlankCount = (columnCount - ((leadingBlankCount + result.items.size) % columnCount)) % columnCount
        val cells: List<SpendingPeriodItem?> = List(leadingBlankCount) { null } + result.items + List(trailingBlankCount) { null }

        cells.chunked(columnCount).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compactLayout) 3.dp else 4.dp)
            ) {
                row.forEach { item ->
                    if (item == null) Spacer(Modifier.weight(1f).aspectRatio(CalendarTileAspectRatio))
                    else SpendingTile(
                        item,
                        mode,
                        granularity,
                        expandedLayout,
                        compactLayout,
                        selectedItem,
                        Modifier.weight(1f),
                        onSelect,
                        onOpenDetails
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader() {
    val colors = LocalAppSkinTokens.current
    Row(Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { day ->
            Text(day, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = colors.textSecondary)
        }
    }
}

@Composable
private fun SpendingTile(
    item: SpendingPeriodItem,
    mode: SpendingDisplayMode,
    granularity: SpendingCalendarGranularity,
    expandedLayout: Boolean,
    compactLayout: Boolean,
    selectedItem: SpendingPeriodItem?,
    modifier: Modifier,
    onSelect: (SpendingPeriodItem) -> Unit,
    onOpenDetails: (SpendingPeriodItem) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    var pressed by remember(item.startDate, item.endDate) { mutableStateOf(false) }
    val selected = selectedItem?.startDate == item.startDate && selectedItem?.endDate == item.endDate
    val showWeekRange = granularity == SpendingCalendarGranularity.WEEK
    val amountText = formatDisplay(item, mode)
    val amountFontSize = if (mode == SpendingDisplayMode.AMOUNT) {
        calendarTileAmountFontSize(amountText, granularity, expandedLayout, compactLayout)
    } else {
        when {
            expandedLayout && showWeekRange -> 16
            expandedLayout -> 15
            showWeekRange -> 14
            else -> 13
        }
    }
    val background = if (selected) colors.calendarSelected else colors.calendarCell
    val dateColor = if (selected) colors.primaryAccent else colors.textPrimary
    val amountColor = when {
        item.amount <= 0.0 -> colors.textSecondary
        else -> colors.error
    }
    Column(
        modifier = modifier
            .aspectRatio(CalendarTileAspectRatio)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            // 消费强度底色必须始终稳定；交互只叠加轮廓和文字高亮，不做缩放或替换底色。
            .border(if (pressed || selected) 1.2.dp else 0.dp, when { selected -> colors.primaryAccent; pressed -> colors.outline; else -> Color.Transparent }, RoundedCornerShape(6.dp))
            .pointerInput(item) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            // onTap/longPress 会取消按压协程；必须在 finally 复位，避免格子一直缩小露出白底。
                            pressed = false
                        }
                    },
                    onTap = { onSelect(item) },
                    onLongPress = { onOpenDetails(item) }
                )
            }
            .padding(horizontal = when {
                expandedLayout -> 2.dp
                granularity == SpendingCalendarGranularity.YEAR -> 1.dp
                compactLayout -> 1.dp
                else -> 3.dp
            })
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(CalendarTileOuterGapWeight))
        if (showWeekRange) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    item.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    color = dateColor
                )
                Text(
                    "${item.startDate.dayOfMonth}-${item.endDate.dayOfMonth}日",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = colors.textSecondary
                )
            }
        } else {
            Text(
                item.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                fontSize = if (expandedLayout) 15.sp else 12.sp,
                lineHeight = if (expandedLayout) 18.sp else 14.sp,
                color = dateColor
            )
        }
        Spacer(Modifier.weight(CalendarTileMiddleGapWeight))
        Text(
            amountText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            fontSize = amountFontSize.sp,
            lineHeight = (amountFontSize + 3).sp,
            letterSpacing = if (mode == SpendingDisplayMode.AMOUNT && granularity == SpendingCalendarGranularity.YEAR) {
                (-0.25).sp
            } else {
                0.sp
            },
            fontWeight = FontWeight.Bold,
            color = if (selected) colors.primaryAccent else amountColor
        )
        Spacer(Modifier.weight(CalendarTileOuterGapWeight))
    }
}

@Composable
private fun VerticalSpendingBarChart(
    result: SpendingCalendarResult,
    granularity: SpendingCalendarGranularity,
    selectedItem: SpendingPeriodItem?,
    onSelect: (SpendingPeriodItem) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val chartLayout = LocalHomeChartLayout.current
    val items = result.items
    val haptics = rememberAppHapticFeedback()
    val currentSelectedStart by rememberUpdatedState(selectedItem?.startDate)
    val currentOnSelect by rememberUpdatedState(onSelect)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (items.isEmpty()) {
        Text("当前周期暂无支出", modifier = Modifier.fillMaxWidth().padding(vertical = 42.dp), textAlign = TextAlign.Center, color = colors.textSecondary)
        return
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartLayout?.plotHeight ?: 204.dp)
            .semantics { contentDescription = "消费柱状图" }
            .pointerInput(items) {
                detectTapGestures { offset ->
                    itemAtX(items, offset.x, size.width, 42.dp.toPx())?.let { item ->
                        if (item.startDate != currentSelectedStart) {
                            currentOnSelect(item)
                            haptics.perform(AppHapticEvent.SNAP)
                        }
                    }
                }
            }
            .pointerInput(items) {
                // Track each crossed bar immediately, including moves before the next recomposition.
                var lastSelectedStart: LocalDate? = null
                fun selectAt(x: Float) {
                    itemAtX(items, x, size.width, 42.dp.toPx())?.let { item ->
                        if (item.startDate != lastSelectedStart) {
                            lastSelectedStart = item.startDate
                            currentOnSelect(item)
                            haptics.perform(AppHapticEvent.SNAP)
                        }
                    }
                }
                detectDragGestures(
                    onDragStart = { offset ->
                        lastSelectedStart = currentSelectedStart
                        selectAt(offset.x)
                    },
                    onDrag = { change, _ ->
                        selectAt(change.position.x)
                        change.consume()
                    }
                )
            }
    ) {
        val axisWidth = 42.dp.toPx()
        val topPadding = 26.dp.toPx()
        val bottomPadding = 22.dp.toPx()
        val plotLeft = axisWidth
        val plotRight = size.width - 4.dp.toPx()
        val baseline = size.height - bottomPadding
        val plotHeight = baseline - topPadding
        val slotWidth = (plotRight - plotLeft) / items.size.coerceAtLeast(1)
        val axisMaximum = SpendingBarScale.axisMaximum(items.maxOf { it.amount })
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.textSecondary.toArgb()
            textSize = 9.sp.toPx()
        }
        val axisTicks = SpendingBarScale.axisTicks(axisMaximum)
        axisTicks.forEach { amount ->
            val y = baseline - plotHeight * SpendingBarScale.visualRatio(amount, axisMaximum).toFloat()
            drawLine(colors.divider, Offset(plotLeft, y), Offset(plotRight, y), strokeWidth = 1.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText(axisLabel(amount), 1.dp.toPx(), y + 3.dp.toPx(), axisPaint)
        }
        axisPaint.color = colors.textSecondary.toArgb()
        axisPaint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        drawContext.canvas.nativeCanvas.drawText("金额", 1.dp.toPx(), 10.dp.toPx(), axisPaint)

        items.forEachIndexed { index, item ->
            val centerX = plotLeft + slotWidth * (index + 0.5f)
            val barWidth = (slotWidth * 0.62f).coerceAtLeast(2.dp.toPx())
            val barHeight = plotHeight * SpendingBarScale.visualRatio(item.amount, axisMaximum).toFloat()
            val top = baseline - barHeight
            val selected = selectedItem?.startDate == item.startDate
            if (barHeight > 0f) {
                drawRoundRect(
                    color = if (selected) colors.primaryAccent else colors.secondaryAccent,
                    topLeft = Offset(centerX - barWidth / 2f, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                if (selected) {
                    drawRoundRect(
                        color = colors.outline,
                        topLeft = Offset(centerX - barWidth / 2f, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
    }
    val stride = when { items.size > 24 -> 3; items.size > 12 -> 2; else -> 1 }
    val selectedIndex = items.indexOfFirst { it.startDate == selectedItem?.startDate }
    HomeChartDateAxis(
        labels = items.mapIndexedNotNull { index, item ->
            if (index % stride == 0 || index == items.lastIndex) (index + .5f) / items.size.coerceAtLeast(1) to SpendingChartAxisLabel.forItem(item, granularity) else null
        },
        selectedFraction = selectedIndex.takeIf { it >= 0 }?.let { (it + .5f) / items.size.coerceAtLeast(1) },
        selectedLabel = selectedItem?.let { SpendingChartAxisLabel.forItem(it, granularity) },
        modifier = Modifier.fillMaxWidth()
            .then(if (chartLayout == null) Modifier.padding(bottom = 26.dp) else Modifier)
    )
    }
}

private fun itemAtX(items: List<SpendingPeriodItem>, x: Float, width: Int, axisWidth: Float): SpendingPeriodItem? {
    if (items.isEmpty() || width <= 0) return null
    val plotWidth = (width - axisWidth - 4f).coerceAtLeast(1f)
    val index = ((x - axisWidth) / plotWidth * items.size).toInt().coerceIn(0, items.lastIndex)
    return items[index]
}

private fun formatDisplay(item: SpendingPeriodItem, mode: SpendingDisplayMode): String = when {
    item.amount == 0.0 -> ""
    mode == SpendingDisplayMode.AMOUNT -> formatCalendarTileAmount(item.amount)
    else -> String.format(Locale.US, "%.1f%%", item.percentage)
}

private fun selectedSummary(item: SpendingPeriodItem, mode: SpendingDisplayMode): String {
    val period = if (item.startDate == item.endDate) {
        item.startDate.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
    } else {
        "${item.startDate.format(DateTimeFormatter.ofPattern("M月d日"))}-${item.endDate.format(DateTimeFormatter.ofPattern("M月d日"))}"
    }
    val percentage = if (mode == SpendingDisplayMode.PERCENTAGE) " · 占比 ${String.format(Locale.US, "%.1f%%", item.percentage)}" else ""
    return "$period · 支出 ${formatCalendarSummaryAmount(item.amount)}$percentage"
}

internal fun formatCalendarTileAmount(amount: Double): String =
    MoneyText.plain(amount, grouping = false, zeroAsBlank = true)

internal fun formatCalendarSummaryAmount(amount: Double): String =
    MoneyText.cny(amount, grouping = true)

internal fun calendarTileAmountFontSize(
    text: String,
    granularity: SpendingCalendarGranularity,
    expandedLayout: Boolean,
    compactLayout: Boolean
): Int = when {
    granularity != SpendingCalendarGranularity.DAY && expandedLayout -> 16
    granularity != SpendingCalendarGranularity.DAY && compactLayout -> 13
    granularity != SpendingCalendarGranularity.DAY -> 14
    expandedLayout -> 17
    compactLayout && text.length <= 5 -> 12
    compactLayout && text.length <= 7 -> 10
    compactLayout -> 8
    text.length <= 5 -> 13
    text.length <= 7 -> 11
    else -> 9
}

private fun axisLabel(amount: Double): String = String.format(Locale.US, "¥%,.0f", amount)
