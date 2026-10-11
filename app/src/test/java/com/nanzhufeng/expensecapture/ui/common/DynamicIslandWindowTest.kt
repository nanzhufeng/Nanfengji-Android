package com.nanzhufeng.expensecapture.ui.common

import android.app.Application
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import com.nanzhufeng.expensecapture.feedback.*
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DynamicIslandWindowTest {
    @Test fun expandedReceiptPausesTimeoutAndCollapsingRestartsIt() {
        val host = host()
        host.show("receipt", IslandNotice("已记账", "金额：CNY 28.50", IslandKind.SUCCESS, compactOnly = true, expandable = true))
        host.setExpanded(true)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        assertNotNull(host.visibleNotice)
        host.setExpanded(false)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2100))
        assertNull(host.visibleNotice)
    }
    private fun windowViews() = Shadow.extract<ShadowWindowManagerImpl>(RuntimeEnvironment.getApplication().getSystemService(WindowManager::class.java)).views

    private fun host(): DynamicIslandWindow {
        ShadowSettings.setCanDrawOverlays(true)
        return DynamicIslandWindow(RuntimeEnvironment.getApplication(), motionEnabled = { false })
    }

    @Test fun `old timeout and old owner cannot dismiss a newer message`() {
        val host = host()
        var oldDismissed = 0
        var newDismissed = 0
        host.show("old", IslandNotice("原提示"), 3000) { oldDismissed++ }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        host.show("new", IslandNotice("新提示", kind = IslandKind.SUCCESS), 3000) { newDismissed++ }
        host.dismiss("old", immediately = true)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2100))
        assertEquals("新提示", host.visibleNotice?.title)
        assertEquals(1, oldDismissed)
        assertEquals(0, newDismissed)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        assertNull(host.visibleNotice)
        assertEquals(1, newDismissed)
        host.close()
        assertEquals(1, newDismissed)
    }

    @Test fun `a new notice cancels a previous collapsing exit`() {
        ShadowSettings.setCanDrawOverlays(true)
        val host = DynamicIslandWindow(RuntimeEnvironment.getApplication(), motionEnabled = { true })
        host.show("old", IslandNotice("采集中", compactOnly = true), 0)
        host.dismiss("old")
        host.show("new", IslandNotice("录入成功", kind = IslandKind.SUCCESS, compactOnly = true), 0)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
        assertEquals("录入成功", host.visibleNotice?.title)
        host.close()
    }

    @Test fun `processing is stable until its factual terminal result arrives`() {
        val host = host()
        host.show("operation", IslandNotice("正在处理", kind = IslandKind.PROCESSING, progress = .4f))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        assertEquals(IslandKind.PROCESSING, host.visibleNotice?.kind)
        host.show("operation", IslandNotice("待核对", kind = IslandKind.REVIEW), 6000)
        assertEquals(IslandKind.REVIEW, host.visibleNotice?.kind)
        host.close()
    }

    @Test fun `compact review clears status icons without accessibility permission`() {
        val host = host()
        host.show("review", IslandNotice("待核对", kind = IslandKind.REVIEW, compactOnly = true,
            actions = listOf(IslandAction("人工核对") {})))
        val view = windowViews().filterIsInstance<DynamicIslandView>().single()
        val params = view.layoutParams as WindowManager.LayoutParams
        val geometry = com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry.measure(RuntimeEnvironment.getApplication())
        assertTrue(params.y >= geometry.statusBarHeight)
        assertEquals(0, params.x)
        host.close()
    }

    @Test fun `ordinary app overlay never draws its message under system status icons`() {
        val host = host()
        host.show("batch", IslandNotice("已修改 2 条分类"))
        val view = windowViews().filterIsInstance<DynamicIslandView>().single()
        val params = view.layoutParams as WindowManager.LayoutParams
        val geometry = com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry.measure(RuntimeEnvironment.getApplication())
        try {
            assertTrue("Ordinary overlay is below system icons, so its body must clear the status bar", params.y >= geometry.statusBarHeight)
        } finally { host.close() }
    }

    @Test fun `authorized accessibility host uses the system layer above status icons`() {
        val controller = org.robolectric.Robolectric.buildService(IslandTestService::class.java).create()
        val service = controller.get()
        AccessibilityIslandBridge.connect(service) { true }
        val host = host()
        try {
            assertTrue(host.show("batch", IslandNotice("已修改 2 条分类")))
            val view = windowViews().filterIsInstance<DynamicIslandView>().single()
            val params = view.layoutParams as WindowManager.LayoutParams
            val geometry = com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry.measure(service)
            assertEquals(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, params.type)
            assertTrue(params.y < geometry.statusBarHeight)
            assertEquals(geometry.centerOffsetX, params.x)
        } finally {
            host.close()
            AccessibilityIslandBridge.disconnect(service)
            controller.destroy()
        }
    }

    @Test fun `permission failure does not claim a visible message`() {
        val host = host()
        ShadowSettings.setCanDrawOverlays(false)
        assertFalse(host.show("request", IslandNotice("未挂载")))
        assertNull(host.visibleNotice)
    }

    @Test fun `fallback island clears the status bar and preserves outside touches`() {
        val host = host()
        host.show("notice", IslandNotice("已保存"))
        val view = windowViews().filterIsInstance<DynamicIslandView>().single()
        val compact = view.layoutParams as WindowManager.LayoutParams
        assertEquals(Gravity.TOP or Gravity.CENTER_HORIZONTAL, compact.gravity)
        val geometry = com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry.measure(RuntimeEnvironment.getApplication())
        assertTrue(compact.y >= geometry.statusBarHeight)
        assertEquals(0, compact.fitInsetsTypes)
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS, compact.layoutInDisplayCutoutMode)
        assertEquals(WindowManager.LayoutParams.WRAP_CONTENT, compact.width)
        assertTrue(compact.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue(compact.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        host.show("processing", IslandNotice("采集中", kind = IslandKind.PROCESSING, compactOnly = true))
        val passive = view.layoutParams as WindowManager.LayoutParams
        assertTrue(passive.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        host.show("review", IslandNotice("人工核对", compactOnly = true, actions = listOf(IslandAction("打开") {})))
        val interactive = view.layoutParams as WindowManager.LayoutParams
        assertEquals(0, interactive.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        assertTrue(interactive.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
        host.close()
        assertTrue(windowViews().none { it is DynamicIslandView })
    }
}

class IslandTestService : android.accessibilityservice.AccessibilityService() {
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
