package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.backup.BackupFormat
import com.nanzhufeng.expensecapture.data.backup.BackupFormatInspection
import com.nanzhufeng.expensecapture.data.backup.RestorePermission
import com.nanzhufeng.expensecapture.data.backup.RestorePreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreUiStateTest {

    @Test
    fun `non empty target recommends replace only after rollback snapshot`() {
        val state = BackupRestoreUiState.preview(nonEmptyTarget = true, rollbackReady = false)

        assertFalse(state.replaceEnabled)
        assertTrue(state.primaryMessage.contains("创建回滚快照"))
        assertEquals("合并导入（高级）", state.mergeLabel)
    }

    @Test
    fun `real non empty restore preview does not claim rollback snapshot is ready`() {
        val state = BackupRestoreUiState.restorePreview(
            RestorePreview(false, emptyMap(), emptyList(), emptySet(), emptySet())
        )

        assertFalse(state.replaceEnabled)
        assertTrue(state.restoreRequestEnabled)
        assertTrue(state.primaryMessage.contains("开始恢复前会创建并校验"))
    }

    @Test
    fun `busy restore cannot leave page and uses wait message`() {
        val state = BackupRestoreUiState(
            step = BackupRestoreStep.RESTORING,
            busy = true,
            primaryMessage = "正在按旧版兼容方式导入…"
        )

        assertFalse(canLeaveBackupRestore(state))
        assertEquals("恢复进行中，请等待完成", backupRestoreLeaveMessage(state))
    }

    @Test
    fun `legacy archive stays on legacy route with incomplete warning`() {
        val state = BackupRestoreUiState.forInspection(
            BackupFormatInspection(BackupFormat.LEGACY_PORTABLE_V3, false, "不包含原始截图")
        )

        assertEquals(BackupRestoreStep.LEGACY_PORTABLE, state.step)
        assertTrue(state.primaryMessage.contains("旧版便携账本"))
        assertTrue(state.primaryMessage.contains("不包含原始截图"))
    }

    @Test
    fun `encrypted unverified archive asks for password without assuming full backup`() {
        val state = BackupRestoreUiState.forInspection(
            BackupFormatInspection(
                format = BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE,
                isCompleteBackup = false,
                warning = "加密归档，需密码验证格式",
                requiresPassword = true
            )
        )

        assertEquals(BackupRestoreStep.PASSWORD, state.step)
        assertTrue(state.primaryMessage.contains("需密码验证格式"))
        assertFalse(state.isConfirmedFullBackup)
    }

    @Test
    fun `plain text export warns about sensitive data`() {
        val state = BackupRestoreUiState.exportPreview(passwordProtected = false)

        assertTrue(state.primaryMessage.contains("明文"))
        assertTrue(state.primaryMessage.contains("支付截图"))
    }

    @Test
    fun `result lists permissions to regrant instead of claiming restored`() {
        val state = BackupRestoreUiState.result(
            permissions = setOf(RestorePermission.SCREENSHOT_MEDIA_ACCESS, RestorePermission.NOTIFICATION_ACCESS)
        )

        assertTrue(state.primaryMessage.contains("需重新授权"))
        assertTrue(state.permissionMessages.any { it.contains("相册或文件权限") })
        assertTrue(state.permissionMessages.any { it.contains("通知读取") })
    }

}
