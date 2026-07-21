package com.nanzhufeng.expensecapture.data.importexport

/**
 * 保证一次导出的成功/失败终态不会被主线程队列中迟到的旧进度覆盖。
 */
internal class ExportOperationUiGate {
    private var sequence = 0L
    private var activeOperationId = 0L

    @Synchronized
    fun begin(): Long {
        sequence += 1L
        activeOperationId = sequence
        return activeOperationId
    }

    @Synchronized
    fun acceptsProgress(operationId: Long): Boolean = activeOperationId == operationId

    @Synchronized
    fun complete(operationId: Long): Boolean {
        if (activeOperationId != operationId) return false
        activeOperationId = 0L
        return true
    }
}
