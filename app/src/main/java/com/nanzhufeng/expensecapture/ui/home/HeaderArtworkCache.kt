package com.nanzhufeng.expensecapture.ui.home

import java.util.LinkedHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Bounded cache for bundled nodpi header artwork, shared by all pages and skin previews. */
internal class HeaderArtworkCache<V : Any>(
    private val maxBytes: Int,
    private val byteSize: (V) -> Int,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private data class Entry<V>(val value: V, val bytes: Int)
    private val entries = LinkedHashMap<Int, Entry<V>>(4, 0.75f, true)
    private val decodeGate = Mutex()
    private var bytes = 0

    init { require(maxBytes > 0) }

    fun cached(resourceId: Int): V? = synchronized(entries) { entries[resourceId]?.value }

    suspend fun load(resourceId: Int, decode: () -> V): V = decodeGate.withLock {
        cached(resourceId)?.let { return@withLock it }
        // A departing page cancels queued work, while a decode already in progress is
        // completed and cached for the next consumer of the same bundled resource.
        withContext(dispatcher + NonCancellable) {
            val value = decode()
            val size = byteSize(value).also { require(it >= 0) }
            if (size <= maxBytes) synchronized(entries) {
                while (bytes > maxBytes - size && entries.isNotEmpty()) {
                    val oldest = entries.entries.iterator()
                    bytes -= oldest.next().value.bytes
                    oldest.remove()
                }
                entries[resourceId] = Entry(value, size)
                bytes += size
            }
            value
        }
    }
}
