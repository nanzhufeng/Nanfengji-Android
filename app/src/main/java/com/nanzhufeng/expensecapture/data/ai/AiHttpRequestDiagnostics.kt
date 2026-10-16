package com.nanzhufeng.expensecapture.data.ai

/** Bounded process-local metadata only: no endpoint, key, image, prompt or response body. */
internal object AiHttpRequestDiagnostics {
    data class Snapshot(val id: Long, val provider: String, val phase: String,
        val startedAt: Long, val updatedAt: Long, val httpStatus: Int?, val model: String = "", val task: String = "", val responseBytes: Int = 0, val responseNonWhitespaceBytes: Int = 0, val failureCode: String = "", val phaseStartedNanos: Long = System.nanoTime(), val phaseDurationsMs: Map<String, Long> = emptyMap(), val cacheHitTokens: Long? = null, val cacheMissTokens: Long? = null, val reasoningTokens: Long? = null, val requestStartedNanos: Long = System.nanoTime(), val firstBodyAfterStartMs: Long? = null, val firstNonWhitespaceAfterStartMs: Long? = null, val lastBodyAfterStartMs: Long? = null, val blankOnlyBytesBeforePayload: Int = 0)
    private val recent = linkedMapOf<Long, Snapshot>()
    private var nextId = 0L
    @Synchronized fun begin(provider: String, model: String = "", task: String = ""): Long {
        val id = ++nextId
        val now = System.currentTimeMillis()
        recent[id] = Snapshot(id, provider, "QUEUED", now, now, null, model.take(128), task.take(40))
        while (recent.size > 12) recent.remove(recent.keys.first())
        return id
    }
    @Synchronized fun update(id: Long, phase: String, httpStatus: Int? = null, responseBytes: Int? = null, responseNonWhitespaceBytes: Int? = null, failureCode: String? = null) {
        val current = recent[id] ?: return
        // A late worker must never overwrite cancellation/completion.
        if (current.phase in setOf("COMPLETED", "FAILED", "CANCELLED")) return
        val nanos = System.nanoTime()
        val bodyProgress = responseBytes != null && responseBytes > current.responseBytes
        val elapsed = (nanos - current.requestStartedNanos) / 1_000_000
        val changed = current.phase != phase
        val durations = if (changed) current.phaseDurationsMs + (current.phase to
            ((current.phaseDurationsMs[current.phase] ?: 0L) + (nanos - current.phaseStartedNanos) / 1_000_000)) else current.phaseDurationsMs
        recent[id] = current.copy(phase = phase, updatedAt = System.currentTimeMillis(),
            phaseStartedNanos = if (changed) nanos else current.phaseStartedNanos, phaseDurationsMs = durations,
            firstBodyAfterStartMs = current.firstBodyAfterStartMs ?: elapsed.takeIf { bodyProgress },
            firstNonWhitespaceAfterStartMs = current.firstNonWhitespaceAfterStartMs ?: elapsed.takeIf { bodyProgress && (responseNonWhitespaceBytes ?: 0) > 0 },
            lastBodyAfterStartMs = if (bodyProgress) elapsed else current.lastBodyAfterStartMs,
            blankOnlyBytesBeforePayload = if (bodyProgress && responseNonWhitespaceBytes == 0 && current.firstNonWhitespaceAfterStartMs == null) responseBytes!! else current.blankOnlyBytesBeforePayload,
            httpStatus = httpStatus ?: current.httpStatus, responseBytes = responseBytes ?: current.responseBytes,
            responseNonWhitespaceBytes = responseNonWhitespaceBytes ?: current.responseNonWhitespaceBytes, failureCode = failureCode ?: current.failureCode)
    }
    @Synchronized fun usage(id: Long, cacheHit: Long?, cacheMiss: Long?, reasoning: Long?) {
        val current = recent[id]?.takeIf { it.phase == "COMPLETED" } ?: return
        recent[id] = current.copy(cacheHitTokens = cacheHit?.takeIf { it >= 0 },
            cacheMissTokens = cacheMiss?.takeIf { it >= 0 }, reasoningTokens = reasoning?.takeIf { it >= 0 })
    }
    @Synchronized fun snapshots(): List<Snapshot> = recent.values.toList().asReversed()
}
