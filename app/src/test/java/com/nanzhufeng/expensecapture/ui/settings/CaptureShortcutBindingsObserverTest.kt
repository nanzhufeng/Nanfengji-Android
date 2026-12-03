package com.nanzhufeng.expensecapture.ui.settings

import android.app.Application
import android.content.ComponentName
import android.os.Looper
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.nanzhufeng.expensecapture.data.capture.CaptureWorkerAccessibilityService
import com.nanzhufeng.expensecapture.data.capture.CaptureComponents
import com.nanzhufeng.expensecapture.data.capture.ShortcutProbeState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CaptureShortcutBindingsObserverTest {
    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    @Test fun returnFromSettingsRereadsRealSwitchAndNormalReturnDoesNotInventFailure() {
        val context = RuntimeEnvironment.getApplication()
        val resolver = context.contentResolver
        val component = ComponentName(context, CaptureWorkerAccessibilityService::class.java)
        val owner = Owner()
        val snapshots = mutableListOf<CaptureShortcutBindings>()
        val observer = CaptureShortcutBindingsObserver(context, owner.lifecycle) { snapshots += it }
        val state = ShortcutProbeState(supported = true, consentAccepted = true, enabled = true, connected = true)
        fun resume() { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        fun leave() { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        fun label() = captureServiceButtonLabel(state, snapshots.last())
        try {
            resume()
            assertEquals("一键采集 · 待授权", label())
            leave()
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component.flattenToString())
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("一键采集 · 待授权", label()) // No subscription while backgrounded.
            resume()
            assertEquals("一键采集 · 待设置触发方式", label())
            leave()
            Settings.Secure.putString(resolver, "accessibility_gesture_targets", CaptureComponents.shortcut(context).flattenToString())
            resume()
            assertEquals("一键采集 · 已开启", label())
            Settings.Secure.putString(resolver, "accessibility_gesture_targets", "")
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("一键采集 · 待设置触发方式", label())
            Settings.Secure.putString(resolver, "accessibility_gesture_targets", CaptureComponents.shortcut(context).flattenToString())
            shadowOf(Looper.getMainLooper()).idle()
            repeat(3) { leave(); resume(); assertEquals("一键采集 · 已开启", label()) }
            leave()
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "other.app/.Service")
            resume()
            assertEquals("一键采集 · 待授权", label())
            observer.close()
            val afterClose = snapshots.toList()
            leave(); resume()
            resolver.notifyChange(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), null)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(afterClose, snapshots)
        } finally { observer.close(); owner.lifecycle.currentState = Lifecycle.State.DESTROYED }
    }

    @Test fun foregroundSystemChangesRefreshTheSameSwitchState() {
        val context = RuntimeEnvironment.getApplication()
        val resolver = context.contentResolver
        val owner = Owner()
        var current: CaptureShortcutBindings? = null
        val observer = CaptureShortcutBindingsObserver(context, owner.lifecycle) { current = it }
        try {
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                ComponentName(context, CaptureWorkerAccessibilityService::class.java).flattenToString())
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            resolver.notifyChange(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), null)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(true, current?.serviceEnabled)
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
            resolver.notifyChange(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), null)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(false, current?.serviceEnabled)
        } finally { observer.close(); owner.lifecycle.currentState = Lifecycle.State.DESTROYED }
    }
}
