package com.nanzhufeng.expensecapture.data.screenshot

import java.util.concurrent.atomic.AtomicInteger

/**
 * 合并同一轮 MediaStore 变化引发的重叠 Job。
 *
 * external 与 external_primary 可能同时唤醒同一个 JobService；只能由一个 Job 扫描，
 * 其余唤醒直接结束。当前扫描会按水位补齐所有新截图，因此不会因合并而漏图。
 */
internal class ScreenshotContentJobRunGate {
    private val active = AtomicInteger(NO_ACTIVE_JOB)

    val activeJobId: Int?
        get() = active.get().takeUnless { it == NO_ACTIVE_JOB }

    fun tryAcquire(jobId: Int): Boolean = active.compareAndSet(NO_ACTIVE_JOB, jobId)

    fun release(jobId: Int): Boolean = active.compareAndSet(jobId, NO_ACTIVE_JOB)

    private companion object {
        const val NO_ACTIVE_JOB = -1
    }
}

/** 进程内唯一运行门；调度器用 activeJobId 避免替换正在执行的 Job。 */
internal object ScreenshotContentJobRuntime {
    private val gate = ScreenshotContentJobRunGate()

    val activeJobId: Int?
        get() = gate.activeJobId

    fun tryAcquire(jobId: Int): Boolean = gate.tryAcquire(jobId)

    fun release(jobId: Int): Boolean = gate.release(jobId)
}
