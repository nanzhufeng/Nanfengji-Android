package com.nanzhufeng.expensecapture.data.backup

/**
 * 将恢复窗口涉及的运行时停止操作作为一个小事务处理。
 * 任意一步失败时，已经尝试停止的组件会立即补偿启动，最后始终释放账本写入闸门。
 */
class CompensatingRestoreRuntimeController(
    private val acquireGateLease: suspend () -> LedgerMutationLease,
    private val stopScreenshotCapture: suspend () -> Unit,
    private val cancelSubscriptions: suspend () -> Unit,
    private val resumeSubscriptions: suspend () -> Unit,
    private val startScreenshotCapture: suspend () -> Unit
) : RestoreRuntimeController {
    override suspend fun pauseWrites(): LedgerMutationLease {
        val gateLease = acquireGateLease()
        var screenshotStopAttempted = false
        var subscriptionCancellationAttempted = false
        try {
            screenshotStopAttempted = true
            stopScreenshotCapture()
            subscriptionCancellationAttempted = true
            cancelSubscriptions()
        } catch (failure: Throwable) {
            compensate(
                subscriptionCancellationAttempted,
                screenshotStopAttempted,
                gateLease,
                failure
            )
            throw failure
        }
        return RuntimeLease(
            gateLease = gateLease,
            resumeSubscriptions = resumeSubscriptions,
            startScreenshotCapture = startScreenshotCapture
        )
    }

    private suspend fun compensate(
        subscriptionsMayNeedResume: Boolean,
        screenshotMayNeedStart: Boolean,
        gateLease: LedgerMutationLease,
        primaryFailure: Throwable
    ) {
        if (subscriptionsMayNeedResume) captureFailure(primaryFailure) { resumeSubscriptions() }
        if (screenshotMayNeedStart) captureFailure(primaryFailure) { startScreenshotCapture() }
        captureFailure(primaryFailure) { gateLease.close() }
    }

    private suspend fun captureFailure(primaryFailure: Throwable, block: suspend () -> Unit) {
        try {
            block()
        } catch (compensationFailure: Throwable) {
            primaryFailure.addSuppressed(compensationFailure)
        }
    }

    private class RuntimeLease(
        private val gateLease: LedgerMutationLease,
        private val resumeSubscriptions: suspend () -> Unit,
        private val startScreenshotCapture: suspend () -> Unit
    ) : LedgerMutationLease {
        private var closed = false

        override suspend fun close() {
            if (closed) return
            closed = true
            var firstFailure: Throwable? = null
            collectFailure { resumeSubscriptions() }.also { firstFailure = it ?: firstFailure }
            collectFailure { startScreenshotCapture() }.also { failure ->
                if (failure != null && firstFailure != null) firstFailure!!.addSuppressed(failure)
                else if (failure != null) firstFailure = failure
            }
            collectFailure { gateLease.close() }.also { failure ->
                if (failure != null && firstFailure != null) firstFailure!!.addSuppressed(failure)
                else if (failure != null) firstFailure = failure
            }
            firstFailure?.let { throw it }
        }

        private suspend fun collectFailure(block: suspend () -> Unit): Throwable? = try {
            block()
            null
        } catch (failure: Throwable) {
            failure
        }
    }
}
