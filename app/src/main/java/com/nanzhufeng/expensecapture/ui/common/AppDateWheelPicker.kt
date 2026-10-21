package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Bounded, snapping date columns. The calendar remains the owner of final selection. */
@Composable
internal fun AppDateWheelPicker(
    date: LocalDate,
    colors: AppDatePickerColors,
    onDateChange: (LocalDate) -> Unit,
    onScrollingChange: (Boolean) -> Unit
) {
    val scrollingColumns = remember { mutableStateMapOf<String, Boolean>() }
    val currentDate by rememberUpdatedState(date)
    val currentOnChange by rememberUpdatedState(onDateChange)
    LaunchedEffect(scrollingColumns.values.any { it }) {
        onScrollingChange(scrollingColumns.values.any { it })
    }
    Box(Modifier.fillMaxWidth().height(DateWheelHeight).clip(RoundedCornerShape(20.dp))
        .background(colors.container)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 8.dp)
            .height(DateWheelItemHeight).clip(RoundedCornerShape(13.dp))
            .background(colors.accent.copy(alpha = .075f)))
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            DateWheelColumn("年", date.year, 1..9999, colors,
                onValueChange = { currentOnChange(currentDate.withYear(it)) },
                onScrollingChange = { scrollingColumns["年"] = it }, modifier = Modifier.weight(1.3f))
            DateWheelColumn("月", date.monthValue, 1..12, colors,
                onValueChange = { currentOnChange(currentDate.withMonth(it)) },
                onScrollingChange = { scrollingColumns["月"] = it }, modifier = Modifier.weight(1f))
            // Recreate only the day column when its valid range changes; 31 → February
            // must center the clamped day, rather than report the obsolete list position.
            key(date.lengthOfMonth()) {
                DateWheelColumn("日", date.dayOfMonth, 1..date.lengthOfMonth(), colors,
                    onValueChange = { currentOnChange(currentDate.withDayOfMonth(it)) },
                    onScrollingChange = { scrollingColumns["日"] = it }, modifier = Modifier.weight(1f))
            }
        }
        listOf(true, false).forEach { top ->
            Box(Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
                .fillMaxWidth().height(34.dp).background(Brush.verticalGradient(
                    if (top) listOf(colors.container, colors.container.copy(alpha = 0f))
                    else listOf(colors.container.copy(alpha = 0f), colors.container))))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DateWheelColumn(
    label: String,
    value: Int,
    range: IntRange,
    colors: AppDatePickerColors,
    onValueChange: (Int) -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    modifier: Modifier
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = value - range.first)
    val scope = rememberCoroutineScope()
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnScrolling by rememberUpdatedState(onScrollingChange)
    val haptics = rememberAppHapticFeedback()
    var lastCentered by remember { mutableIntStateOf(value - range.first) }
    DisposableEffect(Unit) { onDispose { currentOnScrolling(false) } }
    LaunchedEffect(state) {
        snapshotFlow {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            state.isScrollInProgress to info.visibleItemsInfo.minByOrNull {
                abs(it.offset + it.size / 2f - center)
            }?.index
        }.distinctUntilChanged().collect { (scrolling, centered) ->
            currentOnScrolling(scrolling)
            if (centered != null) {
                if (scrolling && centered != lastCentered) haptics.perform(AppHapticEvent.SNAP)
                lastCentered = centered
                if (!scrolling && range.first + centered != currentValue) {
                    currentOnChange(range.first + centered)
                }
            }
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
        contentPadding = PaddingValues(vertical = (DateWheelHeight - DateWheelItemHeight) / 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.height(DateWheelHeight).semantics {
            contentDescription = label
            stateDescription = "$value$label"
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), range.count() - 2)
            setProgress { requested ->
                val next = requested.roundToInt().coerceIn(range)
                scope.launch { state.scrollToItem(next - range.first) }
                true
            }
        }
    ) {
        items(range.count(), key = { range.first + it }) { index ->
            val selected by remember(state, index) {
                derivedStateOf { dateWheelProximity(state, index) > .62f }
            }
            val displayedValue = range.first + index
            Row(Modifier.fillMaxWidth().height(DateWheelItemHeight)
                .graphicsLayer {
                    val proximity = dateWheelProximity(state, index)
                    alpha = .24f + .76f * proximity
                    scaleX = .86f + .14f * proximity
                    scaleY = scaleX
                }.clickable { scope.launch { state.animateScrollToItem(index) } },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(if (label == "年") displayedValue.toString() else displayedValue.toString().padStart(2, '0'),
                    color = if (selected) colors.text else colors.secondaryText,
                    fontSize = if (selected) 21.sp else 16.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1)
                if (selected) {
                    Spacer(Modifier.width(4.dp))
                    Text(label, color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// Read per-frame geometry in the drawing phase; only selection changes recompose text.
private fun dateWheelProximity(state: LazyListState, index: Int): Float {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0f
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return (1f - abs(item.offset + item.size / 2f - center) / item.size.coerceAtLeast(1)).coerceIn(0f, 1f)
}

private val DateWheelHeight = 138.dp
private val DateWheelItemHeight = 44.dp
