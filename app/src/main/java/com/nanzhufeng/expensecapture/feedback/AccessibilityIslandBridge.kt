package com.nanzhufeng.expensecapture.feedback

import android.accessibilityservice.AccessibilityService
import java.util.Collections
import java.util.WeakHashMap

/** A connected, consented service supplies the system-supported status-bar touch layer. */
internal object AccessibilityIslandBridge {
    private var service: AccessibilityService? = null
    private var permitted: () -> Boolean = { false }
    private val windows = Collections.newSetFromMap(WeakHashMap<DynamicIslandWindow, Boolean>())

    fun connect(service: AccessibilityService, permitted: () -> Boolean) {
        if (this.service !== service) this.service?.let(::disconnect)
        this.service = service
        this.permitted = permitted
    }

    fun contextOrNull(): AccessibilityService? = service?.takeIf { permitted() }
    fun track(window: DynamicIslandWindow) { windows.add(window) }
    fun untrack(window: DynamicIslandWindow) { windows.remove(window) }

    fun dismissWindows(service: AccessibilityService) {
        if (this.service !== service) return
        windows.toList().forEach(DynamicIslandWindow::close)
        windows.clear()
    }

    fun disconnect(service: AccessibilityService) {
        if (this.service !== service) return
        dismissWindows(service)
        this.service = null
        permitted = { false }
    }
}
