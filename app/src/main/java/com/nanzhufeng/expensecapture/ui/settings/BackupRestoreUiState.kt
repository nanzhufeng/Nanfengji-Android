package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.backup.BackupFormat
import com.nanzhufeng.expensecapture.data.backup.BackupFormatInspection
import com.nanzhufeng.expensecapture.data.backup.FullBackupPreview
import com.nanzhufeng.expensecapture.data.backup.RestorePermission
import com.nanzhufeng.expensecapture.data.backup.RestorePreview

enum class BackupRestoreStep {
    HOME,
    EXPORT_PREVIEW,
    PASSWORD,
    RESTORE_PREVIEW,
    LEGACY_PORTABLE,
    RESTORING,
    RESULT
}

internal fun canLeaveBackupRestore(state: BackupRestoreUiState): Boolean = !state.busy

internal fun backupRestoreLeaveMessage(state: BackupRestoreUiState): String =
    if (state.busy) "恢复进行中，请等待完成" else state.primaryMessage

/** 页面只保存可展示数据；归档暂存目录由 RestoreStageSession 统一管理。 */
data class BackupRestoreUiState(
    val step: BackupRestoreStep = BackupRestoreStep.HOME,
    val busy: Boolean = false,
    val replaceEnabled: Boolean = false,
    /** 用户可以请求恢复；非空账本的快照在协调器开始恢复后创建并校验。 */
    val restoreRequestEnabled: Boolean = true,
    val primaryMessage: String = "创建完整备份或从完整备份恢复。",
    val errorMessage: String = "",
    val mergeLabel: String = "合并导入（高级）",
    val isConfirmedFullBackup: Boolean = false,
    val exportPreview: FullBackupPreview? = null,
    val restorePreview: RestorePreview? = null,
    val permissionMessages: List<String> = emptyList(),
    val legacyWarning: String = ""
) {
    companion object {
        fun preview(nonEmptyTarget: Boolean, rollbackReady: Boolean): BackupRestoreUiState =
            BackupRestoreUiState(
                step = BackupRestoreStep.RESTORE_PREVIEW,
                replaceEnabled = !nonEmptyTarget || rollbackReady,
                primaryMessage = when {
                    !nonEmptyTarget -> "当前账本为空，可开始完整恢复。"
                    rollbackReady -> "回滚快照已创建，可选择完整替换（推荐）或合并导入（高级）。"
                    else -> "当前账本已有数据，需先创建回滚快照后才能完整替换。"
                }
            )

        fun forInspection(inspection: BackupFormatInspection): BackupRestoreUiState = when (inspection.format) {
            BackupFormat.LEGACY_PORTABLE_V2,
            BackupFormat.LEGACY_PORTABLE_V3,
            BackupFormat.LEGACY_PORTABLE_V4 -> BackupRestoreUiState(
                step = BackupRestoreStep.LEGACY_PORTABLE,
                primaryMessage = "旧版便携账本：${inspection.warning}",
                legacyWarning = inspection.warning
            )

            BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE -> BackupRestoreUiState(
                step = BackupRestoreStep.PASSWORD,
                primaryMessage = inspection.warning,
                isConfirmedFullBackup = false
            )

            BackupFormat.FULL_V1,
            BackupFormat.FULL_V2,
            BackupFormat.FULL_V3,
    BackupFormat.FULL_V4,
            BackupFormat.PASSWORD_PROTECTED_FULL_BACKUP -> BackupRestoreUiState(
                step = BackupRestoreStep.RESTORING,
                busy = true,
                primaryMessage = "正在校验完整备份…",
                isConfirmedFullBackup = true
            )

            BackupFormat.UNSUPPORTED -> BackupRestoreUiState(
                step = BackupRestoreStep.RESULT,
                errorMessage = inspection.warning,
                primaryMessage = "无法使用此备份文件。"
            )
        }

        fun exportPreview(preview: FullBackupPreview? = null, passwordProtected: Boolean): BackupRestoreUiState =
            BackupRestoreUiState(
                step = BackupRestoreStep.EXPORT_PREVIEW,
                exportPreview = preview,
                primaryMessage = if (passwordProtected) {
                    "密码仅用于本次创建，不会保存到 App 或备份中。"
                } else {
                    "未设置密码：备份包含明文账本和支付截图，请妥善保存。"
                }
            )

        fun restorePreview(preview: RestorePreview): BackupRestoreUiState = preview(
            nonEmptyTarget = !preview.targetIsEmpty,
            rollbackReady = false
        ).copy(
            restorePreview = preview,
            isConfirmedFullBackup = true,
            permissionMessages = permissionMessages(preview.permissionsToRegrant),
            primaryMessage = if (preview.targetIsEmpty) {
                "当前账本为空，可开始完整恢复。"
            } else {
                "开始恢复前会创建并校验内部回滚快照，再替换或合并当前账本。"
            }
        )

        fun result(permissions: Set<RestorePermission>, message: String = "完整恢复已完成。") = BackupRestoreUiState(
            step = BackupRestoreStep.RESULT,
            primaryMessage = if (permissions.isEmpty()) message else "$message 以下能力需重新授权。",
            permissionMessages = permissionMessages(permissions),
            isConfirmedFullBackup = true
        )

        fun failure(message: String) = BackupRestoreUiState(
            step = BackupRestoreStep.RESULT,
            primaryMessage = "操作未完成。",
            errorMessage = message
        )

        private fun permissionMessages(permissions: Set<RestorePermission>): List<String> = permissions.map { permission ->
            when (permission) {
                RestorePermission.SCREENSHOT_MEDIA_ACCESS -> "截图读取意愿已恢复，仍需相册或文件权限"
                RestorePermission.SCREENSHOT_OVERLAY -> "系统屏幕提示仍需悬浮层权限"
                RestorePermission.NOTIFICATION_ACCESS -> "通知辅助仍需通知读取权限"
                RestorePermission.ALL_FILES_ACCESS -> "自动删除原图仍需管理所有文件权限"
            }
        }
    }
}
