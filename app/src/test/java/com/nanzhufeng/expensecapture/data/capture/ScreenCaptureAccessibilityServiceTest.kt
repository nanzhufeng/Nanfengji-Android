package com.nanzhufeng.expensecapture.data.capture

import android.app.Application
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class ShortcutProbeTestApplication : Application(), ShortcutProbeOwner {
    override val shortcutProbe by lazy { createShortcutProbe(this) }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class)
class ScreenCaptureAccessibilityServiceTest {
    @Test fun `system callback is registered once after reconnect and removed on destroy`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
        val service = lifecycle.get()
        service.onServiceConnected()
        service.onServiceConnected()
        service.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
        assertTrue(probe.state.value.connected)
        assertEquals(0, probe.state.value.callbackCount)
        val controller = service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)
        shadowOf(controller).performAccessibilityButtonClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, probe.state.value.callbackCount)
        probe.disable()
        shadowOf(controller).performAccessibilityButtonClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, probe.state.value.callbackCount)
        lifecycle.destroy()
        assertFalse(probe.state.value.connected)
        shadowOf(controller).performAccessibilityButtonClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, probe.state.value.callbackCount)
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
        assertTrue(shadowOf(service).gesturesDispatched.isEmpty())
    }

    @Test fun `interrupt stops feedback but keeps the bound shortcut service usable`() {
        val probe = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
        val service = lifecycle.get()
        service.onServiceConnected()
        val controller = service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)
        service.onInterrupt()
        shadowOf(controller).performAccessibilityButtonClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, probe.state.value.callbackCount)
        assertTrue(probe.state.value.connected)
        service.onServiceConnected()
        shadowOf(controller).performAccessibilityButtonClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, probe.state.value.callbackCount)
        lifecycle.destroy()
    }

    @Test fun `status bar island requires consent and closes when service is disabled`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
        val service = lifecycle.get()
        service.onServiceConnected()
        assertNull(com.nanzhufeng.expensecapture.feedback.AccessibilityIslandBridge.contextOrNull())
        probe.acceptAndEnable()
        assertSame(service, com.nanzhufeng.expensecapture.feedback.AccessibilityIslandBridge.contextOrNull())
        val host = com.nanzhufeng.expensecapture.feedback.DynamicIslandWindow(app, motionEnabled = { false })
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false)
        assertTrue(host.show("review", com.nanzhufeng.expensecapture.feedback.IslandNotice(
            "人工核对", compactOnly = true, actions = listOf(com.nanzhufeng.expensecapture.feedback.IslandAction("人工核对") {}))))
        val manager = service.getSystemService(android.view.WindowManager::class.java)
        val views = org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowWindowManagerImpl>(manager).views
        val view = views.filterIsInstance<com.nanzhufeng.expensecapture.feedback.DynamicIslandView>().single()
        val params = view.layoutParams as android.view.WindowManager.LayoutParams
        assertEquals(android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, params.type)
        probe.disable()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(host.visibleNotice)
        assertNull(com.nanzhufeng.expensecapture.feedback.AccessibilityIslandBridge.contextOrNull())
        lifecycle.destroy()
        assertTrue(org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowWindowManagerImpl>(manager).views.none { it is com.nanzhufeng.expensecapture.feedback.DynamicIslandView })
    }

    @Test fun `persisted consent stays device local and process restart loses live evidence`() {
        val app = RuntimeEnvironment.getApplication()
        val first = createShortcutProbe(app)
        first.acceptAndEnable()
        val restored = createShortcutProbe(app)
        assertTrue(restored.state.value.enabled)
        assertFalse(restored.state.value.connected)
        assertEquals(0, restored.state.value.callbackCount)
        restored.disable()
        assertFalse(createShortcutProbe(app).state.value.enabled)
    }
}
