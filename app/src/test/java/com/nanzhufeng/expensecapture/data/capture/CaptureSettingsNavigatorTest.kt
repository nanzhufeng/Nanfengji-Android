package com.nanzhufeng.expensecapture.data.capture

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.graphics.Rect
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class NavigationTestService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CaptureSettingsNavigatorTest {
    private fun node(text: String = "", title: Boolean = false, clickable: Boolean = false,
                     checkable: Boolean = false, pkg: String = "com.android.settings") = AccessibilityNodeInfo.obtain().apply {
        this.text = text
        packageName = pkg
        viewIdResourceName = if (title) "android:id/title" else ""
        isClickable = clickable
        isCheckable = checkable
        isEnabled = true
        isVisibleToUser = true
        setBoundsInScreen(Rect(0, 0, 1140, 140))
        shadowOf(this).setOnPerformActionListener { _, _ -> true }
        shadowOf(this).setAccessibilityWindowInfo(AccessibilityWindowInfo.obtain().also {
            shadowOf(it).setDisplayId(0)
        })
    }
    private fun page(vararg children: AccessibilityNodeInfo) = node().also { root ->
        children.forEach { shadowOf(root).addChild(it) }
    }

    @Test fun `service destination stops before shortcut row and permission controls`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val results = mutableListOf<CaptureSettingsNavigation.Result>()
        val shortcut = node("快捷启用", title = true, clickable = true)
        val permission = node("允许", clickable = true, checkable = true)
        shadowOf(service).setRootInActiveWindow(page(node("南枫记一键采集"), shortcut, permission))
        navigator.start(CaptureSettingsNavigation.Destination.SERVICE) { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
        assertEquals(listOf(CaptureSettingsNavigation.Result.OPENED), results)
        assertTrue(shadowOf(shortcut).performedActions.isEmpty())
        assertTrue(shadowOf(permission).performedActions.isEmpty())
        lifecycle.destroy()
    }

    @Test fun `navigation reads the requested display rather than another focused display`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val target = node("已下载的应用", title = true, clickable = true)
        val window = AccessibilityWindowInfo.obtain()
        shadowOf(window).setRoot(page(target))
        shadowOf(window).setDisplayId(0)
        shadowOf(window).setActive(true)
        shadowOf(window).setType(AccessibilityWindowInfo.TYPE_APPLICATION)
        shadowOf(service).setWindowsOnDisplay(0, listOf(window))
        shadowOf(service).setRootInActiveWindow(node(pkg = "other.display.app"))
        navigator.start { }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(target).performedActions)
        navigator.cancel()
        lifecycle.destroy()
    }

    @Test fun `one request navigates three public rows and stops before checkboxes`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val results = mutableListOf<CaptureSettingsNavigation.Result>()
        val downloaded = node("已下载的应用", title = true, clickable = true)
        shadowOf(service).setRootInActiveWindow(page(downloaded))
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(downloaded).performedActions)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        assertEquals(1, shadowOf(downloaded).performedActions.size)
        val appRow = node("南枫记采集快捷方式", title = true, clickable = true)
        shadowOf(service).setRootInActiveWindow(page(appRow))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(appRow).performedActions)
        val shortcutRow = node("快捷启用", title = true, clickable = true)
        val permission = node("允许", clickable = true, checkable = true)
        shadowOf(service).setRootInActiveWindow(page(node("南枫记采集快捷方式"), shortcutRow, permission))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(shortcutRow).performedActions)
        val volume = node("音量键", title = true, clickable = true, checkable = true)
        val gesture = node("双指向上滑动", title = true, clickable = true, checkable = true)
        shadowOf(service).setRootInActiveWindow(page(node("“南枫记采集快捷方式”快捷方式"), volume, gesture))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
        assertEquals(listOf(CaptureSettingsNavigation.Result.OPENED), results)
        assertTrue(shadowOf(permission).performedActions.isEmpty())
        assertTrue(shadowOf(volume).performedActions.isEmpty())
        assertTrue(shadowOf(gesture).performedActions.isEmpty())
        assertTrue(shadowOf(service).gesturesDispatched.isEmpty())
        lifecycle.destroy()
    }

    @Test fun `an accepted click without page progress is retried once after settling`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            val results = mutableListOf<CaptureSettingsNavigation.Result>()
            val appRow = node("南枫记采集快捷方式", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(appRow))
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
            assertEquals(1, shadowOf(appRow).performedActions.size)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200))
            assertEquals("ACTION_CLICK true is not proof that Settings navigated", 2,
                shadowOf(appRow).performedActions.size)
            shadowOf(service).setRootInActiveWindow(page(node("“南枫记采集快捷方式”快捷方式"),
                node("音量键", title = true, checkable = true),
                node("双指向上滑动", title = true, checkable = true)))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
            assertEquals(listOf(CaptureSettingsNavigation.Result.OPENED), results)
            assertEquals(2, shadowOf(appRow).performedActions.size)
        } finally { lifecycle.destroy() }
    }

    @Test fun `inner and outer screen rows must settle after geometry changes before clicking`() {
        for (width in listOf(1140, 2248)) {
            val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
            try {
                val service = lifecycle.get()
                val navigator = CaptureSettingsNavigator(service)
                val row = node("南枫记采集快捷方式", title = true, clickable = true)
                val hiddenOldRow = node("南枫记采集快捷方式", title = true, clickable = true).apply {
                    isVisibleToUser = false
                }
                row.setBoundsInScreen(Rect(0, 0, width, 140))
                shadowOf(service).setRootInActiveWindow(page(row, hiddenOldRow))
                navigator.start { }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
                assertTrue(shadowOf(row).performedActions.isEmpty())
                row.setBoundsInScreen(Rect(0, 100, width, 240))
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
                assertTrue("Moving row must not be clicked on width $width", shadowOf(row).performedActions.isEmpty())
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
                assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(row).performedActions)
                assertTrue(shadowOf(hiddenOldRow).performedActions.isEmpty())
                navigator.cancel()
            } finally { lifecycle.destroy() }
        }
    }

    @Test fun `return during the next page settling cancels without reopening`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            val results = mutableListOf<CaptureSettingsNavigation.Result>()
            val row = node("南枫记采集快捷方式", title = true, clickable = true)
            val source = page(row)
            shadowOf(service).setRootInActiveWindow(source)
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            val shortcuts = node("快捷启用", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(node("南枫记采集快捷方式"), shortcuts))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
            assertTrue(shadowOf(shortcuts).performedActions.isEmpty())
            shadowOf(service).setRootInActiveWindow(source)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
            assertEquals(listOf(CaptureSettingsNavigation.Result.CANCELLED), results)
            assertEquals(1, shadowOf(row).performedActions.size)
        } finally { lifecycle.destroy() }
    }

    @Test fun `no progress uses a fresh row once then stops with structural diagnostics`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            val results = mutableListOf<CaptureSettingsNavigation.Result>()
            val oldRow = node("南枫记采集快捷方式", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(oldRow))
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(800))
            val currentRow = node("南枫记采集快捷方式", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(currentRow))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
            assertEquals(1, shadowOf(oldRow).performedActions.size)
            assertEquals(1, shadowOf(currentRow).performedActions.size)
            assertEquals(listOf(CaptureSettingsNavigation.Result.UNAVAILABLE), results)
            assertTrue(navigator.diagnosticSummary().contains("click_without_progress"))
            assertFalse(navigator.diagnosticSummary().contains("南枫记"))
            assertTrue(shadowOf(service).gesturesDispatched.isEmpty())
        } finally { lifecycle.destroy() }
    }

    @Test fun `rejected navigation action stops without retrying`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            val results = mutableListOf<CaptureSettingsNavigation.Result>()
            val row = node("南枫记采集快捷方式", title = true, clickable = true)
            shadowOf(row).setOnPerformActionListener { _, _ -> false }
            shadowOf(service).setRootInActiveWindow(page(row))
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
            assertEquals(1, shadowOf(row).performedActions.size)
            assertEquals(listOf(CaptureSettingsNavigation.Result.UNAVAILABLE), results)
        } finally { lifecycle.destroy() }
    }

    @Test fun `a temporarily absent root during settings animation does not cancel navigation`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val results = mutableListOf<CaptureSettingsNavigation.Result>()
        shadowOf(service).setRootInActiveWindow(page(node("已下载的应用", title = true, clickable = true)))
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        shadowOf(service).setRootInActiveWindow(null)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        assertTrue(results.isEmpty())
        val appRow = node("南枫记采集快捷方式", title = true, clickable = true)
        shadowOf(service).setRootInActiveWindow(page(appRow))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK), shadowOf(appRow).performedActions)
        navigator.cancel()
        lifecycle.destroy()
    }

    @Test fun `back to downloaded apps ends request instead of reopening the service`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            val results = mutableListOf<CaptureSettingsNavigation.Result>()
            val appRow = node("南枫记采集快捷方式", title = true, clickable = true)
            val downloadedPage = page(appRow)
            shadowOf(service).setRootInActiveWindow(downloadedPage)
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            val shortcut = node("快捷启用", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(node("南枫记采集快捷方式"), shortcut))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            assertEquals(1, shadowOf(shortcut).performedActions.size)

            // Either system edge-back gesture or toolbar back returns to this same page.
            shadowOf(service).setRootInActiveWindow(downloadedPage)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            assertEquals("Back must not reopen the service row", 1, shadowOf(appRow).performedActions.size)
            assertEquals("Back must finish the request immediately", 1, results.size)
            assertEquals(CaptureSettingsNavigation.Result.CANCELLED, results.single())
            val downloaded = node("已下载的应用", title = true, clickable = true)
            shadowOf(service).setRootInActiveWindow(page(downloaded))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
            assertTrue(shadowOf(downloaded).performedActions.isEmpty())
            assertEquals(1, results.size)
            // Only a new explicit request can restart navigation.
            navigator.start { results += it }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
            assertEquals(1, shadowOf(downloaded).performedActions.size)
            navigator.cancel()
        } finally { lifecycle.destroy() }
    }

    @Test fun `both entry requests stop when user returns to accessibility list`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        try {
            val service = lifecycle.get()
            val navigator = CaptureSettingsNavigator(service)
            CaptureSettingsNavigation.Destination.entries.forEach { destination ->
                val results = mutableListOf<CaptureSettingsNavigation.Result>()
                val downloaded = node("已下载的应用", title = true, clickable = true)
                val accessibilityPage = page(downloaded)
                shadowOf(service).setRootInActiveWindow(accessibilityPage)
                navigator.start(destination) { results += it }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
                val appRow = node(if (destination == CaptureSettingsNavigation.Destination.SERVICE) "南枫记一键采集" else "南枫记采集快捷方式", title = true, clickable = true)
                shadowOf(service).setRootInActiveWindow(page(appRow))
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
                assertEquals(1, shadowOf(appRow).performedActions.size)
                shadowOf(service).setRootInActiveWindow(accessibilityPage)
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
                assertEquals(listOf(CaptureSettingsNavigation.Result.CANCELLED), results)
                assertEquals(1, shadowOf(downloaded).performedActions.size)
                shadowOf(service).setRootInActiveWindow(page(appRow))
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(8))
                assertEquals(1, shadowOf(appRow).performedActions.size)
            }
        } finally { lifecycle.destroy() }
    }

    @Test fun `timeout and leaving settings terminate rather than click another app`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val results = mutableListOf<CaptureSettingsNavigation.Result>()
        shadowOf(service).setRootInActiveWindow(page(node("未知设置页")))
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(7))
        assertEquals(listOf(CaptureSettingsNavigation.Result.UNAVAILABLE), results)
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        val foreign = node("已下载的应用", title = true, clickable = true, pkg = "other.app")
        shadowOf(service).setRootInActiveWindow(foreign)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(2, results.size)
        assertTrue(shadowOf(foreign).performedActions.isEmpty())
        lifecycle.destroy()
    }

    @Test fun `a checkable control or duplicated label is not a safe navigation target`() {
        val lifecycle = Robolectric.buildService(NavigationTestService::class.java).create()
        val service = lifecycle.get()
        val navigator = CaptureSettingsNavigator(service)
        val results = mutableListOf<CaptureSettingsNavigation.Result>()
        val permission = node("已下载的应用", title = true, clickable = true, checkable = true)
        shadowOf(service).setRootInActiveWindow(page(permission))
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(listOf(CaptureSettingsNavigation.Result.UNAVAILABLE), results)
        assertTrue(shadowOf(permission).performedActions.isEmpty())
        val first = node("南枫记采集快捷方式", title = true, clickable = true)
        val second = node("南枫记采集快捷方式", title = true, clickable = true)
        shadowOf(service).setRootInActiveWindow(page(first, second))
        navigator.start { results += it }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(2, results.size)
        assertTrue(shadowOf(first).performedActions.isEmpty())
        assertTrue(shadowOf(second).performedActions.isEmpty())
        lifecycle.destroy()
    }
}
