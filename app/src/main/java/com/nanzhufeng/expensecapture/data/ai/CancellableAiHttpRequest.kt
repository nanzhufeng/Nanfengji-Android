package com.nanzhufeng.expensecapture.data.ai

import java.net.HttpURLConnection
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

// Only transport work can outlive the caller. Parsing, audit and ledger writes remain
// in the caller's structured coroutine and cannot run from a late network response.
private val aiTransportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val aiTransportSlots = Semaphore(3)

/** HttpURLConnection IO is blocking: coroutine cancellation alone cannot release it. */
internal suspend fun <T> cancellableAiHttpRequest(
    request: (register: (HttpURLConnection) -> Unit) -> T
): T = suspendCancellableCoroutine { continuation ->
    val connection = AtomicReference<HttpURLConnection?>(null)
    val worker = aiTransportScope.launch(start = CoroutineStart.LAZY) {
        try {
            aiTransportSlots.withPermit {
                ensureActive()
                val response = request { opened ->
                    connection.set(opened)
                    // Covers cancellation while the connection was being created.
                    ensureActive()
                }
                continuation.resume(response)
            }
        } catch (failure: Throwable) {
            continuation.resumeWithException(failure)
        }
    }
    continuation.invokeOnCancellation {
        worker.cancel()
        // disconnect() itself may block on a vendor implementation. Never run it on
        // the caller/main thread or make the cancelled caller wait for it.
        connection.get()?.let { opened ->
            aiTransportScope.launch { runCatching { opened.disconnect() } }
        }
    }
    worker.start()
}
