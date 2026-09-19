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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccessibilityWindowCaptureTest {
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
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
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
        val lifecycle = Robolectric.buildService(ScreenCaptureAccessibilityService::class.java).create()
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
