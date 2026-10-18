package com.nanzhufeng.expensecapture.data.importexport

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Process-owned draft persistence; formal ledger mutations never pass through this cache. */
class AsyncImageImportReviewDraftStore(
    private val delegate: ImageImportReviewDraftStore,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val mutex = Mutex()
    private val revision = AtomicLong()
    private val mutableWriteFailure = MutableStateFlow<String?>(null)
    val writeFailure = mutableWriteFailure.asStateFlow()

    suspend fun load(): ImageImportReviewDraftSession? = mutex.withLock {
        withContext(dispatcher) { delegate.load() }
    }

    suspend fun save(session: ImageImportReviewDraftSession) {
        revision.incrementAndGet()
        mutex.withLock { withContext(dispatcher) { delegate.save(session) } }
        mutableWriteFailure.value = null
    }

    suspend fun clear() {
        revision.incrementAndGet()
        mutex.withLock { withContext(dispatcher) { delegate.clear() } }
        mutableWriteFailure.value = null
    }

    /** Queue in caller order before dispatch; conflate only replaceable draft projections. */
    fun enqueueSave(session: ImageImportReviewDraftSession): Job {
        val requestedRevision = revision.incrementAndGet()
        return scope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            mutex.withLock {
                if (requestedRevision != revision.get()) return@withLock
                try {
                    withContext(dispatcher) { delegate.save(session) }
                    mutableWriteFailure.value = null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableWriteFailure.value = "复核草稿未保存，请重试"
                }
            }
        }
    }
}
