package com.nanzhufeng.expensecapture.ui.home

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class HeaderArtworkCacheTest {
    @Test fun firstDecodeRunsOffTheCompositionCaller() = runBlocking {
        val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "artwork-worker") }.asCoroutineDispatcher()
        try {
            val cache = HeaderArtworkCache<String>(16, { it.length }, worker)
            var thread = ""
            assertEquals("image", cache.load(1) { thread = Thread.currentThread().name; "image" })
            assertTrue("Bitmap decoded on caller: $thread", thread.startsWith("artwork-worker"))
        } finally { worker.close() }
    }

    @Test fun weightedLruKeepsArtworkIdentityAndEvictsOnlyUnreferencedCacheEntries() = runBlocking {
        val cache = HeaderArtworkCache<String>(6, { it.length })
        cache.load(1) { "one" }; cache.load(2) { "two" }
        assertEquals("one", cache.load(1) { error("hot artwork decoded again") })
        cache.load(3) { "tri" }
        assertNull(cache.cached(2)); assertEquals("one", cache.cached(1)); assertEquals("tri", cache.cached(3))
        assertEquals("large-value", cache.load(4) { "large-value" })
        assertNull(cache.cached(4))
    }

    @Test fun leavingOnePageDoesNotRepeatInFlightDecodeForTheNextPage() = runBlocking {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val started = CountDownLatch(1); val release = CountDownLatch(1)
        val cache = HeaderArtworkCache<String>(16, { it.length }, worker)
        var decodes = 0
        try {
            val oldPage = launch(Dispatchers.Default) {
                cache.load(1) { decodes++; started.countDown(); check(release.await(5, TimeUnit.SECONDS)); "image" }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            oldPage.cancel()
            val newPage = async(Dispatchers.Default) { cache.load(1) { decodes++; "duplicate" } }
            release.countDown()
            assertEquals("image", withTimeout(5000) { newPage.await() })
            oldPage.join(); assertEquals(1, decodes)
        } finally { release.countDown(); worker.close() }
    }

    @Test fun leavingAQueuedSkinCancelsItsUnneededDecode() = runBlocking {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val started = CountDownLatch(1); val release = CountDownLatch(1)
        val cache = HeaderArtworkCache<String>(16, { it.length }, worker)
        var hiddenDecodes = 0
        try {
            val visible = launch(Dispatchers.Default) {
                cache.load(1) { started.countDown(); check(release.await(5, TimeUnit.SECONDS)); "one" }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val abandoned = launch(start = CoroutineStart.UNDISPATCHED) {
                cache.load(2) { hiddenDecodes++; "two" }
            }
            abandoned.cancelAndJoin()
            release.countDown(); visible.join()
            assertEquals(0, hiddenDecodes); assertNull(cache.cached(2))
            assertEquals("tri", cache.load(3) { "tri" })
        } finally { release.countDown(); worker.close() }
    }

    @Test fun failedDecodeDoesNotPoisonTheResourceAndCanRetry() = runBlocking {
        val cache = HeaderArtworkCache<String>(16, { it.length })
        assertTrue(runCatching { cache.load(1) { error("fixture decode failure") } }.isFailure)
        assertNull(cache.cached(1)); assertEquals("image", cache.load(1) { "image" })
    }
}
