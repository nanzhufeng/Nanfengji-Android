package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.rememberCoroutineScope
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import kotlinx.coroutines.launch

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import com.nanzhufeng.expensecapture.ui.common.BackIconButton
import android.text.InputType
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
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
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
    onReviewReady: suspend (com.nanzhufeng.expensecapture.data.importexport.ImportReport) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissReport: (suspend () -> Unit)? = null,
    isReanalyzing: Boolean = false,
    onRetryDraftSave: (() -> Unit)? = null
) {
    val colors = LocalAppSkinTokens.current
    val scope = rememberCoroutineScope()
    val result = remember(state.source, state.draft) { state.reviewResult }
    val pendingCards = remember(state.source, state.draft) {
        ImageImportReviewPresentationPolicy.cards(state.source.unresolvedGroups, state.draft)
            .filterNot { it.group.id in result.resolvedGroupIds }
            .map { it.copy(isResolved = false) }
    }
    val orderCards = pendingCards.filter { it.kind == ImageImportReviewCardKind.ORDER }
    val noticeCards = pendingCards.filter { it.kind == ImageImportReviewCardKind.NOTICE }
    val days = orderCards.mapNotNull { it.group.day }.distinct().sorted()
    val selectedDay = state.selectedDay?.takeIf { it in days } ?: days.firstOrNull()
    val hasReviewableWork = state.source.unresolvedGroups.isNotEmpty() ||
        state.source.parsedEntries.isNotEmpty() || state.draft.manualAdditions.isNotEmpty()
    var undoState by remember(state.source) { mutableStateOf<ImageImportReviewUiState?>(null) }
    var operationBusy by remember { mutableStateOf(false) }
    var operationError by remember(state.source) { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var dismissConfirmation by remember { mutableStateOf(false) }
    var reanalyzeConfirmation by remember { mutableStateOf(false) }
    val busy = operationBusy || isReanalyzing
    androidx.activity.compose.BackHandler(enabled = busy) {}
    val evidenceIdFor: (Int?) -> Long? = { imageIndex ->
        state.source.baseReport.imageOutcomes.firstNotNullOfOrNull { outcome ->
            outcome.evidenceId?.takeIf { outcome.imageIndex == imageIndex }
        }
    }

    fun resolve(card: ImageImportReviewCard, resolution: ImageImportReviewResolution) {
        if (busy) return
        undoState = state
        val updated = state.withGroupResolution(card.group.id, resolution)
        operationError = if (card.group.id in updated.reviewResult.resolvedGroupIds) null
            else "该项尚未确认：缺少有效金额或原图识别依据，请核对后修改或忽略"
        onUpdateState(updated)
    }

    fun finishReport() {
        val dismiss = onDismissReport ?: return
        if (busy) return
        operationBusy = true
        operationError = null
        scope.launch {
            try { dismiss() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { operationError = "移除报告失败，请重试；现有流水和原图未作更改" }
            finally { operationBusy = false }
        }
    }

    if (dismissConfirmation) AppAlertDialog(
        containerColor = colors.modalSurface,
        onDismissRequest = { dismissConfirmation = false },
        title = { Text("结束并移除本次报告？") },
        text = { Text("未保存的确认和未处理候选将放弃。已经入账的流水及原图会保留。") },
        confirmButton = { TextButton(onClick = { dismissConfirmation = false; finishReport() }) { Text("结束并移除") } },
        dismissButton = { TextButton(onClick = { dismissConfirmation = false }) { Text("继续复核") } }
    )
    if (reanalyzeConfirmation) AppAlertDialog(
        containerColor = colors.modalSurface,
        onDismissRequest = { reanalyzeConfirmation = false },
        title = { Text("重新分析原图？") },
        text = { Text("将重新识别本批原图，并重置尚未保存的复核选择。") },
        confirmButton = { TextButton(onClick = { reanalyzeConfirmation = false; onReanalyze() }) { Text("重新分析") } },
        dismissButton = { TextButton(onClick = { reanalyzeConfirmation = false }) { Text("取消") } }
    )

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryPageHeader(
            title = "图片导入复核", onBack = onBack, backEnabled = !busy,
            modifier = Modifier.padding(horizontal = 16.dp),
            trailingContent = {
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                        AppIcon(Icons.Default.MoreVert, contentDescription = "复核更多操作")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("重新分析原图") }, onClick = { menuOpen = false; reanalyzeConfirmation = true })
                        if (onDismissReport != null) DropdownMenuItem(text = { Text("结束并移除本次报告") }, onClick = { menuOpen = false; dismissConfirmation = true })
                    }
                }
            }
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("待确认订单 ${orderCards.size} · 核对提醒 ${noticeCards.size}",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text(if (hasReviewableWork) "本次已处理 ${result.resolvedGroupIds.size} 项 · 尚未统一保存" else "没有待复核项目",
                style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (days.isNotEmpty()) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(days, key = LocalDate::toString) { day ->
                        AppSecondaryButton(onClick = { if (!busy) onSelectDay(day) }, selected = day == selectedDay,
                            enabled = !busy, modifier = Modifier.widthIn(min = 88.dp)) { Text(day.toString().takeLast(5)) }
                    }
                }
            }
            if (orderCards.isNotEmpty()) item {
                Text(selectedDay?.let { "$it · 待确认订单" } ?: "待确认订单",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(orderCards.filter { it.group.day == selectedDay || it.group.day == null }, key = { it.group.id }) { card ->
                ReviewOrderCard(card, evidenceIdFor(card.group.imageIndex), onOpenImageEvidence,
                    onResolve = { resolve(card, it) }, enabled = !busy)
            }
            if (noticeCards.isNotEmpty()) item {
                Text("核对提醒", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(noticeCards, key = { it.group.id }) { card ->
                ReviewNoticeCard(card, evidenceIdFor(card.group.imageIndex), onOpenImageEvidence,
                    onResolve = { resolve(card, it) }, enabled = !busy)
            }
            if (state.draft.manualAdditions.isNotEmpty()) item {
                StagedManualAdditionsCard(state.draft.manualAdditions,
                    onRemove = { if (!busy) onUpdateState(state.withoutManualAddition(it)) })
            }
            if (pendingCards.isEmpty()) item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(if (hasReviewableWork) "待处理项已全部完成" else "本批图片已处理完成", Modifier.padding(18.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (operationError ?: reanalyzeMessage)?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                color = if (operationError != null) colors.error else colors.textSecondary) }
            if (onRetryDraftSave != null && !busy) TextButton(onClick = onRetryDraftSave) { Text("重试保存草稿") }
            if (undoState != null && !busy) {
                TextButton(onClick = {
                    val previous = undoState ?: return@TextButton
                    undoState = null
                    operationError = null
                    onUpdateState(previous)
                }) { Text("撤销上次处理") }
            }
            if (!result.canCommit) Text(
                if (pendingCards.isNotEmpty()) "还有 ${pendingCards.size} 项未处理，完成后即可保存"
                else result.remainingBlockers.firstOrNull().orEmpty(),
                style = MaterialTheme.typography.bodySmall, color = colors.textSecondary
            )
            Button(
                enabled = (result.canCommit || !hasReviewableWork) && !busy,
                onClick = {
                    if (operationBusy || isReanalyzing) return@Button
                    if (!hasReviewableWork) { onBack(); return@Button }
                    operationBusy = true
                    operationError = null
                    scope.launch {
                        try { onReviewReady(result.report) }
                        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (_: Exception) { operationError = "保存失败，复核选择已保留，请重试" }
                        finally { operationBusy = false }
                    }
                }, modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "正在处理…" else if (hasReviewableWork) "保存并完成" else "返回导入与导出") }
        }
    }
}

