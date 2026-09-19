package com.nanzhufeng.expensecapture.ui.settings

import android.database.ContentObserver
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.platform.LocalLifecycleOwner

/** Both the settings entry and detail page read the same actual system configuration. */
@Composable
internal fun rememberCaptureShortcutBindings(): State<CaptureShortcutBindings> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = remember(context) { mutableStateOf(readCaptureShortcutBindings(context)) }
    DisposableEffect(context, lifecycle) {
        val observer = CaptureShortcutBindingsObserver(context, lifecycle) { state.value = it }
        onDispose { observer.close() }
    }
    return state
}

/** Re-read on return even when vendor Settings misses a ContentObserver notification. */
internal class CaptureShortcutBindingsObserver(
    private val context: Context,
    private val lifecycle: Lifecycle,
    private val onChanged: (CaptureShortcutBindings) -> Unit
) : DefaultLifecycleObserver {
    private var registered = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { if (registered) refresh() }
    }

    init { lifecycle.addObserver(this) }

    private fun refresh() { onChanged(readCaptureShortcutBindings(context)) }

    override fun onStart(owner: LifecycleOwner) {
        if (!registered) {
            listOf("accessibility_gesture_targets", "accessibility_shortcut_target_service",
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, Settings.Secure.ACCESSIBILITY_ENABLED).forEach {
                context.contentResolver.registerContentObserver(Settings.Secure.getUriFor(it), false, observer)
            }
            registered = true
        }
        refresh()
    }

    override fun onResume(owner: LifecycleOwner) { refresh() }

    override fun onStop(owner: LifecycleOwner) { unregister() }

    private fun unregister() {
        if (registered) context.contentResolver.unregisterContentObserver(observer)
        registered = false
    }

    fun close() {
        lifecycle.removeObserver(this)
        unregister()
    }
}
