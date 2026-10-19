package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors

/** Explicit private-original cleanup; independent of local-data checkbox selection. */
@Composable
internal fun EvidenceStorageManagementCard(
    evidenceStorageState: EvidenceStorageManagementUiState,
    onRefreshEvidenceStorage: () -> Unit,
    onShowEvidenceClearConfirmation: () -> Unit,
    onDismissEvidenceClearConfirmation: () -> Unit,
    onClearConfirmedEvidence: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("证据图片存储管理", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("只清理已确认入账或确认重复的私有原图；不会自动清理待核对或拒绝证据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val summary = evidenceStorageState.summary
            Text(
                "可用 ${summary.availableCount} · 原图缺失 ${summary.originalMissingCount} · 已清理 ${summary.userClearedCount} · 写入失败 ${summary.writeFailedCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "当前原图占用 ${temporaryBytes(summary.bytesOnDisk)} · 可释放 ${temporaryBytes(evidenceStorageState.clearableBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.residualCleanupPendingCount > 0L) {
                Text(
                    "已清理原图，残留清理待重试：${summary.residualCleanupPendingCount} 个 · ${temporaryBytes(summary.residualCleanupPendingBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SuishoujiColors.DustyRed
                )
            }
            AppSecondaryButton(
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
                AppSecondaryButton(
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
}
