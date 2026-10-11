package com.nanzhufeng.expensecapture.ui.settings

import android.text.InputType
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.backup.RestoreMode
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

/**
 * 完整备份只通过这个独立页面进入；CSV/XLSX 和图片导入仍在原来的记录来源页面。
 * 密码字段直接嵌在 Compose 页面，不使用 Dialog 或 BottomSheet，保留系统文字选择路径。
 */
@Composable
fun BackupRestoreScreen(
    state: BackupRestoreUiState,
    password: String,
    passwordProtectionEnabled: Boolean,
    onPasswordChange: (String) -> Unit,
    onPasswordProtectionChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onRequestExportPreview: () -> Unit,
    onCreateBackup: () -> Unit,
    onPickBackupToRestore: () -> Unit,
    onVerifyPassword: () -> Unit,
    onRestore: (RestoreMode) -> Unit,
    onRestoreLegacy: () -> Unit,
    onDismissResult: () -> Unit,
    evidenceStorageState: EvidenceStorageManagementUiState,
    onRefreshEvidenceStorage: () -> Unit,
    onShowEvidenceClearConfirmation: () -> Unit,
    onDismissEvidenceClearConfirmation: () -> Unit,
    onClearConfirmedEvidence: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    BackHandler(onBack = onBack)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = BackupRestoreTopPadding),
                verticalArrangement = Arrangement.spacedBy(BackupRestoreCardSpacing)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("账本备份与恢复", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("完整备份包含流水、分类、定期扣款、证据记录和原图。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    when (state.step) {
                        BackupRestoreStep.HOME -> BackupHomeCard(
                            onRequestExportPreview,
                            onPickBackupToRestore,
                            evidenceStorageState,
                            onRefreshEvidenceStorage,
                            onShowEvidenceClearConfirmation,
                            onDismissEvidenceClearConfirmation,
                            onClearConfirmedEvidence
                        )
                        BackupRestoreStep.EXPORT_PREVIEW -> ExportPreviewCard(state, password, passwordProtectionEnabled, onPasswordChange, onPasswordProtectionChange, onCreateBackup)
                        BackupRestoreStep.PASSWORD -> PasswordCard(state, password, onPasswordChange, onVerifyPassword)
                        BackupRestoreStep.RESTORE_PREVIEW -> RestorePreviewCard(state, onRestore)
                        BackupRestoreStep.LEGACY_PORTABLE -> LegacyPortableCard(state, onRestoreLegacy)
                        BackupRestoreStep.RESTORING -> ProgressCard(state.primaryMessage)
                        BackupRestoreStep.RESULT -> ResultCard(state, onDismissResult)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupHomeCard(
    onRequestExportPreview: () -> Unit,
    onPickBackupToRestore: () -> Unit,
    evidenceStorageState: EvidenceStorageManagementUiState,
    onRefreshEvidenceStorage: () -> Unit,
    onShowEvidenceClearConfirmation: () -> Unit,
    onDismissEvidenceClearConfirmation: () -> Unit,
    onClearConfirmedEvidence: () -> Unit
) {
    SettingSurface("创建完整备份", "先查看流水、分类、定期扣款、证据记录、原图数量与预计大小。") {
        Button(onClick = onRequestExportPreview, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.MossGreen, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))) {
            Text("创建完整备份")
        }
    }
    SettingSurface("从完整备份恢复", "选择 ZIP 后先校验格式、密码、完整性和可用空间，再显示预览。") {
        OutlinedButton(onClick = onPickBackupToRestore, modifier = Modifier.fillMaxWidth()) { Text("从完整备份恢复") }
    }
    SettingSurface("证据图片存储管理", "只清理已确认入账或确认重复的私有原图；不会自动清理待核对或拒绝证据。") {
        val summary = evidenceStorageState.summary
        Text(
            "可用 ${summary.availableCount} · 原图缺失 ${summary.originalMissingCount} · 已清理 ${summary.userClearedCount} · 写入失败 ${summary.writeFailedCount}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "当前原图占用 ${formatBytes(summary.bytesOnDisk)} · 可释放 ${formatBytes(evidenceStorageState.clearableBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (summary.residualCleanupPendingCount > 0L) {
            Text(
                "已清理原图，残留清理待重试：${summary.residualCleanupPendingCount} 个 · ${formatBytes(summary.residualCleanupPendingBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = SuishoujiColors.DustyRed
            )
        }
        OutlinedButton(
            onClick = onRefreshEvidenceStorage,
            enabled = !evidenceStorageState.busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (evidenceStorageState.isLoading) "正在刷新…" else "刷新存储统计") }
        if (evidenceStorageState.showConfirmation) {
            Text(evidenceStorageClearConfirmationText, style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed)
            Text("将清理 ${evidenceStorageState.clearableCount} 张原图，操作不可恢复。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onClearConfirmedEvidence,
                enabled = !evidenceStorageState.busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.DustyRed, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.DustyRed, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))
            ) { Text(if (evidenceStorageState.isClearing) "正在清理…" else "确认清理原图") }
            OutlinedButton(
                onClick = onDismissEvidenceClearConfirmation,
                enabled = !evidenceStorageState.busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("取消") }
        } else {
            Button(
                onClick = onShowEvidenceClearConfirmation,
                enabled = evidenceStorageState.canRequestClear,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.DustyRed, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.DustyRed, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))
            ) { Text("清理已确认原图（${evidenceStorageState.clearableCount} 张）") }
        }
        if (evidenceStorageState.resultMessage.isNotBlank()) {
            Text(evidenceStorageState.resultMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExportPreviewCard(
    state: BackupRestoreUiState,
    password: String,
    passwordProtectionEnabled: Boolean,
    onPasswordChange: (String) -> Unit,
    onPasswordProtectionChange: (Boolean) -> Unit,
    onCreateBackup: () -> Unit
) {
    SettingSurface("创建完整备份", "备份写入完成后会再次校验清单和内容。") {
        BackupCounts(state.exportPreview?.counts.orEmpty())
        state.exportPreview?.let { preview ->
            Text("原图 ${preview.originalAssetCount} 张 · 缺失 ${preview.missingAssetCount} 张 · 预计 ${formatBytes(preview.originalAssetBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("设置备份密码（推荐）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("密码不会保存；忘记后无法恢复。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = passwordProtectionEnabled, onCheckedChange = onPasswordProtectionChange)
        }
        if (passwordProtectionEnabled) {
            NativeFormTextField(
                label = "密码",
                value = password,
                onValueChange = onPasswordChange,
                placeholder = "本次创建使用",
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
        } else {
            Text("未设置密码：备份包含明文账本和支付截图，请妥善保存。", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed)
        }
        Button(
            onClick = onCreateBackup,
            enabled = !passwordProtectionEnabled || password.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.MossGreen, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))
        ) { Text("选择保存位置并创建") }
    }
}

@Composable
private fun PasswordCard(state: BackupRestoreUiState, password: String, onPasswordChange: (String) -> Unit, onVerifyPassword: () -> Unit) {
    SettingSurface("验证加密归档", state.primaryMessage) {
        NativeFormTextField(
            label = "备份密码",
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "输入后校验格式",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            labelWidth = 88.dp
        )
        Button(onClick = onVerifyPassword, enabled = password.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("验证并预览") }
    }
}

@Composable
private fun RestorePreviewCard(state: BackupRestoreUiState, onRestore: (RestoreMode) -> Unit) {
    val preview = state.restorePreview
    SettingSurface("恢复预览", state.primaryMessage) {
        BackupCounts(preview?.counts.orEmpty())
        preview?.let {
            Text("原图缺失 ${it.missingAssets.size} 张", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.permissionMessages.isNotEmpty()) PermissionList(state.permissionMessages)
        if (preview?.targetIsEmpty == true) {
            Button(onClick = { onRestore(RestoreMode.REPLACE) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.MossGreen, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))) { Text("开始完整恢复") }
        } else {
            Text("完整替换会先创建可回滚快照；合并导入不会静默覆盖冲突。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { onRestore(RestoreMode.REPLACE) }, enabled = state.restoreRequestEnabled, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(SuishoujiColors.MossGreen, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))) { Text("创建回滚快照并完整替换（推荐）") }
            OutlinedButton(onClick = { onRestore(RestoreMode.MERGE) }, enabled = state.restoreRequestEnabled, modifier = Modifier.fillMaxWidth()) { Text("创建回滚快照并${state.mergeLabel}") }
        }
    }
}

@Composable
private fun LegacyPortableCard(state: BackupRestoreUiState, onRestoreLegacy: () -> Unit) {
    SettingSurface("旧版便携账本", state.primaryMessage) {
        Text("它不会进入完整恢复流程，也不包含完整分类、修正学习、完整配置和原始截图。", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed)
        OutlinedButton(onClick = onRestoreLegacy, modifier = Modifier.fillMaxWidth()) { Text("按旧版兼容方式导入") }
    }
}

@Composable
private fun ProgressCard(message: String) {
    SettingSurface("正在处理", message) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.padding(3.dp), strokeWidth = 2.dp)
            Text("请保持页面打开，完成前不会替换当前账本。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultCard(state: BackupRestoreUiState, onDismiss: () -> Unit) {
    SettingSurface("处理结果", state.primaryMessage) {
        if (state.errorMessage.isNotBlank()) Text(state.errorMessage, style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed, fontWeight = FontWeight.SemiBold)
        if (state.permissionMessages.isNotEmpty()) PermissionList(state.permissionMessages)
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("返回备份与恢复") }
    }
}

@Composable
private fun PermissionList(messages: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("恢复后需重新授权", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        messages.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun BackupCounts(counts: Map<String, Long>) {
    if (counts.isEmpty()) return
    val labels = linkedMapOf(
        "expenses" to "流水", "managed_categories" to "分类", "subscription_plans" to "定期扣款",
        "screenshot_evidence" to "证据记录", "evidence_assets" to "原图"
    )
    Column(
        modifier = Modifier.fillMaxWidth().background(SuishoujiColors.MistBlue.copy(alpha = 0.07f), RoundedCornerShape(14.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEach { (key, label) -> Text("$label ${counts[key] ?: 0} 条", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun SettingSurface(title: String, subtitle: String, content: @Composable () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
