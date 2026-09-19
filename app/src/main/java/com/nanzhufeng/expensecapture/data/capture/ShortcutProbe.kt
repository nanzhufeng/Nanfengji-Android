package com.nanzhufeng.expensecapture.data.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface ShortcutProbeOwner {
    val shortcutProbe: ShortcutProbe
}

data class ShortcutProbeDisplay(
    val id: Int,
    val width: Int,
    val height: Int,
    val rotation: Int,
    val state: Int,
    val shortcutAvailable: Boolean
)

data class ShortcutProbeState(
    val supported: Boolean,
    val consentAccepted: Boolean = false,
    val enabled: Boolean = false,
    val connected: Boolean = false,
    val displays: List<ShortcutProbeDisplay> = emptyList(),
    val callbackCount: Int = 0,
    val lastDisplayId: Int? = null,
    val lastCallbackAt: Long? = null,
    val connectionIssue: Boolean = false,
    val captureBusy: Boolean = false,
    val lastCaptureMessage: String? = null,
    val captureAcceptedCount: Int = 0,
    val capturedWindowCount: Int = 0
)

/** P0 owns consent and callback diagnostics only. It has no image or ledger dependency. */
class ShortcutProbe(
    supported: Boolean,
    consentAccepted: Boolean = false,
    enabled: Boolean = false,
    private val saveChoice: (consent: Boolean, enabled: Boolean) -> Unit = { _, _ -> }
) {
    private val mutableState = MutableStateFlow(ShortcutProbeState(
        supported = supported,
        consentAccepted = consentAccepted,
        enabled = supported && consentAccepted && enabled
    ))
    val state: StateFlow<ShortcutProbeState> = mutableState.asStateFlow()
    private var generation = 0L

    @Synchronized fun acceptAndEnable() {
        if (!state.value.supported) return
        saveChoice(true, true)
        mutableState.value = state.value.copy(consentAccepted = true, enabled = true,
            callbackCount = 0, lastDisplayId = null, lastCallbackAt = null)
    }

    @Synchronized fun disable() {
        saveChoice(state.value.consentAccepted, false)
        mutableState.value = state.value.copy(enabled = false)
    }

    @Synchronized fun connect(displays: List<ShortcutProbeDisplay>): Long {
        generation++
        mutableState.value = state.value.copy(connected = state.value.supported,
            displays = if (state.value.supported) displays else emptyList(),
            callbackCount = 0, lastDisplayId = null, lastCallbackAt = null,
            connectionIssue = false)
        return generation
    }

    @Synchronized fun disconnect(issue: Boolean = false) {
        generation++
        mutableState.value = state.value.copy(connected = false, displays = emptyList(),
            connectionIssue = issue)
    }

    @Synchronized fun availability(token: Long, displayId: Int, available: Boolean) {
        if (token != generation || !state.value.connected) return
        mutableState.value = state.value.copy(displays = state.value.displays.map {
            if (it.id == displayId) it.copy(shortcutAvailable = available) else it
        })
    }

    /** Every actual system callback is counted. P0 must not hide duplicates with debounce. */
    @Synchronized fun onShortcut(token: Long, displayId: Int, time: Long): Boolean {
        val current = state.value
        if (token != generation || !current.connected || !current.supported ||
            !current.consentAccepted || !current.enabled || current.displays.none { it.id == displayId }) return false
        mutableState.value = current.copy(callbackCount = current.callbackCount + 1,
            lastDisplayId = displayId, lastCallbackAt = time)
        return true
    }

    @Synchronized fun captureStatus(busy: Boolean, message: String) {
        mutableState.value = state.value.copy(captureBusy = busy, lastCaptureMessage = message)
    }

    @Synchronized fun captureAccepted() {
        mutableState.value = state.value.copy(captureAcceptedCount = state.value.captureAcceptedCount + 1)
    }

    @Synchronized fun windowCaptured() {
        mutableState.value = state.value.copy(capturedWindowCount = state.value.capturedWindowCount + 1)
    }

    @Synchronized fun resetCounters() {
        mutableState.value = state.value.copy(callbackCount = 0, lastDisplayId = null, lastCallbackAt = null)
    }
}
