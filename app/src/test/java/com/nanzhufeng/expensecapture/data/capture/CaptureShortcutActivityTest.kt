package com.nanzhufeng.expensecapture.data.capture

import android.content.Intent
import android.view.Display
import org.junit.Before
import android.provider.Settings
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

    @Before fun authorizeWorker() {
        val app = RuntimeEnvironment.getApplication()
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            CaptureComponents.service(app).flattenToString())
    }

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
        assertEquals("采集服务未连接，请在南枫记检查一键采集", ShadowToast.getTextOfLatestToast())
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
        assertEquals("采集服务未连接，请在南枫记检查一键采集", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `real worker receives system entry again after unbind and reconnection`() {
        probe.acceptAndEnable()
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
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
    @Test fun `revoked permission blocks even a stale connected callback and gives an actionable reason`() {
        probe.acceptAndEnable()
        var captures = 0
        CaptureShortcutConnection.connect(owner) { captures++; true }
        val app = RuntimeEnvironment.getApplication()
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
        Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
        assertEquals(0, captures)
        assertEquals("采集未授权，请在南枫记开启一键采集", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `explicit off disables dispatch before shutting down worker and never queues a capture`() {
        probe.acceptAndEnable()
        var stopped = 0
        var captures = 0
        CaptureShortcutConnection.connect(owner, stop = {
            assertFalse(probe.state.value.enabled)
            assertFalse(CaptureShortcutConnection.request(0))
            stopped++
        }) { captures++; true }
        disableCapture(probe)
        disableCapture(probe)
        assertEquals(1, stopped)
        assertFalse(CaptureShortcutConnection.request(0))
        Robolectric.buildActivity(CaptureShortcutActivity::class.java).create()
        assertEquals(0, captures)
        assertEquals("一键采集未开启", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `legacy shortcut binding survives but cannot impersonate worker authorization`() {
        val app = RuntimeEnvironment.getApplication()
        val legacy = CaptureComponents.shortcut(app).flattenToString()
        Settings.Secure.putString(app.contentResolver, "accessibility_gesture_targets", legacy)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, legacy)
        assertEquals(CaptureSystemAccess(true, false, false), readCaptureSystemAccess(app))
        authorizeWorker()
        assertEquals(CaptureSystemAccess(true, false, true), readCaptureSystemAccess(app))
        assertEquals(legacy, Settings.Secure.getString(app.contentResolver, "accessibility_gesture_targets"))
        val pm = app.packageManager
        assertEquals(CaptureShortcutActivity::class.java.name,
            pm.getActivityInfo(CaptureComponents.shortcut(app), 0).targetActivity)
        assertEquals(CaptureWorkerAccessibilityService::class.java.name,
            pm.getServiceInfo(CaptureComponents.service(app), 0).name)
        assertNotEquals(CaptureComponents.shortcut(app), CaptureComponents.service(app))
    }

}
