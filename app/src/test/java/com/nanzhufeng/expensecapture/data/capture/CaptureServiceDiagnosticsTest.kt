package com.nanzhufeng.expensecapture.data.capture

import android.app.Application
import android.content.ComponentName
import android.os.Looper
import android.provider.Settings
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CaptureServiceDiagnosticsTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val component get() = ComponentName(app, ScreenCaptureAccessibilityService::class.java).flattenToString()

    @Test fun `system revocation survives recorder recreation without changing permission or user choice`() {
        val probe = createShortcutProbe(app)
        probe.acceptAndEnable()
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component)
        val recorder = CaptureServiceDiagnostics(app)
        try {
            recorder.start()
            recorder.record(CaptureServiceEvent.SERVICE_CONNECTED)
            Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
            shadowOf(Looper.getMainLooper()).idle()
            recorder.record(CaptureServiceEvent.SERVICE_UNBOUND)
            val rows = CaptureServiceDiagnostics(app).snapshots()
            assertTrue("authorization loss must remain available after reconnect or process recreation",
                rows.any { it.event == CaptureServiceEvent.SYSTEM_CHANGED && it.authorized == false })
            assertEquals(CaptureServiceEvent.SERVICE_UNBOUND, rows.last().event)
            assertEquals("", Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES))
            assertTrue(createShortcutProbe(app).state.value.enabled)
            // commit() waits for prior asynchronous apply() writes; inspect the persisted XML.
            app.getSharedPreferences("capture_service_diagnostics", 0).edit().putBoolean("flush", true).commit()
            val xml = java.io.File(app.applicationInfo.dataDir, "shared_prefs/capture_service_diagnostics.xml").readText()
            assertTrue(xml.contains("SYSTEM_CHANGED"))
            assertTrue(xml.contains("SERVICE_UNBOUND"))
        } finally { recorder.close() }
    }

    @Test fun `history is bounded and close removes the system observer`() {
        val recorder = CaptureServiceDiagnostics(app)
        recorder.start()
        repeat(90) { recorder.record(CaptureServiceEvent.SHORTCUT_RECEIVED) }
        assertEquals(64, recorder.snapshots().size)
        recorder.close()
        val before = recorder.snapshots()
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before, recorder.snapshots())
    }

    @Test fun `enabled service and gesture binding are independent facts`() {
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component)
        Settings.Secure.putString(app.contentResolver, "accessibility_gesture_targets", "")
        val recorder = CaptureServiceDiagnostics(app)
        recorder.record(CaptureServiceEvent.SERVICE_CONNECTED)
        val row = recorder.snapshots().last()
        assertEquals(true, row.authorized)
        assertEquals(false, row.gestureAssigned)
        assertEquals(true, row.serviceConnected)
        assertFalse(row.userEnabled)
    }

    @Test fun `start is idempotent and unrelated settings churn does not evict useful history`() {
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component)
        val recorder = CaptureServiceDiagnostics(app)
        try {
            recorder.start()
            recorder.start()
            assertEquals(1, recorder.snapshots().size)
            Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                "$component:other.example/.OtherService")
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, recorder.snapshots().size)
        } finally { recorder.close() }
    }

    @Test fun `feedback interruption and controller recovery do not claim permission loss`() {
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component)
        val recorder = CaptureServiceDiagnostics(app)
        recorder.record(CaptureServiceEvent.SERVICE_CONNECTED)
        recorder.record(CaptureServiceEvent.FEEDBACK_INTERRUPTED)
        recorder.record(CaptureServiceEvent.CONTROLLER_FAILED)
        recorder.record(CaptureServiceEvent.CONTROLLER_RECOVERED)
        assertTrue(recorder.snapshots().all { it.authorized == true && it.serviceConnected })
    }

    @Test fun `corrupt diagnostic cache cannot crash callbacks and is replaced with valid metadata`() {
        app.getSharedPreferences("capture_service_diagnostics", 0).edit().putString("recent", "broken").commit()
        val recorder = CaptureServiceDiagnostics(app)
        recorder.record(CaptureServiceEvent.SERVICE_UNBOUND)
        assertEquals(listOf(CaptureServiceEvent.SERVICE_UNBOUND), recorder.snapshots().map { it.event })
    }
}
