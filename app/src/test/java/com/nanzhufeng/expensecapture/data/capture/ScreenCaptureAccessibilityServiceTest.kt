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
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.time.Duration

@Implements(android.accessibilityservice.AccessibilityButtonController::class)
class TransientShortcutControllerShadow : org.robolectric.shadows.ShadowAccessibilityButtonController() {
    companion object { var failuresRemaining = 0 }

    @Implementation
    protected fun isAccessibilityButtonAvailable(): Boolean {
        if (failuresRemaining > 0) {
            failuresRemaining--
            throw IllegalStateException("transient display controller unavailable")
        }
        return true
    }
}

class ShortcutProbeTestApplication : Application(), ShortcutProbeOwner {
    override val shortcutProbe by lazy { createShortcutProbe(this) }
}

class DirectScreenCaptureTestApplication : Application(), ShortcutProbeOwner, OneShotCaptureOwner {
    override val shortcutProbe by lazy { createShortcutProbe(this) }
    override val oneShotCaptureProcessor: OneShotCaptureProcessor
        get() = error("Protected screenshot must not reach recognition")
    override fun presentOneShotReview(taskKey: String, issue: String?) = error("No evidence captured")
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class)
class CaptureWorkerAccessibilityServiceTest {
    @org.junit.Before fun authorizeWorker() {
        val app = RuntimeEnvironment.getApplication()
        android.provider.Settings.Secure.putInt(app.contentResolver, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            CaptureComponents.service(app).flattenToString())
    }

    @Test fun `system revocation rejects callbacks before asynchronous unbind`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeOwner
        app.shortcutProbe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        try {
            lifecycle.get().onServiceConnected()
            android.provider.Settings.Secure.putString(RuntimeEnvironment.getApplication().contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
            assertFalse(CaptureShortcutConnection.request(0))
            assertEquals(0, app.shortcutProbe.state.value.callbackCount)
        } finally { lifecycle.destroy() }
    }

