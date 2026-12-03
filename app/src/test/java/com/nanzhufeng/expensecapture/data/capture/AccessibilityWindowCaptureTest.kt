package com.nanzhufeng.expensecapture.data.capture

import android.graphics.Rect
import android.graphics.Region
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import kotlinx.coroutines.runBlocking
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation
import org.robolectric.shadows.ShadowAccessibilityService
import android.accessibilityservice.AccessibilityService
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccessibilityWindowCaptureTest {
    @Test @Config(shadows = [SingleShotScreenshotShadow::class])
    fun `removing own feedback overlay may renumber layers without changing the target screen`() = runBlocking {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        SingleShotScreenshotShadow.calls = 0
        try {
            val service = lifecycle.get()
            val status = window(14, "example.system", Rect(0, 0, 1140, 50), false, 0,
                type = AccessibilityWindowInfo.TYPE_SYSTEM)
            val own = window(15, service.packageName, Rect(100, 0, 400, 150), false, 2,
                type = AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY)
            shadowOf(service).setWindowsOnDisplay(0, listOf(own, status))
            val adapter = AccessibilityWindowCapture(service)
            val request = assertThrows(MissingApplicationWindow::class.java) { adapter.target(0) }.request
            shadowOf(service).setWindowsOnDisplay(0, listOf(window(14, "example.system",
                Rect(0, 0, 1140, 50), false, 1, type = AccessibilityWindowInfo.TYPE_SYSTEM)))
            assertEquals("此页面受系统保护，无法采集", runCatching {
                adapter.captureCurrentScreen(request) { true }
            }.exceptionOrNull()?.message)
            assertEquals(1, SingleShotScreenshotShadow.calls)
        } finally { lifecycle.destroy() }
    }
    @Test @Config(shadows = [SingleShotScreenshotShadow::class])
    fun `one active shortcut calls display API once and protected screenshot failure remains a failure`() = runBlocking {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        SingleShotScreenshotShadow.calls = 0
        try {
            val service = lifecycle.get()
            shadowOf(service).setWindowsOnDisplay(0, emptyList())
            val adapter = AccessibilityWindowCapture(service)
            val request = assertThrows(MissingApplicationWindow::class.java) { adapter.target(0) }.request
            val error = runCatching { adapter.captureCurrentScreen(request) { true } }.exceptionOrNull()
            assertEquals("此页面受系统保护，无法采集", error?.message)
            assertEquals(1, SingleShotScreenshotShadow.calls)
            assertTrue(runCatching { adapter.captureCurrentScreen(request) { true } }.isFailure)
            assertEquals(1, SingleShotScreenshotShadow.calls)
        } finally { lifecycle.destroy() }
    }

    @Test @Config(shadows = [SingleShotScreenshotShadow::class])
    fun `navigation and lock after shortcut never call screenshot API`() = runBlocking {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        SingleShotScreenshotShadow.calls = 0
        try {
            val service = lifecycle.get()
            shadowOf(service).setWindowsOnDisplay(0, emptyList())
            val adapter = AccessibilityWindowCapture(service)
            val changed = assertThrows(MissingApplicationWindow::class.java) { adapter.target(0) }.request
            assertTrue(runCatching { adapter.captureCurrentScreen(changed) { false } }.isFailure)
            val locked = assertThrows(MissingApplicationWindow::class.java) { adapter.target(0) }.request
            val keyguard = service.getSystemService(android.app.KeyguardManager::class.java)
            shadowOf(keyguard).setKeyguardLocked(true)
            assertEquals("请先解锁手机", runCatching { adapter.captureCurrentScreen(locked) { true } }.exceptionOrNull()?.message)
            assertEquals(0, SingleShotScreenshotShadow.calls)
        } finally { lifecycle.destroy() }
    }
    @Test fun `missing application window offers single screen capture but keyboard never does`() {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        try {
            val service = lifecycle.get()
            val status = window(14, "example.system", Rect(0, 0, 1140, 50), false, 2,
                type = AccessibilityWindowInfo.TYPE_SYSTEM)
            shadowOf(service).setWindowsOnDisplay(0, listOf(status))
            assertThrows(MissingApplicationWindow::class.java) { AccessibilityWindowCapture(service).target(0) }
            val keyboard = window(15, "example.keyboard", Rect(0, 500, 1140, 1000), false, 3,
                type = AccessibilityWindowInfo.TYPE_INPUT_METHOD)
            shadowOf(service).setWindowsOnDisplay(0, listOf(status, keyboard))
            val error = assertThrows(IllegalStateException::class.java) { AccessibilityWindowCapture(service).target(0) }
            assertFalse(error is MissingApplicationWindow)
        } finally { lifecycle.destroy() }
    }

    @Test fun `screen request expires and cannot be replayed`() {
        val snapshot = ScreenCaptureSnapshot(0, 0, 1140, 2616, emptyList())
        val confirmation = SingleShotScreenRequest(snapshot, 1000)
        confirmation.consume(100)
        assertThrows(IllegalStateException::class.java) { confirmation.consume(101) }
        val expired = SingleShotScreenRequest(snapshot, 1000)
        assertThrows(IllegalStateException::class.java) { expired.consume(1001) }
    }
    // Geometry from the OPPO inner-screen rejection on 2026-09-19.
    // Package values are synthetic; the observed caption had a nonempty package.
    private val corners = listOf(Rect(0, 2392, 66, 2420), Rect(2182, 2392, 2248, 2420),
        Rect(0, 2420, 88, 2480), Rect(2160, 2420, 2248, 2480))

    private fun window(id: Int, pkg: String, bounds: Rect, active: Boolean, layer: Int,
        type: Int = AccessibilityWindowInfo.TYPE_APPLICATION, regions: List<Rect> = listOf(bounds)) =
        AccessibilityWindowInfo.obtain().also { window ->
            shadowOf(window).apply {
                setId(id); setType(type); setLayer(layer); setDisplayId(0)
                setActive(active); setFocused(active); setBoundsInScreen(bounds)
                setRoot(AccessibilityNodeInfo.obtain().apply { packageName = pkg })
            }
            val region = Region().apply { regions.forEach { op(it, Region.Op.UNION) } }
            ReflectionHelpers.callInstanceMethod<Void>(window, "setRegionInScreen",
                ClassParameter.from(Region::class.java, region))
        }

    @Test fun `actual window adapter selects order behind named bottom corner caption`() {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        try {
            val service = lifecycle.get()
            val app = window(12, "example.order", Rect(0, 0, 2248, 2480), true, 0)
            val caption = window(13, "example.decoration", Rect(0, 2392, 2248, 2480), false, 1,
                regions = corners)
            val status = window(14, "example.system", Rect(0, 0, 2248, 107), false, 2,
                type = AccessibilityWindowInfo.TYPE_SYSTEM)
            shadowOf(service).setWindowsOnDisplay(0, listOf(status, caption, app))
            assertEquals(12, AccessibilityWindowCapture(service).target(0).id)
        } finally { lifecycle.destroy() }
    }

    @Test fun `actual adapter still rejects keyboard full width strip and second application`() {
        val lifecycle = Robolectric.buildService(CaptureWorkerAccessibilityService::class.java).create()
        try {
            val service = lifecycle.get()
            val unsafe = listOf(
                window(13, "example.keyboard", Rect(0, 2392, 2248, 2480), false, 1,
                    type = AccessibilityWindowInfo.TYPE_INPUT_METHOD, regions = corners),
                window(13, "example.second", Rect(0, 2392, 2248, 2480), false, 1),
                window(13, "example.second", Rect(0, 0, 1124, 2480), false, 1)
            )
            unsafe.forEach { other ->
                val app = window(12, "example.order", Rect(0, 0, 2248, 2480), true, 0)
                shadowOf(service).setWindowsOnDisplay(0, listOf(other, app))
                assertThrows(IllegalStateException::class.java) { AccessibilityWindowCapture(service).target(0) }
            }
        } finally { lifecycle.destroy() }
    }
}

@Implements(AccessibilityService::class)
class SingleShotScreenshotShadow : ShadowAccessibilityService() {
    @Implementation
    override fun takeScreenshot(displayId: Int, executor: Executor, callback: AccessibilityService.TakeScreenshotCallback) {
        calls++
        callback.onFailure(AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW)
    }
    @Implementation
    fun takeScreenshotOfWindow(windowId: Int, executor: Executor, callback: AccessibilityService.TakeScreenshotCallback) {
        windowCalls++
        callback.onFailure(AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW)
    }
    companion object { var calls = 0; var windowCalls = 0 }
}
