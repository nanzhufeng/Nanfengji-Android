package com.nanzhufeng.expensecapture.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileOperationUiStateTest {
    @Test
    fun runningProgressCannotBeDismissedAndExposesItsFraction() {
        val state = FileOperationUiState.running("正在导出", "写入中", 25, 100)

        assertFalse(state.dismissible)
        assertEquals(0.25f, state.fraction ?: -1f, 0.0001f)
    }

    @Test
    fun finalSuccessAndFailureRemainDismissible() {
        val success = FileOperationUiState.success("导出完成", "文件已写入")
        val failure = FileOperationUiState.failure("导出失败", "存储空间不足")

        assertTrue(success.dismissible)
        assertTrue(failure.dismissible)
        assertNull(success.fraction)
        assertNull(failure.fraction)
    }
}
