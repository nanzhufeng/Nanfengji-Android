package com.nanzhufeng.expensecapture.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionPlanCategoryChoice
import com.nanzhufeng.expensecapture.data.subscription.subscriptionPlanCategoryChoices
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionSchedule
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.viewmodel.SubscriptionPlansUiState
import java.time.LocalDate

@Composable
fun SubscriptionPlansScreen(
    state: SubscriptionPlansUiState,
    categoryGroups: List<ManagedCategoryGroup>,
    onBack: () -> Unit,
    onSave: (SubscriptionPlanEntity) -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onArchive: (Long) -> Unit,
    draftStore: SubscriptionEditorDraftStore,
    onOpenLedger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var editingPlan by remember { mutableStateOf<SubscriptionPlanEntity?>(null) }
    var archivePlan by remember { mutableStateOf<SubscriptionPlanEntity?>(null) }
    val categoryChoices = remember(categoryGroups) { subscriptionPlanCategoryChoices(categoryGroups) }

    LaunchedEffect(state.saveResult?.savedPlanId) {
        state.saveResult?.let { result ->
            draftStore.clear(result.draftPlanId)
            editingPlan = null
        }
    }

    editingPlan?.let { plan ->
        BackHandler { if (!state.isSaving) editingPlan = null }
        SubscriptionPlanEditorPage(
            plan = plan,
            categoryChoices = categoryChoices,
            draftStore = draftStore,
            saving = state.isSaving,
            onBack = { if (!state.isSaving) editingPlan = null },
            onSave = onSave,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    BackHandler(onBack = onBack)

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 40.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onBack) { Text("‹ 返回") }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("定期扣款计划", fontWeight = FontWeight.Bold)
                    }
                }
            }
            state.message?.let { message ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SuishoujiColors.MossGreen.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(message, color = SuishoujiColors.MossGreen, modifier = Modifier.weight(1f))
                        if (state.saveResult?.createdExpenseIds?.isNotEmpty() == true) {
                            TextButton(onClick = onOpenLedger) { Text("查看流水") }
                        }
                    }
                }
            }
            item { SectionHeading("启用中 ${state.active.size} 项") }
            if (state.active.isEmpty()) item { EmptyPlanHint() }
            items(state.active, key = { it.id }) { plan ->
                SubscriptionPlanCard(plan, paused = false, onEdit = { editingPlan = plan }, onPauseOrResume = { onPause(plan.id) }, onArchive = { archivePlan = plan })
            }
            if (state.paused.isNotEmpty()) {
                item { SectionHeading("已暂停 ${state.paused.size} 项") }
                items(state.paused, key = { it.id }) { plan ->
                    SubscriptionPlanCard(plan, paused = true, onEdit = { editingPlan = plan }, onPauseOrResume = { onResume(plan.id) }, onArchive = { archivePlan = plan })
                }
            }
        }
        Button(
            onClick = { editingPlan = newSubscriptionPlan(defaultCategoryChoice(categoryChoices)) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.SoftPurple)
        ) { Text("添加定期扣款") }
    }

    archivePlan?.let { plan ->
        AppAlertDialog(
            onDismissRequest = { archivePlan = null },
            containerColor = colors.modalSurface,
            title = { Text("归档定期扣款？") },
            text = { Text("计划会从列表隐藏，不会删除已经生成的流水；当前版本不能直接恢复。") },
            confirmButton = { TextButton(onClick = { onArchive(plan.id); archivePlan = null }) { Text("归档", color = SuishoujiColors.DustyRed) } },
            dismissButton = { TextButton(onClick = { archivePlan = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SectionHeading(text: String) = Text(text, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

@Composable
private fun EmptyPlanHint() {
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).padding(14.dp)
    ) { Text("还没有定期扣款计划。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun SubscriptionPlanCard(
    plan: SubscriptionPlanEntity,
    paused: Boolean,
    onEdit: () -> Unit,
    onPauseOrResume: () -> Unit,
    onArchive: () -> Unit
) {
    val nextDate = SubscriptionSchedule.nextDueDate(plan.cadence, plan.billingMonth, plan.billingDay, LocalDate.ofEpochDay(plan.effectiveStartEpochDay), LocalDate.now())
    val accent = SuishoujiColors.SoftPurple
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)).clickable(onClick = onEdit).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(42.dp).background(accent.copy(alpha = 0.13f), CircleShape), contentAlignment = Alignment.Center) {
                FlatIcon(FlatIconKind.AI_KNOT, accent, Modifier.size(23.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(plan.merchant, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("${plan.l1Category.label} · ${plan.l2Category}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(MoneyText.currency(plan.amount, plan.currencyCode), color = accent, fontWeight = FontWeight.Bold)
        }
        Text("${cadenceLabel(plan)} · 下次 ${nextDate.monthValue}月${nextDate.dayOfMonth}日${if (paused) " · 已暂停" else ""}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPauseOrResume, modifier = Modifier.weight(1f)) { Text(if (paused) "恢复" else "暂停") }
            OutlinedButton(
                onClick = onArchive,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, SuishoujiColors.DustyRed.copy(alpha = 0.55f))
            ) { Text("归档", color = SuishoujiColors.DustyRed) }
        }
    }
}

@Composable
private fun SubscriptionPlanEditorPage(
    plan: SubscriptionPlanEntity,
    categoryChoices: List<SubscriptionPlanCategoryChoice>,
    draftStore: SubscriptionEditorDraftStore,
    saving: Boolean,
    onBack: () -> Unit,
    onSave: (SubscriptionPlanEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val datePickerColors = appDatePickerColors()
    val datePickerState = rememberAppDatePickerState()
    val defaultChoice = defaultCategoryChoice(categoryChoices)
    var draft by remember(plan.id) { mutableStateOf(draftStore.load(plan.id) ?: SubscriptionEditorDraft.fromPlan(plan, defaultChoice?.l2Category.orEmpty())) }
    fun updateDraft(transform: (SubscriptionEditorDraft) -> SubscriptionEditorDraft) {
        draft = transform(draft)
        draftStore.save(plan.id, draft)
    }
    AppDatePickerHost(datePickerState, datePickerColors)
    val selectedCategoryLabel = categoryChoices.firstOrNull { it.l1Category == draft.l1Category && it.l2Category == draft.l2Category }?.label
        ?: "${draft.l1Category.label} · ${draft.l2Category}"

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 40.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, enabled = !saving) { Text("‹ 返回") }
            Text(
                if (plan.id == 0L) "添加定期扣款" else "编辑定期扣款",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SubscriptionCategoryDropdown(
                    value = selectedCategoryLabel,
                    choices = categoryChoices,
                    onSelect = { choice -> updateDraft { current -> current.copy(l1Category = choice.l1Category, l2Category = choice.l2Category) } }
                )
                NativeFormTextField("商家或平台", draft.merchant, { value -> updateDraft { current -> current.copy(merchant = value) } }, labelWidth = 88.dp, placeholder = "例如：中国移动、OpenAI")
                NativeFormTextField("金额", draft.amountText, { value -> updateDraft { current -> current.copy(amountText = value) } }, placeholder = "0.00")
                CurrencySelector(currency = draft.currencyCode, onSelect = { code -> updateDraft { current -> current.copy(currencyCode = code) } })
                SubscriptionCadenceSelector(cadence = draft.cadence, onSelect = { cadence -> updateDraft { current -> current.copy(cadence = cadence) } })
                val startDate = LocalDate.ofEpochDay(draft.startDateEpochDay)
                if (draft.cadence == SubscriptionCadence.MONTHLY) {
                    SubscriptionDayDropdown(
                        day = draft.billingDayText.toIntOrNull() ?: startDate.dayOfMonth,
                        onSelect = { day -> updateDraft { current -> current.copy(billingDayText = day.toString()) } }
                    )
                } else {
                    FormPickerRow("开始日期", "${startDate.year}-${startDate.monthValue}-${startDate.dayOfMonth}") {
                        datePickerState.showAppDatePicker(startDate) { year, month, day ->
                            updateDraft { current -> current.copy(startDateEpochDay = LocalDate.of(year, month + 1, day).toEpochDay()) }
                        }
                    }
                }
                NativeFormTextField("服务详情", draft.note, { value -> updateDraft { current -> current.copy(note = value) } }, placeholder = "可选", labelWidth = 88.dp)
            }
        }
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Button(
                onClick = { onSave(draft.toPlan(plan)) },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.SoftPurple)
            ) { Text(if (saving) "正在保存…" else "保存定期扣款") }
        }
    }
}

@Composable
private fun SubscriptionCategoryDropdown(
    value: String,
    choices: List<SubscriptionPlanCategoryChoice>,
    onSelect: (SubscriptionPlanCategoryChoice) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("分类", modifier = Modifier.padding(start = 2.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)).clickable { expanded = true }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(value, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.fillMaxWidth(0.88f).fillMaxHeight(0.56f)) {
                choices.forEach { choice ->
                    DropdownMenuItem(text = { Text(choice.label) }, onClick = { onSelect(choice); expanded = false })
                }
            }
        }
    }
}

