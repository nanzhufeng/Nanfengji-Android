package com.nanzhufeng.expensecapture.data.capture

/** Admission only. Receives no coordinates and never owns or injects touchscreen input. */
internal class ObservedCaptureGate<T>(
    private val now: () -> Long,
    private val target: () -> T?,
    private val capture: (T) -> Boolean,
) {
    private data class Pending<T>(val id: String, val at: Long, val target: T)
    private var pending: Pending<T>? = null
    private val usedIds = linkedSetOf<String>()
    var lastDecision = "idle"
        private set
    private fun reject(reason: String): Boolean { lastDecision = reason; return false }

    fun begin(id: String, at: Long): Boolean {
        if (!id.matches(Regex("[0-9a-f-]{36}")) || id in usedIds) return reject("duplicate_or_invalid_id")
        if (now() - at !in 0..1000) return reject("begin_time_invalid")
        if (pending?.let { now() - it.at <= 2500 } == true) return reject("already_pending")
        pending = null
        val pinned = target() ?: return reject("no_safe_target")
        usedIds.add(id)
        if (usedIds.size > 64) usedIds.remove(usedIds.first())
        pending = Pending(id, at, pinned)
        lastDecision = "armed"
        return true
    }

    fun complete(id: String, at: Long): Boolean {
        val request = pending?.takeIf { it.id == id } ?: return reject("no_matching_begin")
        pending = null // Consume before calling code that may synchronously re-enter.
        if (at - request.at !in 0..1500 || now() - at !in 0..1000 || now() - request.at > 2500) return reject("complete_time_invalid")
        if (target() != request.target) return reject("target_changed")
        val accepted = capture(request.target)
        lastDecision = if (accepted) "accepted" else "capture_busy_or_disabled"
        return accepted
    }

    fun cancel(id: String) { if (pending?.id == id) pending = null }
}

/** In-process seam only; the release manifest exposes no shell activation endpoint. */
internal object ObservedCaptureConnection {
    private var owner: Any? = null
    var gate: ObservedCaptureGate<WindowCaptureTarget>? = null
        private set
    fun connect(owner: Any, gate: ObservedCaptureGate<WindowCaptureTarget>) {
        this.owner = owner
        this.gate = gate
    }
    fun disconnect(owner: Any) {
        if (this.owner === owner) { this.owner = null; gate = null }
    }
}
