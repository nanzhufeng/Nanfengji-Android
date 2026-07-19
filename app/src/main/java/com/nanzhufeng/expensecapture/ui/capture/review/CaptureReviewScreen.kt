package com.nanzhufeng.expensecapture.ui.capture.review

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewPrefillPolicy
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@Composable
fun CaptureReviewScreen(
    cases: List<CaptureReviewCase>,
    onConfirm: (String, CaptureReviewDraft?) -> Unit,
    onReject: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("待核对", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("关闭后会保留在这里；只有明确选择不录入才会结束。", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(cases, key = CaptureReviewCase::taskKey) { item ->
            val seed = remember(item.taskKey, item.updatedAt) { CaptureReviewPrefillPolicy.seed(item) }
            val hasMultipleCandidates = seed.merchantCandidates.size > 1 ||
                seed.amountCandidates.size > 1 || seed.categoryCandidates.size > 1
            var editing by remember(item.taskKey, item.updatedAt) {
                mutableStateOf(!seed.draft.canConfirmDirectly || hasMultipleCandidates)
            }
            var merchant by remember(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.merchant.orEmpty()) }
            var amount by remember(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.amount?.toString().orEmpty()) }
            var l1 by remember(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.l1Category) }
            var l2 by remember(item.taskKey, item.updatedAt) { mutableStateOf(seed.draft.l2Category.orEmpty()) }
            val cardShape = RoundedCornerShape(18.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .whiteCardShadow(cardShape),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.reasonMessage, fontWeight = FontWeight.SemiBold)
                    item.issues.drop(1).forEach { issue ->
                        Text(issue.message, style = MaterialTheme.typography.bodySmall)
                    }
                    if (editing) {
                        CandidateChoiceRow(
                            title = "识别到的商家候选",
                            values = seed.merchantCandidates,
                            selected = merchant,
                            onSelect = { merchant = it }
                        )
                        OutlinedTextField(merchant, { merchant = it }, label = { Text("商户") }, modifier = Modifier.fillMaxWidth())
                        CandidateChoiceRow(
                            title = "识别到的金额候选",
                            values = seed.amountCandidates.map { it.toString() },
                            labels = seed.amountCandidates.map(MoneyText::cny),
                            selected = amount,
                            onSelect = { amount = it }
                        )
                        OutlinedTextField(
                            amount,
                            { amount = it },
                            label = { Text("金额") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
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
                            L1Category.entries.forEach { category ->
                                FilterChip(
                                    selected = l1 == category,
                                    onClick = {
                                        l1 = category
                                        l2 = CaptureReviewPrefillPolicy.recommendedL2(
                                            l1 = category,
                                            merchant = merchant,
                                            rawText = seed.draft.rawText,
                                            amount = amount.toDoubleOrNull(),
                                            sourceType = seed.draft.sourceType
                                        )
                                    },
                                    label = { Text(category.label) }
                                )
                            }
                        }
                        CandidateChoiceRow(
                            title = "二级分类",
                            values = l1?.let { CategoryCatalog.l2OptionsFor(it) }.orEmpty(),
                            selected = l2,
                            onSelect = { l2 = it }
                        )
                    } else {
                        Text("商户：${item.draft.merchant ?: "待补充"}  金额：${item.draft.amount?.let(MoneyText::cny) ?: "待补充"}")
                        Text(
                            "分类：${item.draft.l1Category?.label ?: "待补充"} · ${item.draft.l2Category ?: "待补充"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val editedDraft = seed.draft.copy(
                        merchant = merchant.trim().takeIf(String::isNotBlank),
                        amount = amount.toDoubleOrNull(),
                        l1Category = l1,
                        l2Category = l2.trim().takeIf(String::isNotBlank)
                    )
                    Button(
                        enabled = !editing || editedDraft.canConfirmDirectly,
                        onClick = {
                        if (!editing && !item.draft.canConfirmDirectly) {
                            editing = true
                            return@Button
                        }
                        val edited = if (!editing) null else editedDraft
                        onConfirm(item.taskKey, edited)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when {
                                editing && editedDraft.canConfirmDirectly -> "确认录入"
                                editing -> "补充后录入"
                                item.draft.canConfirmDirectly -> "确认录入"
                                else -> "补充后录入"
                            }
                        )
                    }
                    OutlinedButton(onClick = { editing = !editing }, modifier = Modifier.fillMaxWidth()) { Text(if (editing) "取消修改" else "修改后录入") }
                    OutlinedButton(onClick = { onReject(item.taskKey) }, modifier = Modifier.fillMaxWidth()) { Text("不录入") }
                }
            }
        }
        item { OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("稍后处理") } }
    }
}

@Composable
private fun CandidateChoiceRow(
    title: String,
    values: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    labels: List<String> = values
) {
    if (values.isEmpty()) return
    Text(title, style = MaterialTheme.typography.labelLarge)
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        values.forEachIndexed { index, value ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(labels.getOrElse(index) { value }) }
            )
        }
    }
}