@Composable
private fun CurrencySelector(currency: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("CNY", "HKD", "USD").forEach { code ->
            OutlinedButton(onClick = { onSelect(code) }, modifier = Modifier.weight(1f)) { Text(if (currency == code) "✓ $code" else code) }
        }
    }
}

@Composable
private fun SubscriptionCadenceSelector(cadence: SubscriptionCadence, onSelect: (SubscriptionCadence) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("扣款周期", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onSelect(SubscriptionCadence.MONTHLY) }, modifier = Modifier.weight(1f)) { Text(if (cadence == SubscriptionCadence.MONTHLY) "✓ 每月" else "每月") }
            OutlinedButton(onClick = { onSelect(SubscriptionCadence.YEARLY) }, modifier = Modifier.weight(1f)) { Text(if (cadence == SubscriptionCadence.YEARLY) "✓ 每年" else "每年") }
        }
    }
}

@Composable
private fun SubscriptionDayDropdown(day: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("每月扣款日", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Box(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth().height(48.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)).clickable { expanded = true }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("每月 $day 日", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.fillMaxHeight(0.56f)) {
                (1..31).forEach { option -> DropdownMenuItem(text = { Text("每月 $option 日") }, onClick = { onSelect(option); expanded = false }) }
            }
        }
    }
}

