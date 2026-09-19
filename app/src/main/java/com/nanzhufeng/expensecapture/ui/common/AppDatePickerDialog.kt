package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AppDatePickerColors(
    val container: Color,
    val accent: Color,
    val text: Color,
    val secondaryText: Color,
    val outline: Color,
    val cell: Color
)

@Composable
fun appDatePickerColors(): AppDatePickerColors {
    val colors = LocalAppSkinTokens.current
    return AppDatePickerColors(
        container = colors.modalSurface,
        accent = colors.primaryAccent,
        text = colors.textPrimary,
        secondaryText = colors.textSecondary,
        outline = colors.outline,
        cell = colors.calendarCell
    )
}

@Stable
class AppDatePickerState internal constructor() {
    internal var initialDate by mutableStateOf(LocalDate.now())
    internal var visible by mutableStateOf(false)
    internal var requestId by mutableIntStateOf(0)
    private var onDateSelected: ((Int, Int, Int) -> Unit)? = null

    internal fun open(
        date: LocalDate,
        onSelected: (year: Int, month: Int, day: Int) -> Unit
    ) {
        initialDate = date
        onDateSelected = onSelected
        requestId += 1
        visible = true
    }

    internal fun dismiss() {
        visible = false
    }

    internal fun confirm(date: LocalDate) {
        visible = false
        onDateSelected?.invoke(date.year, date.monthValue - 1, date.dayOfMonth)
    }
}

@Composable
fun rememberAppDatePickerState(): AppDatePickerState = remember { AppDatePickerState() }

fun AppDatePickerState.showAppDatePicker(
    initialDate: LocalDate,
    onDateSelected: (year: Int, month: Int, day: Int) -> Unit
) {
    open(initialDate, onDateSelected)
}

@Composable
fun AppDatePickerHost(
    state: AppDatePickerState,
    colors: AppDatePickerColors = appDatePickerColors()
) {
    if (!state.visible) return

    val haptics = rememberAppHapticFeedback()
    var selectedDate by remember(state.requestId) { mutableStateOf(state.initialDate) }
    var visibleMonth by remember(state.requestId) { mutableStateOf(YearMonth.from(state.initialDate)) }
    val today = LocalDate.now()

    Dialog(
        onDismissRequest = state::dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)
    ) {
        ModalWindowBlurBehindEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                shape = RoundedCornerShape(28.dp),
                color = colors.container,
                contentColor = colors.text,
                tonalElevation = 0.dp,
                shadowElevation = 22.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "选择日期",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedDate.format(
                                    DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText
                            )
                        }
                        TextButton(
                            onClick = {
                                if (selectedDate != today) haptics.perform(AppHapticEvent.SELECTION)
                                selectedDate = today
                                visibleMonth = YearMonth.from(today)
                            }
                        ) {
                            Text("今天", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.size(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.cell.copy(alpha = 0.72f))
                            .border(1.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                            Text("上个月", color = colors.secondaryText)
                        }
                        Text(
                            text = "${visibleMonth.year}年${visibleMonth.monthValue}月",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                            Text("下个月", color = colors.secondaryText)
                        }
                    }

                    Spacer(modifier = Modifier.size(12.dp))
                    AppDatePickerMonthGrid(
                        month = visibleMonth,
                        selectedDate = selectedDate,
                        today = today,
                        colors = colors,
                        onSelect = {
                            if (selectedDate != it) haptics.perform(AppHapticEvent.SELECTION)
                            selectedDate = it
                        }
                    )

                    Spacer(modifier = Modifier.size(14.dp))
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.size(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = state::dismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.text)
                        ) {
                            Text("取消")
                        }
                        Button(
                            onClick = {
                                haptics.perform(AppHapticEvent.CONFIRM)
                                state.confirm(selectedDate)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.container
                            )
                        ) {
                            Text("确认", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppDatePickerMonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    colors: AppDatePickerColors,
    onSelect: (LocalDate) -> Unit
) {
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    Row(modifier = Modifier.fillMaxWidth()) {
        weekLabels.forEach { label ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
    Spacer(modifier = Modifier.size(7.dp))

    val leadingBlankCount = month.atDay(1).dayOfWeek.value - 1
    val occupiedCellCount = leadingBlankCount + month.lengthOfMonth()
    val visibleCellCount = ((occupiedCellCount + 6) / 7) * 7
    val cells = List(visibleCellCount) { index ->
        val day = index - leadingBlankCount + 1
        day.takeIf { it in 1..month.lengthOfMonth() }
    }
    cells.chunked(7).forEach { week ->
        Row(modifier = Modifier.fillMaxWidth()) {
            week.forEach { day ->
                val date = day?.let(month::atDay)
                val selected = date == selectedDate
                val isToday = date == today
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (date != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(if (selected) colors.accent else Color.Transparent)
                                .then(
                                    if (isToday && !selected) {
                                        Modifier.border(1.dp, colors.accent.copy(alpha = 0.7f), CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelect(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) colors.container else colors.text,
                                fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
