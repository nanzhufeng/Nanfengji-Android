package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryCleanupResult
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryStorageSummary
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.ExpandedReadingMaxWidth
import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Presentation only: temporary storage and ledger deletion retain independent owners. */
@Composable
internal fun DataCleanupSettingsScreen(
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult,
    onClearData: (DataClearSelection) -> Unit,
    onBack: () -> Unit,
    evidenceStorageState: EvidenceStorageManagementUiState,
    onRefreshEvidenceStorage: () -> Unit,
    onShowEvidenceClearConfirmation: () -> Unit,
    onDismissEvidenceClearConfirmation: () -> Unit,
    onClearConfirmedEvidence: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    var summary by remember { mutableStateOf<TemporaryStorageSummary?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var temporaryBusy by remember { mutableStateOf(false) }
    var ledger by rememberSaveable { mutableStateOf(false) }
    var learning by rememberSaveable { mutableStateOf(false) }
    var categories by rememberSaveable { mutableStateOf(false) }
    var report by rememberSaveable { mutableStateOf(false) }
    var subscriptions by rememberSaveable { mutableStateOf(false) }
    var confirmationVisible by remember { mutableStateOf(false) }
    val selection = DataClearSelection(ledger, learning, categories, report, subscriptions)
    val choices = listOf(
        CleanupChoice("账本和退款关系", "已录入的账单及退款关联", FlatIconKind.BOOK, ledger) { ledger = it },
        CleanupChoice("个人学习规则", "积累的个性化分类规则", FlatIconKind.STUDY_TOOL, learning) { learning = it },
        CleanupChoice("自定义分类", "自行创建的分类", FlatIconKind.BOX, categories) { categories = it },
        CleanupChoice("本次导入报告", "最近一次导入的结果记录", FlatIconKind.TABLE_FILE, report) { report = it },
        CleanupChoice("订阅计划和执行记录", "定期扣款计划及执行历史", FlatIconKind.CALENDAR, subscriptions) { subscriptions = it }
    )
    val selectedChoices = choices.filter { it.checked }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        onDismissEvidenceClearConfirmation()
        onRefreshEvidenceStorage()
        try {
            summary = withContext(Dispatchers.IO) { readTemporaryStorage() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            message = "无法读取临时文件，请返回后重试。"
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = ExpandedReadingMaxWidth).fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            SecondaryPageHeader(title = "数据清理", onBack = onBack)
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    CleanupSurface {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CleanupGlyph(FlatIconKind.BOX, SuishoujiColors.MistBlue)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("临时文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                    Text("不影响账单和已保存文件", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(summary?.let { temporaryBytes(it.totalBytes) } ?: "—", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            temporaryBusy = true
                                            try {
                                                val (result, refreshed) = withContext(Dispatchers.IO) {
                                                    clearTemporaryStorage() to runCatching { readTemporaryStorage() }.getOrNull()
                                                }
                                                summary = refreshed
                                                message = buildList {
                                                    add("已释放 ${temporaryBytes(result.releasedBytes)}")
                                                    if (result.skippedActiveItemCount > 0) add("使用中的 ${result.skippedActiveItemCount} 项已保留")
                                                    if (result.failedItemCount > 0) add("${result.failedItemCount} 项未清理，可稍后重试")
                                                }.joinToString("；")
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                message = "清理未完成，请稍后重试。"
                                            } finally {
                                                temporaryBusy = false
                                            }
                                        }
                                    },
                                    enabled = !temporaryBusy && (summary?.itemCount ?: 0) > 0
                                ) { Text(if (temporaryBusy) "清理中…" else "清理") }
                            }
                            val status = message ?: when {
                                summary == null -> "正在读取…"
                                summary?.itemCount == 0 -> "暂无临时文件需要清理"
                                else -> "仅清理闲置文件，正在使用的文件会保留"
                            }
                            Text(status, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
                item {
                    EvidenceStorageManagementCard(
                        evidenceStorageState = evidenceStorageState,
                        onRefreshEvidenceStorage = onRefreshEvidenceStorage,
                        onShowEvidenceClearConfirmation = onShowEvidenceClearConfirmation,
                        onDismissEvidenceClearConfirmation = onDismissEvidenceClearConfirmation,
                        onClearConfirmedEvidence = onClearConfirmedEvidence
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("清除本地数据", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Text("只清除勾选内容，通知读取授权会保留", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
                item {
                    CleanupSurface {
                        Column {
                            choices.forEachIndexed { index, choice ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(if (choice.checked) colors.surfaceRaised else Color.Transparent)
                                        .toggleable(value = choice.checked, role = Role.Checkbox, onValueChange = choice.onChange)
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CleanupGlyph(choice.icon, colors.textSecondary)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(choice.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        Text(choice.detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                    Checkbox(
                                        checked = choice.checked, onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(checkedColor = colors.primaryAccent, checkmarkColor = colors.onAccent)
                                    )
                                }
                                if (index < choices.lastIndex) {
                                    Box(Modifier.fillMaxWidth().padding(start = 66.dp).height(1.dp).background(colors.divider.copy(alpha = 0.5f)))
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = { confirmationVisible = true },
                        enabled = selection.hasSelection && !temporaryBusy,
                        shape = com.nanzhufeng.expensecapture.ui.common.AppButtonShape,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onAccent),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)
                    ) {
                        Text("清除所选", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    if (confirmationVisible) {
        AppAlertDialog(
            onDismissRequest = { confirmationVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("确认清除所选数据？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(selectedChoices.joinToString("\n") { "• ${it.title}" })
                    Text("清除后无法撤销，请确认已备份所需内容。", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmationVisible = false
                    onClearData(selection)
                    ledger = false; learning = false; categories = false; report = false; subscriptions = false
                }) { Text("确认清除", color = colors.error) }
            },
            dismissButton = { TextButton(onClick = { confirmationVisible = false }) { Text("取消") } }
        )
    }
}

private data class CleanupChoice(
    val title: String,
    val detail: String,
    val icon: FlatIconKind,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit
)

@Composable
private fun CleanupSurface(content: @Composable () -> Unit) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(18.dp)
    Card(Modifier.fillMaxWidth().whiteCardShadow(shape), shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) { content() }
}

@Composable
private fun CleanupGlyph(kind: FlatIconKind, accent: Color) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        FlatIcon(kind, accent, Modifier.size(30.dp))
    }
}