@Composable
private fun FormPickerRow(label: String, value: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.padding(start = 2.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.weight(1f).height(48.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun defaultCategoryChoice(choices: List<SubscriptionPlanCategoryChoice>): SubscriptionPlanCategoryChoice? =
    choices.firstOrNull { it.l1Category == L1Category.MEMBERSHIP } ?: choices.firstOrNull()

private fun newSubscriptionPlan(defaultChoice: SubscriptionPlanCategoryChoice?): SubscriptionPlanEntity = SubscriptionPlanEntity(
    planKey = "",
    displayName = "",
    merchant = "",
    normalizedMerchant = "",
    amount = 0.0,
    l1Category = defaultChoice?.l1Category ?: L1Category.MEMBERSHIP,
    region = Region.CN,
    currencyCode = "CNY",
    accountName = "",
    l2Category = defaultChoice?.l2Category.orEmpty(),
    note = "",
    cadence = SubscriptionCadence.MONTHLY,
    billingMonth = null,
    billingDay = LocalDate.now().dayOfMonth,
    effectiveStartEpochDay = LocalDate.now().toEpochDay()
)

private fun cadenceLabel(plan: SubscriptionPlanEntity): String = when (plan.cadence) {
    SubscriptionCadence.MONTHLY -> "每月 ${plan.billingDay} 日"
    SubscriptionCadence.YEARLY -> "每年 ${plan.billingMonth} 月 ${plan.billingDay} 日"
}