@Composable
private fun ReviewOrderCard(
    card: ImageImportReviewCard,
    evidenceId: Long?,
    onOpenImageEvidence: (Long) -> Unit,
    onResolve: (ImageImportReviewResolution) -> Unit,
    enabled: Boolean = true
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
    val amount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    val time = runCatching { LocalTime.parse(timeText) }.getOrNull()
    val canConfirm = amount != null && time != null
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
                        (initialEvent.userRemark ?: initialEvent.ledgerNote).ifBlank { "待确认记录" },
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
                        AppSecondaryButton(enabled = enabled,
                            onClick = { applyCandidate(candidate) },
                            selected = selected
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
                AppSecondaryButton(enabled = enabled,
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
                        AppSecondaryButton(enabled = enabled,
                            onClick = {
                                selectedL1Name = category.name
                                selectedL2 = CategoryCatalog.defaultL2(category)
                            },
                            selected = selected
                        ) { Text(category.label) }
                    }
                }
                val l2Options = CategoryCatalog.l2OptionsFor(selectedL1)
                if (l2Options.isNotEmpty()) {
                    Text("二级分类 · 当前 $selectedL2", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(l2Options, key = { it }) { option ->
                            val selected = option == selectedL2
                            AppSecondaryButton(enabled = enabled,
                                onClick = { selectedL2 = option },
                                selected = selected
                            ) { Text(option) }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (evidenceId != null) {
                    AppSecondaryButton(enabled = enabled,
                        onClick = { onOpenImageEvidence(evidenceId) },
                        modifier = Modifier.weight(1f)
                    ) { Text("打开对应原图") }
                }
                AppSecondaryButton(enabled = enabled,
                    onClick = { editing = !editing },
                    modifier = Modifier.weight(1f)
                ) { Text(if (editing) "收起修改" else "修改信息") }
            }
            Button(
                enabled = canConfirm && enabled,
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
            TextButton(enabled = enabled,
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
    onResolve: (ImageImportReviewResolution) -> Unit,
    enabled: Boolean = true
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
                AppSecondaryButton(enabled = enabled,
                    onClick = { onOpenImageEvidence(evidenceId) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("打开对应原图") }
            }
            Button(
                enabled = enabled,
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
                AppSecondaryButton(onClick = { onRemove(addition.id) }, modifier = Modifier.fillMaxWidth()) {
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
