package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Two taps draft a sorted inclusive range; only explicit confirmation commits it. */
@Composable
fun AppDateRangePickerDialog(
    initialStart: LocalDate? = null,
    initialEnd: LocalDate? = null,
    today: LocalDate = LocalDate.now(),
    onRangeSelected: (LocalDate, LocalDate) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = appDatePickerColors()
    val haptics = rememberAppHapticFeedback()
    var startText by rememberSaveable { mutableStateOf<String?>((initialStart ?: today.withDayOfMonth(1)).toString()) }
    var endText by rememberSaveable { mutableStateOf<String?>((initialEnd ?: initialStart ?: today.withDayOfMonth(today.lengthOfMonth())).toString()) }
    var awaitingEnd by rememberSaveable { mutableStateOf(false) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(initialStart ?: today).toString()) }
    var jumpVisible by rememberSaveable { mutableStateOf(false) }
    val start = startText?.let(LocalDate::parse)
    val end = endText?.let(LocalDate::parse)
    val month = YearMonth.parse(monthText)
    val formatter = remember { DateTimeFormatter.ISO_LOCAL_DATE }

    fun select(date: LocalDate) {
        if (!awaitingEnd || start == null) {
            startText = date.toString()
            endText = null
            awaitingEnd = true
            haptics.perform(AppHapticEvent.SELECTION)
        } else {
            val earlier = minOf(start, date)
            val later = maxOf(start, date)
            startText = earlier.toString()
            endText = later.toString()
            awaitingEnd = false
            haptics.perform(AppHapticEvent.CONFIRM)

        }
    }

    if (jumpVisible) {
        AppDateJumpDialog(initialDate = month.atDay(1), colors = colors,
            onJump = { monthText = YearMonth.from(it).toString(); jumpVisible = false },
            onDismissRequest = { jumpVisible = false })
        return
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)
    ) {
        ModalWindowBlurBehindEffect()
        Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("date-range-picker-card"),
                shape = RoundedCornerShape(28.dp), color = colors.container, contentColor = colors.text,
                tonalElevation = 0.dp, shadowElevation = 22.dp
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { monthText = YearMonth.from(today).toString() }) {
                            AppIcon(Icons.Default.DateRange, contentDescription = "回到本月", tint = colors.accent)
                        }
                        Text("选择时间范围", Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismissRequest) {
                            AppIcon(Icons.Default.Close, contentDescription = "关闭日期选择", tint = colors.secondaryText)
                        }
                    }
                    Text(
                        "${start?.format(formatter).orEmpty()} — ${end?.format(formatter) ?: "…"}",
                        Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium, color = colors.text,
                        minLines = 1, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    AppCalendarMonthHeader(month, colors,
                        onMonthChange = { monthText = it.toString() }, onJump = { jumpVisible = true })
                    AppDatePickerMonthGrid(
                        month = month, selectedDate = null, today = today, colors = colors,
                        rangeStart = start, rangeEnd = end, fixedSixWeeks = true, onSelect = ::select
                    )
                    AppButton(
                        onClick = {
                            if (start != null && end != null && !awaitingEnd) {
                                haptics.perform(AppHapticEvent.CONFIRM)
                                onRangeSelected(minOf(start, end), maxOf(start, end))
                                onDismissRequest()
                            }
                        }, enabled = start != null && end != null && !awaitingEnd,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent,
                            contentColor = accessibleContentColor(colors.accent, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))
                    ) { Text("确认", fontWeight = FontWeight.Bold) }

                }
            }
        }
    }
}