    @Test
    @Config(application = DirectScreenCaptureTestApplication::class, shadows = [SingleShotScreenshotShadow::class])
    fun `shortcut return event on same window is allowed but actual window replacement is rejected`() {
        val probe = (RuntimeEnvironment.getApplication() as DirectScreenCaptureTestApplication).shortcutProbe
        fun window(id: Int) = android.view.accessibility.AccessibilityWindowInfo.obtain().also {
            shadowOf(it).apply {
                setId(id); setType(android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)
                setLayer(0); setDisplayId(0); setActive(true); setFocused(true)
                setBoundsInScreen(android.graphics.Rect(0, 0, 1140, 2616))
                setRoot(android.view.accessibility.AccessibilityNodeInfo.obtain().apply { packageName = "example.order" })
            }
        }
        for (replaced in listOf(false, true)) {
            probe.acceptAndEnable()
            val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
            SingleShotScreenshotShadow.windowCalls = 0
            SingleShotScreenshotShadow.calls = 0
            try {
                val service = lifecycle.get()
                shadowOf(service).setWindowsOnDisplay(0, listOf(window(7401)))
                service.onServiceConnected()
                assertTrue(CaptureShortcutConnection.request(0))
                if (replaced) shadowOf(service).setWindowsOnDisplay(0, listOf(window(7402)))
                // NoDisplay shortcut finishes; the same source Activity resumes and emits a state event.
                service.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
                    packageName = "example.order"
                })
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
                assertEquals("Only an actual target replacement should block capture", if (replaced) 0 else 1,
                    SingleShotScreenshotShadow.windowCalls)
                assertEquals("Known windows must never use screen fallback", 0, SingleShotScreenshotShadow.calls)
                assertEquals(if (replaced) "页面已变化，请重试" else "此页面受系统保护，无法采集", probe.state.value.lastCaptureMessage)
            } finally { lifecycle.destroy() }
        }
    }

    @Test
    @Config(application = DirectScreenCaptureTestApplication::class, shadows = [SingleShotScreenshotShadow::class])
    fun `explicit system shortcut captures missing-window screen without a second tap and never captures from background events`() {
        val probe = (RuntimeEnvironment.getApplication() as DirectScreenCaptureTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        SingleShotScreenshotShadow.calls = 0
        try {
            val service = lifecycle.get()
            shadowOf(service).setWindowsOnDisplay(0, emptyList())
            service.onServiceConnected()
            service.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOWS_CHANGED))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            assertEquals(0, SingleShotScreenshotShadow.calls)
            assertTrue(CaptureShortcutConnection.request(Display.DEFAULT_DISPLAY))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            assertEquals("One gesture must request exactly one screenshot without another confirmation", 1, SingleShotScreenshotShadow.calls)
            assertEquals("此页面受系统保护，无法采集", probe.state.value.lastCaptureMessage)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(35))
            assertEquals("No delayed or automatic retry", 1, SingleShotScreenshotShadow.calls)
            assertTrue(CaptureShortcutConnection.request(Display.DEFAULT_DISPLAY))
            probe.disable()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            assertEquals("Disabling before pixels arrive cancels the request", 1, SingleShotScreenshotShadow.calls)
            assertFalse(CaptureShortcutConnection.request(Display.DEFAULT_DISPLAY))
        } finally { lifecycle.destroy() }
    }

    @Test
    @Config(shadows = [TransientShortcutControllerShadow::class])
    fun `transient controller failure recovers shortcuts without toggling user choice`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        try {
            TransientShortcutControllerShadow.failuresRemaining = 1
            service.onServiceConnected()
            assertFalse(probe.state.value.connected)
            assertTrue(probe.state.value.enabled)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertTrue("shortcut listener must recover after the controller becomes available", probe.state.value.connected)
            val controller = service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)
            shadowOf(controller).performAccessibilityButtonClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, probe.state.value.callbackCount)
            assertTrue(createShortcutProbe(app).state.value.enabled)
        } finally {
            TransientShortcutControllerShadow.failuresRemaining = 0
            lifecycle.destroy()
        }
    }

    @Test
    @Config(shadows = [TransientShortcutControllerShadow::class])
    fun `controller recovery stops while explicitly disabled and resumes after enabling`() {
        val probe = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        try {
            TransientShortcutControllerShadow.failuresRemaining = 1
            service.onServiceConnected()
            probe.disable()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertFalse(probe.state.value.connected)
            assertFalse(probe.state.value.enabled)
            probe.acceptAndEnable()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertTrue(probe.state.value.connected)
        } finally {
            TransientShortcutControllerShadow.failuresRemaining = 0
            lifecycle.destroy()
        }
    }

    @Test
    @Config(shadows = [TransientShortcutControllerShadow::class])
    fun `destroy cancels pending controller recovery`() {
        val probe = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        TransientShortcutControllerShadow.failuresRemaining = 1
        try {
            lifecycle.get().onServiceConnected()
            lifecycle.destroy()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
            assertFalse(probe.state.value.connected)
            assertTrue(probe.state.value.enabled)
        } finally { TransientShortcutControllerShadow.failuresRemaining = 0 }
    }

    @Test
    @Config(shadows = [TransientShortcutControllerShadow::class])
    fun `persistent controller failure has bounded retries and later window activity recovers`() {
        val probe = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        try {
            TransientShortcutControllerShadow.failuresRemaining = 100
            service.onServiceConnected()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
            assertFalse(probe.state.value.connected)
            val remaining = TransientShortcutControllerShadow.failuresRemaining
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
            assertEquals("no continuous background retry loop", remaining, TransientShortcutControllerShadow.failuresRemaining)
            TransientShortcutControllerShadow.failuresRemaining = 0
            service.onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOWS_CHANGED))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            assertTrue(probe.state.value.connected)
            shadowOf(service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)).performAccessibilityButtonClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, probe.state.value.callbackCount)
        } finally {
            TransientShortcutControllerShadow.failuresRemaining = 0
            lifecycle.destroy()
        }
    }

    @Test fun `display changes keep exactly one usable shortcut callback`() {
        val probe = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        try {
            service.onServiceConnected()
            listOf("w1140dp-h2616dp", "w2248dp-h2480dp", "w1140dp-h2616dp").forEach { size ->
                org.robolectric.shadows.ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, size)
                shadowOf(Looper.getMainLooper()).idle()
                shadowOf(service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)).performAccessibilityButtonClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(probe.state.value.connected)
                assertEquals(1, probe.state.value.callbackCount)
                assertTrue(probe.state.value.enabled)
            }
        } finally { lifecycle.destroy() }
    }

    @Test fun `system callback is registered once after reconnect and removed on destroy`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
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
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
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
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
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
    @Test fun `failure interrupt unbind and restart preserve the enabled user choice`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        service.onServiceConnected()
        try {
            listOf("模型识别超时", "模型识别失败", "采集已取消").forEach { message ->
                probe.captureStatus(false, message)
                service.onInterrupt()
                assertTrue(probe.state.value.enabled)
                assertTrue(createShortcutProbe(app).state.value.enabled)
            }
            service.onUnbind(android.content.Intent())
            assertFalse(probe.state.value.connected)
            assertTrue(probe.state.value.enabled)
            assertTrue(createShortcutProbe(app).state.value.enabled)
            service.onServiceConnected()
            assertTrue(probe.state.value.connected)
            assertTrue(probe.state.value.enabled)
        } finally { lifecycle.destroy() }
        assertTrue(createShortcutProbe(app).state.value.enabled)
    }

    @Test fun `reconnection cannot undo an explicit user disable`() {
        val app = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
        val probe = app.shortcutProbe
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        val service = lifecycle.get()
        service.onServiceConnected()
        try {
            probe.disable()
            service.onInterrupt()
            service.onUnbind(android.content.Intent())
            service.onServiceConnected()
            assertFalse(probe.state.value.enabled)
            assertFalse(createShortcutProbe(app).state.value.enabled)
            shadowOf(service.getAccessibilityButtonController(Display.DEFAULT_DISPLAY)).performAccessibilityButtonClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, probe.state.value.callbackCount)
        } finally { lifecycle.destroy() }
        assertFalse(createShortcutProbe(app).state.value.enabled)
    }

}
