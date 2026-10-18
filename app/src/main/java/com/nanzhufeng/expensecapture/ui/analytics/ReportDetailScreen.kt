package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.foundation.layout.statusBarsPadding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.ledger.mutation.BatchCategoryResult
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import com.nanzhufeng.expensecapture.ui.capture.ExpenseCard
import com.nanzhufeng.expensecapture.ui.capture.ExpenseCategoryPicker
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.ReportDetailUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailScreen(
    state: ReportDetailUiState,
    onBack: () -> Unit,
    onLoadMore: (LedgerPageDirection) -> Unit,
    onRetry: () -> Unit,
    onOpenEditor: (ExpenseEntity) -> Unit,
    onDuplicateExpense: (ExpenseEntity) -> Unit,
    onRefundExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier,
    pendingActionIds: Set<Long> = emptySet(),
    categoryGroups: List<ManagedCategoryGroup> = emptyList(),
    onChangeCategories: suspend (Set<Long>, CategoryChoice) -> BatchCategoryResult = { _, _ -> BatchCategoryResult.Rejected("分类服务不可用") },
    onBatchSaved: (Int) -> Unit = {}
) {
    val colors = LocalAppSkinTokens.current
    val context = LocalContext.current.applicationContext
    val categoryPreference = remember(context) { BatchCategoryPreferenceStore(context) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val textButtonColors = ButtonDefaults.textButtonColors(contentColor = colors.primaryAccent)
    val actionColors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.onAccent)
    val scope = rememberCoroutineScope()
    fun cancelSelection() { if (!saving) { selecting = false; selected = emptyList(); picking = false; error = null } }
    fun toggle(id: Long) { selected = if (id in selected) selected - id else selected + id }
    BackHandler(selecting && !picking) { cancelSelection() }

    Column(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SecondaryPageHeader(
            title = state.title.removeSuffix("明细").trimEnd(),
            onBack = { if (selecting) cancelSelection() else onBack() },
            backEnabled = !saving,
            modifier = Modifier.padding(horizontal = 16.dp),
            trailingContent = {
                IconButton(
                    onClick = { if (selecting) cancelSelection() else selecting = true },
                    enabled = !saving && state.window.items.isNotEmpty(),
                    modifier = Modifier.size(48.dp).clip(CircleShape)
                ) {
                    Icon(Icons.Outlined.Checklist, contentDescription = if (selecting) "退出多选" else "多选",
                        tint = if (selecting) colors.primaryAccent else colors.textPrimary)
                }
            }
        )
        if (selecting) Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(colors = textButtonColors, onClick = { selected = (selected + state.window.items.map { it.id }).distinct() }, enabled = !saving) { Text("全选已加载") }
            TextButton(colors = textButtonColors, onClick = { selected = emptyList() }, enabled = selected.isNotEmpty() && !saving) { Text("清空选择") }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(colors.surface),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            state.errorMessage?.let { message -> item { Text(message, color = colors.error, modifier = Modifier.fillMaxWidth().clickable(onClick = onRetry).padding(10.dp)) } }
            itemsIndexed(state.window.items, key = { _, expense -> expense.id }) { index, expense ->
                ReportDetailLoadTrigger(index, state.window.items.size, onLoadMore)
                ExpenseCard(
                    expense, onClick = { if (selecting) toggle(expense.id) else onOpenEditor(expense) },
                    onCopy = { onDuplicateExpense(expense) }, onRefund = { onRefundExpense(expense) }, onDelete = { onDeleteExpense(expense) },
                    embedded = true,
                    sectionEnd = index == state.window.items.lastIndex,
                    selected = if (selecting) expense.id in selected else null,
                    busy = expense.id in pendingActionIds,
                    onLongClick = { selecting = true; if (expense.id !in selected) selected = selected + expense.id }
                )
            }
        }
        if (selecting) Button(colors = actionColors, onClick = { error = null; picking = true }, enabled = selected.isNotEmpty() && categoryGroups.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text("修改 ${selected.size} 条的分类")
        }
    }
    if (picking && categoryGroups.isNotEmpty()) {
        val initial = state.window.items.firstOrNull { it.id in selected }
        val initialGroup = categoryGroups.firstOrNull { it.l1 == initial?.l1Category } ?: categoryGroups.first()
        val initialChoice = remember {
            categoryPreference.read(categoryGroups, initial?.let { CategoryChoice(it.l1Category, it.l2Category) })
                ?: CategoryChoice(initialGroup.l1, initialGroup.defaultL2Name())
        }
        var category by rememberSaveable(stateSaver = com.nanzhufeng.expensecapture.ui.common.L1CategoryStateSaver) { mutableStateOf(initialChoice.l1) }
        var l2 by rememberSaveable { mutableStateOf(initialChoice.l2) }
        val valid = categoryGroups.any { group -> group.l1 == category && group.l2Options.any { it.enabled && it.name == l2 } }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !saving })
        ModalBottomSheet(onDismissRequest = { if (!saving) picking = false }, sheetState = sheetState, containerColor = colors.modalSurface) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(.82f)) {
                Text("应用到已选 ${selected.size} 条", Modifier.padding(horizontal = 18.dp), color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                Text("仅修改分类，金额、时间和备注保持不变", Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f)) {
                    ExpenseCategoryPicker(category, l2, categoryGroups,
                        onCategory = { if (!saving) {
                            category = it
                            l2 = categoryGroups.first { group -> group.l1 == it }.defaultL2Name()
                            categoryPreference.write(CategoryChoice(category, l2), categoryGroups)
                        } },
                        onL2 = { if (!saving) {
                            l2 = it
                            categoryPreference.write(CategoryChoice(category, l2), categoryGroups)
                        } }, onManageCategories = null)
                }
                error?.let { Text(it, Modifier.padding(horizontal = 18.dp), color = colors.error, style = MaterialTheme.typography.bodySmall) }
                Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(colors = textButtonColors, onClick = { picking = false }, enabled = !saving) { Text("取消") }
                    Button(colors = actionColors, enabled = !saving && valid && selected.isNotEmpty(), modifier = Modifier.weight(1f), onClick = {
                        if (!saving) {
                            val ids = selected.toSet(); val choice = CategoryChoice(category, l2)
                            saving = true; error = null
                            scope.launch {
                                try {
                                    when (val result = onChangeCategories(ids, choice)) {
                                        is BatchCategoryResult.Saved -> { picking = false; selecting = false; selected = emptyList(); onBatchSaved(result.changedCount) }
                                        is BatchCategoryResult.Rejected -> error = result.reason
                                    }
                                } catch (cancel: CancellationException) { throw cancel }
                                catch (_: Exception) { error = "未保存，请重试；已选流水仍保留" }
                                finally { saving = false }
                            }
                        }
                    }) { Text(if (saving) "正在保存…" else "应用到 ${selected.size} 条") }
                }
            }
        }
    }
}
