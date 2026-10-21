package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun AppCalendarMonthHeader(
    month: YearMonth,
    colors: AppDatePickerColors,
    onMonthChange: (YearMonth) -> Unit,
    onJump: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(AppButtonShape)
            .background(colors.cell.copy(alpha = .72f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
            AppIcon(AppBackIcon, "上个月", tint = colors.secondaryText)
        }
        TextButton(onClick = onJump, modifier = Modifier.weight(1f).semantics { contentDescription = "跳转日期" }) {
            Text("${month.year}年${month.monthValue}月", textAlign = TextAlign.Center,
                color = colors.text, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
            AppIcon(AppForwardIcon, "下个月", tint = colors.secondaryText)
        }
    }
}

/** Replaces the calendar window; navigation never commits a date or a partial range. */
@Composable
internal fun AppDateJumpDialog(
    initialDate: LocalDate,
    colors: AppDatePickerColors,
    onJump: (LocalDate) -> Unit,
    onDismissRequest: () -> Unit
) {
    var epochDay by rememberSaveable { mutableLongStateOf(initialDate.withYear(initialDate.year.coerceIn(1, 9999)).toEpochDay()) }
    val target = LocalDate.ofEpochDay(epochDay)
    var scrolling by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        ModalWindowBlurBehindEffect()
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(Modifier.widthIn(max = 420.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                color = colors.container, contentColor = colors.text, tonalElevation = 0.dp, shadowElevation = 22.dp) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.size(48.dp))
                        Text("跳转日期", Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismissRequest) {
                            AppIcon(Icons.Default.Close, "关闭日期跳转", tint = colors.secondaryText)
                        }
                    }
                    AppDateWheelPicker(date = target, colors = colors,
                        onDateChange = { epochDay = it.toEpochDay() },
                        onScrollingChange = { scrolling = it })
                    AppButton(onClick = { onJump(target) }, enabled = !scrolling,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent,
                            contentColor = accessibleContentColor(colors.accent, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))) {
                        Text("跳转", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
