package com.nanzhufeng.expensecapture.data.capture

import android.content.Intent
import android.view.Display
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class)
class CaptureShortcutActivityTest {
    private val owner = Any()
    private val probe get() = (RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication).shortcutProbe

    @After fun releaseOwner() { CaptureShortcutConnection.disconnect(owner) }

    @Test fun `system entry dispatches once and finishes without showing an activity window`() {
        probe.acceptAndEnable()
        val displays = mutableListOf<Int>()
        CaptureShortcutConnection.connect(owner) { displays.add(it); true }
        val activity = Robolectric.buildActivity(CaptureShortcutActivity::class.java).create().get()
        assertEquals("app=${activity.application.javaClass.simpleName} state=${probe.state.value} logs=" +
            org.robolectric.shadows.ShadowLog.getLogsForTag("NanfengOneShot"), listOf(Display.DEFAULT_DISPLAY), displays)
        assertTrue(activity.isFinishing)
        assertTrue(probe.state.value.enabled)
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    @Test fun `disabled user choice is never overridden by a still assigned system shortcut`() {
        probe.acceptAndEnable()
        probe.disable()
        var captures = 0
        CaptureShortcutConnection.connect(owner) { captures++; true }
        val activity = Robolectric.buildActivity(CaptureShortcutActivity::class.java).create().get()
        assertEquals(0, captures)
        assertFalse(probe.state.value.enabled)
        assertTrue(activity.isFinishing)
        assertEquals("一键采集未开启", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `missing consent prevents dispatch even when an entry exists`() {
        var captures = 0
        CaptureShortcutConnection.connect(owner) { captures++; true }
        Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
        assertEquals(0, captures)
        assertFalse(probe.state.value.consentAccepted)
    }

    @Test fun `unbound entry rejects immediately and never queues capture for later reconnection`() {
        probe.acceptAndEnable()
        CaptureShortcutConnection.disconnect(owner)
        val activity = Robolectric.buildActivity(CaptureShortcutActivity::class.java).create().get()
        assertTrue(activity.isFinishing)
        assertEquals("采集服务尚未就绪，请稍后再试", ShadowToast.getTextOfLatestToast())
        var captures = 0
        CaptureShortcutConnection.connect(owner) { captures++; true }
        assertEquals(0, captures)
    }

    @Test fun `old worker teardown cannot detach a newer connected worker`() {
        probe.acceptAndEnable()
        val old = Any()
        CaptureShortcutConnection.connect(old) { fail("stale worker"); false }
        var captures = 0
        CaptureShortcutConnection.connect(owner) { captures++; true }
        CaptureShortcutConnection.disconnect(old)
        Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
        assertEquals(1, captures)
        CaptureShortcutConnection.disconnect(owner)
        assertFalse(CaptureShortcutConnection.request(Display.DEFAULT_DISPLAY))
    }

    @Test fun `entry failure does not crash the process or change enablement`() {
        probe.acceptAndEnable()
        CaptureShortcutConnection.connect(owner) { throw IllegalStateException("temporary worker error") }
        val activity = Robolectric.buildActivity(CaptureShortcutActivity::class.java).create().get()
        assertTrue(activity.isFinishing)
        assertTrue(probe.state.value.enabled)
        assertEquals("采集服务尚未就绪，请稍后再试", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `real worker receives system entry again after unbind and reconnection`() {
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
        val service = lifecycle.get()
        try {
            service.onServiceConnected()
            Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
            assertEquals(1, probe.state.value.callbackCount)
            service.onUnbind(Intent())
            assertFalse(CaptureShortcutConnection.request(Display.DEFAULT_DISPLAY))
            service.onServiceConnected()
            Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
            assertEquals(1, probe.state.value.callbackCount)
            probe.disable()
            Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
            assertEquals(1, probe.state.value.callbackCount)
            assertFalse(probe.state.value.enabled)
        } finally { lifecycle.destroy() }
    }
}
