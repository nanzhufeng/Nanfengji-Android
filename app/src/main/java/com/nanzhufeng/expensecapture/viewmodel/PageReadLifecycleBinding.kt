package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Pause reads directly on lifecycle events, even while composition has no frames. */
internal class PageReadLifecycleBinding(
    private val lifecycle: Lifecycle,
    private val onStarted: (Boolean) -> Unit
) {
    private val observer = LifecycleEventObserver { _, _ -> publish() }
    init {
        lifecycle.addObserver(observer)
        publish()
    }
    private fun publish() = onStarted(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    fun close() {
        lifecycle.removeObserver(observer)
        onStarted(false)
    }
}
