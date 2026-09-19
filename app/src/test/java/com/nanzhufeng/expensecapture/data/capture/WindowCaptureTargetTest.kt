package com.nanzhufeng.expensecapture.data.capture

import org.junit.Assert.*
import org.junit.Test

class WindowCaptureTargetTest {
    private fun window(id: Int = 12, pkg: String = "com.taobao.taobao", type: Int = 1,
        active: Boolean = true, focused: Boolean = true, display: Int = 0) =
        WindowCaptureTarget(id, display, pkg, type, active, focused, 2, 0, 70, 1140, 2510, 0)
    @Test fun `explicit gesture selects any active focused foreground app`() {
        listOf("com.taobao.taobao", "com.android.settings", "com.example.browser").forEach { packageName ->
            val target = window(pkg = packageName)
            assertEquals(target, WindowCaptureTargetPolicy.select(listOf(target), 0))
        }
        val own = window(pkg = "our.app")
        assertEquals(own, WindowCaptureTargetPolicy.select(listOf(own), 0))
    }
    @Test fun `rejects keyboard unfocused display mismatch and ambiguous multiwindow`() {
        val invalid = listOf(listOf(window(active = false)), listOf(window(focused = false)), listOf(window(display = 10)),
            listOf(window(), window(13, "com.tencent.mm")), listOf(window(), window(14, type = 2)))
        invalid.forEach { assertNull(WindowCaptureTargetPolicy.select(it, 0)) }
    }

    @Test fun `inner screen rootless bottom caption does not become a second app`() {
        val app = window().copy(layer = 0, left = 0, top = 0, right = 2248, bottom = 2480)
        // OPPO inner display's Embedded Caption, not a content window.
        val caption = window(13, "", active = false, focused = false)
            .copy(layer = 1, left = 0, top = 2392, right = 2248, bottom = 2480,
                regions = listOf(CaptureWindowRegion(0, 2392, 88, 2480), CaptureWindowRegion(2160, 2392, 2248, 2480)))
        assertEquals(app, WindowCaptureTargetPolicy.select(listOf(caption, app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(type = 2), app), 0))
        assertEquals(app, WindowCaptureTargetPolicy.select(listOf(caption.copy(packageName = "example.decor"), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(regions = emptyList()), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(regions =
            listOf(CaptureWindowRegion(0, 2392, 2248, 2480))), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(top = 1240), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(active = true), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(caption.copy(focused = true), app), 0))
        assertNull(WindowCaptureTargetPolicy.select(listOf(app.copy(packageName = "")), 0))
    }
}
