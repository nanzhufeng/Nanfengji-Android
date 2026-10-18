package com.nanzhufeng.expensecapture.data.importexport

import java.util.concurrent.Executors
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class AsyncImageImportReviewDraftStoreTest {
    private fun session(n: Int) = ImageImportReviewDraftSession(
        ImportReport(changedCount = 0, parsedCount = n), ImageImportReviewDraft(), null)

    @Test fun persistenceRunsOffCallerAndSurvivesPageScopeCancellation() = runBlocking {
        val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "draft-worker") }.asCoroutineDispatcher()
        val processScope = CoroutineScope(SupervisorJob() + worker)
        val pageScope = CoroutineScope(Job())
        val threads = mutableListOf<String>()
        var saved: ImageImportReviewDraftSession? = null
        val delegate = object : ImageImportReviewDraftStore {
            override fun load(): ImageImportReviewDraftSession? { threads += Thread.currentThread().name; return saved }
            override fun save(session: ImageImportReviewDraftSession) { threads += Thread.currentThread().name; saved = session }
            override fun clear() { threads += Thread.currentThread().name; saved = null }
        }
        try {
            val store = AsyncImageImportReviewDraftStore(delegate, processScope, worker)
            val write = store.enqueueSave(session(3))
            pageScope.cancel()
            write.join()
            assertEquals(session(3), store.load())
            store.clear()
            assertNull(store.load())
            assertTrue("JSON storage ran on caller: $threads", threads.all { it.substringBefore(" @") == "draft-worker" })
        } finally { processScope.cancel(); worker.close() }
    }
    @Test fun queuedProjectionsConflateAndClearCannotResurrectOldDraft() = runBlocking {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val processScope = CoroutineScope(SupervisorJob() + worker)
        val started = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val writes = mutableListOf<Int>()
        var saved: ImageImportReviewDraftSession? = null
        val delegate = object : ImageImportReviewDraftStore {
            override fun load() = saved
            override fun save(session: ImageImportReviewDraftSession) {
                if (session.sourceReport.parsedCount == 1) {
                    started.countDown()
                    check(release.await(5, java.util.concurrent.TimeUnit.SECONDS))
                }
                writes += session.sourceReport.parsedCount
                saved = session
            }
            override fun clear() { saved = null }
        }
        try {
            val store = AsyncImageImportReviewDraftStore(delegate, processScope, worker)
            val first = store.enqueueSave(session(1))
            assertTrue(started.await(5, java.util.concurrent.TimeUnit.SECONDS))
            val second = store.enqueueSave(session(2))
            val third = store.enqueueSave(session(3))
            release.countDown()
            joinAll(first, second, third)
            assertEquals(listOf(1, 3), writes)
            assertEquals(session(3), store.load())
            val pending = store.enqueueSave(session(4))
            store.clear()
            pending.join()
            assertNull(store.load())
        } finally { release.countDown(); processScope.cancel(); worker.close() }
    }

    @Test fun writeFailureIsVisibleAndNextSuccessfulWriteRecovers() = runBlocking {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val processScope = CoroutineScope(SupervisorJob() + worker)
        var fail = true
        var saved: ImageImportReviewDraftSession? = null
        val delegate = object : ImageImportReviewDraftStore {
            override fun load() = saved
            override fun save(session: ImageImportReviewDraftSession) {
                if (fail) error("fixture disk failure")
                saved = session
            }
            override fun clear() { saved = null }
        }
        try {
            val store = AsyncImageImportReviewDraftStore(delegate, processScope, worker)
            store.enqueueSave(session(1)).join()
            assertNotNull(store.writeFailure.value)
            fail = false
            store.enqueueSave(session(2)).join()
            assertNull(store.writeFailure.value)
            assertEquals(session(2), store.load())
        } finally { processScope.cancel(); worker.close() }
    }

}
