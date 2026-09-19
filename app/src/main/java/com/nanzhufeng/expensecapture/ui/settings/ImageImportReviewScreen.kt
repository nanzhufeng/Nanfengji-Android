package com.nanzhufeng.expensecapture.ui.settings

import android.text.InputType
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewGroupKind
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewManualAddition
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewResolution
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.ui.capture.TimeWheelPicker
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 只处理自动导入后剩余的问题项；已成功或判重的流水不会再次进入本页。 */
@Composable
internal fun ImageImportReviewScreen(
    state: ImageImportReviewUiState,
    onOpenImageEvidence: (Long) -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onUpdateState: (ImageImportReviewUiState) -> Unit,
    reanalyzeMessage: String?,
    onReanalyze: () -> Unit,
    onReviewReady: (com.nanzhufeng.expensecapture.data.importexport.ImportReport) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val result = state.reviewResult
    val cards = ImageImportReviewPresentationPolicy.cards(state.source.unresolvedGroups, state.draft)
    val orderCards = cards.filter { it.kind == ImageImportReviewCardKind.ORDER }
    val noticeCards = cards.filter { it.kind == ImageImportReviewCardKind.NOTICE }
    val days = orderCards.mapNotNull { it.group.day }.distinct().sorted()
    val selectedDay = state.selectedDay?.takeIf { it in days } ?: days.firstOrNull()
    val evidenceIdFor: (Int?) -> Long? = { imageIndex ->
        imageIndex?.let { index ->
            state.source.baseReport.imageOutcomes
                .firstNotNullOfOrNull { outcome -> outcome.evidenceId?.takeIf { outcome.imageIndex == index } }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 40.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "‹ 图片订单确认",
                    modifier = Modifier.clickable(onClick = onBack),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    "已成功导入的流水不受影响；这里只确认剩余订单和核对提醒。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Button(
                    onClick = onReanalyze,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("按最新规则重新分析全部原图")
                }
                reanalyzeMessage?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "待确认订单 ${orderCards.count { !it.isResolved }} · 核对提醒 ${noticeCards.count { !it.isResolved }}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        "订单信息已按识别结果填好，可直接确认或修改；没有可靠订单候选的项目只保留为提醒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
        if (days.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(days, key = LocalDate::toString) { day ->
                        val selected = day == selectedDay
                        OutlinedButton(
                            onClick = { onSelectDay(day) },
                            modifier = Modifier.widthIn(min = 88.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.primaryAccent else colors.outline
                            )
                        ) { Text(day.toString().takeLast(5)) }
                    }
                }
            }
        }
        val datedOrders = orderCards.filter { it.group.day == selectedDay }
        if (datedOrders.isNotEmpty()) {
            item {
                Text(
                    "$selectedDay · 待确认订单",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            items(datedOrders, key = { it.group.id }) { card ->
                ReviewOrderCard(
                    card = card,
                    evidenceId = evidenceIdFor(card.group.imageIndex),
                    onOpenImageEvidence = onOpenImageEvidence,
                    onResolve = { resolution ->
                        onUpdateState(state.withGroupResolution(card.group.id, resolution))
                    }
                )
            }
        }
        val undatedOrders = orderCards.filter { it.group.day == null }
        if (undatedOrders.isNotEmpty()) {
            item {
                Text(
                    "日期待确认的订单",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            items(undatedOrders, key = { it.group.id }) { card ->
                ReviewOrderCard(
                    card = card,
                    evidenceId = evidenceIdFor(card.group.imageIndex),
                    onOpenImageEvidence = onOpenImageEvidence,
                    onResolve = { resolution ->
                        onUpdateState(state.withGroupResolution(card.group.id, resolution))
                    }
                )
            }
        }
        if (noticeCards.isNotEmpty()) {
            item {
                Text(
                    "核对提醒",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            items(noticeCards, key = { it.group.id }) { card ->
                ReviewNoticeCard(
                    card = card,
                    evidenceId = evidenceIdFor(card.group.imageIndex),
                    onOpenImageEvidence = onOpenImageEvidence,
                    onResolve = { resolution ->
                        onUpdateState(state.withGroupResolution(card.group.id, resolution))
                    }
                )
            }
        }
        if (state.draft.manualAdditions.isNotEmpty()) {
            item {
                StagedManualAdditionsCard(
                    additions = state.draft.manualAdditions,
                    onRemove = { additionId -> onUpdateState(state.withoutManualAddition(additionId)) }
                )
            }
        }
        item {
            if (result.canCommit) {
                Button(
                    onClick = {
                        haptics.perform(AppHapticEvent.CONFIRM)
                        onReviewReady(result.report)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (result.report.pendingImageEvents.isEmpty()) "完成处理（无新增流水）"
                        else "保存已确认的 ${result.report.pendingImageEvents.size} 条"
                    )
                }
            } else {
                Text(
                    "确认全部订单并处理核对提醒后，即可统一保存。",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("返回最近导入报告")
            }
        }
    }
}

@Composable
private fun ReviewOrderCard(
    card: ImageImportReviewCard,
    evidenceId: Long?,
    onOpenImageEvidence: (Long) -> Unit,
    onResolve: (ImageImportReviewResolution) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val zone = ZoneId.systemDefault()
    val initialCandidate = checkNotNull(card.selectedCandidate)
    val initialEvent = checkNotNull(card.prefilledEvent)
    val initialDate = card.group.day
        ?: Instant.ofEpochMilli(initialEvent.timestamp).atZone(zone).toLocalDate()
    var selectedCandidateId by rememberSaveable(card.group.id, "candidate") {
        mutableStateOf(initialCandidate.id)
    }
    var amountText by rememberSaveable(card.group.id, "amount") {
        mutableStateOf(formatEditableAmount(initialEvent.amount))
    }
    var merchant by rememberSaveable(card.group.id, "merchant") {
        mutableStateOf(initialEvent.normalizedMerchant.ifBlank { initialEvent.merchant })
    }
    var timeText by rememberSaveable(card.group.id, "time") {
        mutableStateOf(formatTime(initialEvent.timestamp, zone))
    }
    var selectedDateEpochDay by rememberSaveable(card.group.id, "date") {
        mutableStateOf(initialDate.toEpochDay())
    }
    var selectedL1Name by rememberSaveable(card.group.id, "l1") {
        mutableStateOf(initialEvent.l1Category.name)
    }
    var selectedL2 by rememberSaveable(card.group.id, "l2") {
        mutableStateOf(initialEvent.l2Category.ifBlank { CategoryCatalog.defaultL2(initialEvent.l1Category) })
    }
    var editing by rememberSaveable(card.group.id, "editing") { mutableStateOf(false) }
    val selectedCandidate = card.group.candidates.firstOrNull { it.id == selectedCandidateId } ?: initialCandidate
    val selectedDate = LocalDate.ofEpochDay(selectedDateEpochDay)
    val selectedL1 = runCatching { L1Category.valueOf(selectedL1Name) }.getOrDefault(initialEvent.l1Category)
    val amount = amountText.toDoubleOrNull()?.takeIf { it > 0.0 }
    val time = runCatching { LocalTime.parse(timeText) }.getOrNull()
    val canConfirm = amount != null && merchant.isNotBlank() && time != null
    val datePickerState = rememberAppDatePickerState()
    val datePickerColors = appDatePickerColors()
    AppDatePickerHost(datePickerState, datePickerColors)

    fun applyCandidate(candidate: ImageImportReviewCandidate) {
        val event = candidate.event
        selectedCandidateId = candidate.id
        amountText = formatEditableAmount(event.amount)
        merchant = event.normalizedMerchant.ifBlank { event.merchant }
        timeText = formatTime(event.timestamp, zone)
        selectedDateEpochDay = (card.group.day
            ?: Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()).toEpochDay()
        selectedL1Name = event.l1Category.name
        selectedL2 = event.l2Category.ifBlank { CategoryCatalog.defaultL2(event.l1Category) }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        merchant.ifBlank { "待确认商户" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        "$selectedDate $timeText · ${selectedL1.label}${selectedL2.takeIf { it.isNotBlank() }?.let { " / $it" }.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                Text(
                    amount?.let(MoneyText::cny) ?: "金额待确认",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryAccent
                )
            }
            Text(
                buildString {
                    append(if (card.isResolved) "已加入本次确认" else "系统已预填识别结果")
                    card.group.imageIndex?.let { append(" · 图片 $it") }
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (card.isResolved) colors.primaryAccent else colors.textSecondary
            )
            if (card.group.candidates.size > 1) {
                Text(
                    "识别到 ${card.group.candidates.size} 个候选，可切换后再确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(card.group.candidates, key = { it.id }) { candidate ->
                        val selected = candidate.id == selectedCandidateId
                        OutlinedButton(
                            onClick = { applyCandidate(candidate) },
                            border = BorderStroke(1.dp, if (selected) colors.primaryAccent else colors.outline)
                        ) {
                            Text("${candidate.event.normalizedMerchant.ifBlank { candidate.event.merchant }} · ${MoneyText.cny(candidate.event.amount)}")
                        }
                    }
                }
            }
            if (editing) {
                NativeFormTextField(
                    label = "金额",
                    value = amountText,
                    onValueChange = { amountText = it },
                    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                    isError = amountText.isNotBlank() && amount == null
                )
                NativeFormTextField(
                    label = "商户",
                    value = merchant,
                    onValueChange = { merchant = it },
                    placeholder = "识别到的商户或商品"
                )
                OutlinedButton(
                    onClick = {
                        datePickerState.showAppDatePicker(selectedDate) { year, month, day ->
                            selectedDateEpochDay = LocalDate.of(year, month + 1, day).toEpochDay()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("日期 $selectedDate")
                }
                TimeWheelPicker(
                    time = time ?: LocalTime.MIDNIGHT,
                    accent = colors.primaryAccent,
                    onTimeChange = { selectedTime ->
                        timeText = selectedTime.format(DateTimeFormatter.ofPattern("HH:mm"))
                    }
                )
                Text("一级分类 · 当前 ${selectedL1.label}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(CategoryCatalog.expenseL1Categories, key = { it.name }) { category ->
                        val selected = category == selectedL1
                        OutlinedButton(
                            onClick = {
                                selectedL1Name = category.name
                                selectedL2 = CategoryCatalog.defaultL2(category)
                            },
                            border = BorderStroke(1.dp, if (selected) colors.primaryAccent else colors.outline)
                        ) { Text(category.label) }
                    }
                }
                val l2Options = CategoryCatalog.l2OptionsFor(selectedL1)
                if (l2Options.isNotEmpty()) {
                    Text("二级分类 · 当前 $selectedL2", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(l2Options, key = { it }) { option ->
                            val selected = option == selectedL2
                            OutlinedButton(
                                onClick = { selectedL2 = option },
                                border = BorderStroke(1.dp, if (selected) colors.primaryAccent else colors.outline)
                            ) { Text(option) }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (evidenceId != null) {
                    OutlinedButton(
                        onClick = { onOpenImageEvidence(evidenceId) },
                        modifier = Modifier.weight(1f)
                    ) { Text("打开对应原图") }
                }
                OutlinedButton(
                    onClick = { editing = !editing },
                    modifier = Modifier.weight(1f)
                ) { Text(if (editing) "收起修改" else "修改信息") }
            }
            Button(
                enabled = canConfirm,
                onClick = {
                    val baseEvent = selectedCandidate.event
                    val reviewedEvent = baseEvent.copy(
                        amount = checkNotNull(amount),
                        merchant = merchant.trim(),
                        normalizedMerchant = merchant.trim(),
                        timestamp = selectedDate.atTime(checkNotNull(time)).atZone(zone).toInstant().toEpochMilli(),
                        l1Category = selectedL1,
                        l2Category = selectedL2
                    )
                    onResolve(
                        ImageImportReviewResolution.Adopt(
                            candidateId = selectedCandidate.id,
                            reviewedEvent = reviewedEvent,
                            reviewedAgainstSource = true,
                            reviewNote = "界面确认"
                        )
                    )
                    haptics.perform(AppHapticEvent.CONFIRM)
                    editing = false
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (card.isResolved) "更新这笔订单" else "确认这笔订单") }
            TextButton(
                onClick = {
                    haptics.perform(AppHapticEvent.REJECT)
                    onResolve(ImageImportReviewResolution.Reject(true, "用户确认不导入此候选"))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("忽略这笔候选") }
        }
    }
}

@Composable
private fun ReviewNoticeCard(
    card: ImageImportReviewCard,
    evidenceId: Long?,
    onOpenImageEvidence: (Long) -> Unit,
    onResolve: (ImageImportReviewResolution) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val title = when (card.group.kind) {
        ImageImportReviewGroupKind.RECONCILIATION -> "对账提醒"
        ImageImportReviewGroupKind.RECOGNITION_FAILURE -> "图片识别失败"
        ImageImportReviewGroupKind.WRITE_REJECTED -> "写入提醒"
        ImageImportReviewGroupKind.CANDIDATE -> "核对提醒"
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                card.group.imageIndex?.let {
                    Text("图片 $it", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
            Text(
                card.group.reason.ifBlank { "没有足够可靠的信息生成订单，请对照原图后确认是否忽略。" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            if (card.isResolved) {
                Text("已处理", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.primaryAccent)
            }
            if (evidenceId != null) {
                OutlinedButton(
                    onClick = { onOpenImageEvidence(evidenceId) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("打开对应原图") }
            }
            Button(
                onClick = {
                    haptics.perform(AppHapticEvent.REJECT)
                    onResolve(ImageImportReviewResolution.Reject(true, "用户已核对提醒"))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (card.isResolved) "已核对" else "已核对，忽略提醒") }
        }
    }
}

@Composable
private fun StagedManualAdditionsCard(
    additions: List<ImageImportReviewManualAddition>,
    onRemove: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val zone = ZoneId.systemDefault()
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("此前已暂存的补录订单", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text("这些内容会继续保留，但新流程不再要求从空白表单手工录入。", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            additions.forEach { addition ->
                val event = addition.event
                val dateTime = Instant.ofEpochMilli(event.timestamp).atZone(zone)
                Text(
                    "${dateTime.toLocalDate()} ${dateTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))} · ${event.normalizedMerchant.ifBlank { event.merchant }} · ${MoneyText.cny(event.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary
                )
                OutlinedButton(onClick = { onRemove(addition.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("移除这条暂存记录")
                }
            }
        }
    }
}

private fun formatEditableAmount(amount: Double): String =
    BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

private fun formatTime(timestamp: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
