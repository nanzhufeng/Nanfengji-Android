package com.nanzhufeng.expensecapture.data.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface LedgerMutationLease { suspend fun close() }

/** 协作式写入硬门闸：恢复 lease 持有期间，任何新写入都不能进入临界区。 */
class LedgerMutationGate {
    private val mutex = Mutex()
    private var paused = false
    private var activeWrites = 0
    private val ownerDepths = mutableMapOf<Job, Int>()
    private var resumed = CompletableDeferred<Unit>().apply { complete(Unit) }
    private var idle = CompletableDeferred<Unit>().apply { complete(Unit) }

    suspend fun <T> withWritePermit(block: suspend () -> T): T {
        val owner = checkNotNull(currentCoroutineContext()[Job]) { "写入操作缺少协程 Job" }
        while (true) {
            val waitFor = mutex.withLock {
                val depth = ownerDepths[owner]
                if (depth != null) {
                    ownerDepths[owner] = depth + 1
                    null
                } else if (!paused) {
                    ownerDepths[owner] = 1
                    activeWrites++
                    if (activeWrites == 1) idle = CompletableDeferred()
                    null
                } else resumed
            }
            if (waitFor == null) break
            waitFor.await()
        }
        try { return block() } finally {
            mutex.withLock {
                val depth = checkNotNull(ownerDepths[owner]) { "写入 permit owner 丢失" }
                if (depth == 1) {
                    ownerDepths.remove(owner)
                    activeWrites--
                    if (activeWrites == 0) idle.complete(Unit)
                } else {
                    ownerDepths[owner] = depth - 1
                }
            }
        }
    }

    suspend fun pauseAndAwaitIdle(): LedgerMutationLease {
        val waitFor = mutex.withLock {
            check(!paused) { "恢复写入 lease 已持有" }
            paused = true
            resumed = CompletableDeferred()
            idle
        }
        waitFor.await()
        return object : LedgerMutationLease {
            private var closed = false
            override suspend fun close() {
                mutex.withLock {
                    if (closed) return
                    closed = true
                    paused = false
                    resumed.complete(Unit)
                }
            }
        }
    }
}
