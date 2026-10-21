package com.nanzhufeng.expensecapture.ui.capture.review

import com.nanzhufeng.expensecapture.ui.common.appChoiceChipColors

import com.nanzhufeng.expensecapture.ui.common.appFormFieldColors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewEditingPolicy
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewPrefillPolicy
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.ui.capture.EntryTypeTabs
import com.nanzhufeng.expensecapture.ui.capture.EditEntryType
import com.nanzhufeng.expensecapture.ui.capture.toEditEntryType
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@Composable
fun CaptureReviewScreen(
    cases: List<CaptureReviewCase>,
    onConfirm: (String, CaptureReviewDraft?) -> Unit,
    onReject: (String) -> Unit,
    onBack: () -> Unit,
    categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults(),
    modifier: Modifier = Modifier,
    onRetry: ((String) -> Unit)? = null,
    retryingTaskKeys: Set<String> = emptySet(),
    confirmingTaskKeys: Set<String> = emptySet()
) {
    val colors = LocalAppSkinTokens.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "待核对",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "关闭后会保留在这里；只有明确选择不录入才会结束。",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        items(cases, key = CaptureReviewCase::taskKey) { item ->
            val seed = remember(item.taskKey, item.updatedAt, categoryCatalog.fingerprint) {
                CaptureReviewPrefillPolicy.seed(item, categoryCatalog)
            }
            val hasMultipleCandidates = seed.amountCandidates.size > 1 || seed.categoryCandidates.size > 1
            var editing by rememberSaveable(item.taskKey, item.updatedAt) {
                mutableStateOf(
                    CaptureReviewEditingPolicy.shouldShowEditor(
                        storedDraft = item.draft,
                        prefilledDraft = seed.draft,
                        hasMultipleCandidates = hasMultipleCandidates
                    )
                )
            }
            var amount by rememberSaveable(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.amount?.toString().orEmpty()) }
            var l1 by rememberSaveable(item.taskKey, item.updatedAt, stateSaver = com.nanzhufeng.expensecapture.ui.common.NullableL1CategoryStateSaver) { mutableStateOf(seed.draft.l1Category) }
            var l2 by rememberSaveable(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.l2Category.orEmpty()) }
            var ledgerNote by rememberSaveable(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.displayRemark) }
            var eventType by rememberSaveable(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.eventType) }
            var showHistory by rememberSaveable(item.taskKey, item.updatedAt) { mutableStateOf(false) }
            val editedDraft = seed.draft.copy(
                amount = amount.toDoubleOrNull(),
                l1Category = l1,
                l2Category = l2.trim().takeIf(String::isNotBlank),
                eventType = eventType
            ).withUserRemark(ledgerNote)
            val currentDraft = if (editing) editedDraft else seed.draft
            val cardShape = RoundedCornerShape(18.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .whiteCardShadow(cardShape),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),

                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(CaptureReviewEditingPolicy.statusMessage(item, currentDraft, categoryCatalog), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showHistory = !showHistory }) {
                        Text(if (showHistory) "收起识别详情" else "查看识别详情")
                    }
                    if (showHistory) {
                        Text("识别时的情况（不代表当前填写状态）", style = MaterialTheme.typography.bodySmall)
                        (listOf(item.reasonMessage) + item.issues.map { it.message }).distinct().forEach { message ->
                            Text(message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (item.draft.timestamp == null && seed.draft.timestamp != null) {
                        Text("未保存交易时间，暂用本条采集时间。", style = MaterialTheme.typography.bodySmall)
                    }
                    if (editing) {
                        CandidateChoiceRow(
                            title = "识别到的金额候选",
                            values = seed.amountCandidates.map { it.toString() },
                            labels = seed.amountCandidates.map(MoneyText::cny),
                            selected = amount,
                            onSelect = { amount = it }
                        )
                        OutlinedTextField(
                            colors = appFormFieldColors(),
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text("金额") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("收支类型", style = MaterialTheme.typography.labelLarge)
                        EntryTypeTabs(
                            selected = eventType.takeUnless { it == EventType.ABNORMAL }?.toEditEntryType(),
                            onSelect = { type ->
                                // 余额统一展示转账/还款；未改变类型时保留原事件语义。
                                if (eventType == EventType.ABNORMAL || eventType.toEditEntryType() != type) {
                                    eventType = type.eventType
                                }
                                if (type == EditEntryType.INCOME) {
                                    l1 = com.nanzhufeng.expensecapture.domain.model.L1Category.INCOME
                                    l2 = categoryCatalog.defaultL2(com.nanzhufeng.expensecapture.domain.model.L1Category.INCOME)
                                } else if (l1 == com.nanzhufeng.expensecapture.domain.model.L1Category.INCOME) {
                                    l1 = null
                                    l2 = ""
                                }
                            }
                        )
                        Text("一级分类", style = MaterialTheme.typography.labelLarge)
                        CandidateChoiceRow(
                            title = "识别到的分类候选",
                            values = seed.categoryCandidates.map { "${it.l1.name}|${it.l2}" },
                            labels = seed.categoryCandidates.map { "${it.l1.label} · ${it.l2}" },
                            selected = l1?.let { "${it.name}|$l2" }.orEmpty(),
                            onSelect = { key ->
                                seed.categoryCandidates.firstOrNull { "${it.l1.name}|${it.l2}" == key }?.let { choice ->
                                    l1 = choice.l1
                                    l2 = choice.l2
                                }
                            }
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            categoryCatalog.enabledL1Categories().forEach { category ->
                                FilterChip(
                        border = null,
                        colors = appChoiceChipColors(),
                                    selected = l1 == category,
                                    onClick = {
                                        l1 = category
                                        l2 = CaptureReviewPrefillPolicy.recommendedL2(
                                            l1 = category,
                                            merchant = seed.draft.merchant.orEmpty(),
                                            rawText = seed.draft.rawText,
                                            ledgerNote = seed.draft.ledgerNote,
                                            amount = amount.toDoubleOrNull(),
                                            sourceType = seed.draft.sourceType,
                                            categoryCatalog = categoryCatalog
                                        )
                                    },
                                    label = { Text(category.label) }
                                )
                            }
                        }
                        CandidateChoiceRow(
                            title = "二级分类",
                            emptyMessage = if (l1 == null) "请先选择一级分类" else "该分类暂无可用的二级分类",
                            values = l1?.let(categoryCatalog::l2OptionsFor).orEmpty(),
                            selected = l2,
                            onSelect = { l2 = it }
                        )
                        OutlinedTextField(
                            colors = appFormFieldColors(),
                            value = ledgerNote,
                            onValueChange = { ledgerNote = it },
                            label = { Text("备注") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text("金额：${seed.draft.amount?.let(MoneyText::cny) ?: "待补充"}")
                        Text("收支类型：${seed.draft.eventType.takeUnless { it == EventType.ABNORMAL }?.toEditEntryType()?.label ?: "待补充"}")
                        Text(
                            "分类：${seed.draft.l1Category?.label ?: "待补充"} · ${seed.draft.l2Category ?: "待补充"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        seed.draft.displayRemark.takeIf(String::isNotBlank)?.let { note ->
                            Text("备注：$note", style = MaterialTheme.typography.bodySmall)
                        }
                        AppSecondaryButton(
                            onClick = { editing = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("编辑这笔记录")
                        }
                    }
                    ReviewActionButton(
                        label = if (item.taskKey in confirmingTaskKeys) "正在录入…" else "确认录入",
                        tone = ReviewActionTone.CONFIRM,
                        enabled = item.taskKey !in confirmingTaskKeys && item.taskKey !in retryingTaskKeys && currentDraft.missingRequiredFields(categoryCatalog).isEmpty(),
                        onClick = {
                            val edited = if (
                                CaptureReviewEditingPolicy.shouldSubmitEditedDraft(
                                    storedDraft = item.draft,
                                    prefilledDraft = seed.draft,
                                    editing = editing
                                )
                            ) editedDraft else null
                            onConfirm(item.taskKey, edited)
                        }
                    )
                    if (onRetry != null && item.sourceKind == com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind.SCREENSHOT) {
                        ReviewActionButton(
                            label = if (item.taskKey in retryingTaskKeys) "模型识别中…" else "重新识别",
                            tone = ReviewActionTone.CONFIRM,
                            enabled = item.taskKey !in confirmingTaskKeys && item.taskKey !in retryingTaskKeys,
                            onClick = { onRetry(item.taskKey) }
                        )
                    }
                    ReviewActionButton(
                        label = "稍后处理",
                        tone = ReviewActionTone.LATER,
                        enabled = item.taskKey !in confirmingTaskKeys,
                        onClick = onBack
                    )
                    ReviewActionButton(
                        label = "不录入",
                        tone = ReviewActionTone.REJECT,
                        enabled = item.taskKey !in confirmingTaskKeys && item.taskKey !in retryingTaskKeys,
                        onClick = { onReject(item.taskKey) }
                    )
                }
            }
        }
    }
}

private enum class ReviewActionTone {
    CONFIRM,
    LATER,
    REJECT
}

@Composable
private fun ReviewActionButton(
    label: String,
    tone: ReviewActionTone,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val colors = LocalAppSkinTokens.current
    val containerColor = when (tone) {
        ReviewActionTone.CONFIRM -> colors.success
        ReviewActionTone.LATER -> colors.warning
        ReviewActionTone.REJECT -> colors.error
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = com.nanzhufeng.expensecapture.ui.common.AppButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = colors.onAccent,
            disabledContainerColor = containerColor.copy(alpha = 0.38f),
            disabledContentColor = colors.onAccent.copy(alpha = 0.72f)
        )
    ) {
        Text(label)
    }
}

@Composable
private fun CandidateChoiceRow(
    title: String,
    values: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    labels: List<String> = values,
    emptyMessage: String? = null
) {
    if (values.isEmpty() && emptyMessage == null) return
    Text(title, style = MaterialTheme.typography.labelLarge)
    if (values.isEmpty()) {
        Text(requireNotNull(emptyMessage), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        values.forEachIndexed { index, value ->
            FilterChip(
                        border = null,
                        colors = appChoiceChipColors(),
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(labels.getOrElse(index) { value }) }
            )
        }
    }
}
