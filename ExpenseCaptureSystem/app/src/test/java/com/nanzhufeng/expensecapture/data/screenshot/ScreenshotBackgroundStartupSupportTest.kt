package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotBackgroundStartupSupportTest {
    @Test
    fun `color os current and legacy autostart pages are tried before generic settings`() {
        val targets = ScreenshotBackgroundStartupSupport.vendorAutostartTargets("OPPO")

        assertEquals("com.oplus.battery", targets.first().packageName)
        assertEquals(
            "com.oplus.startupapp.view.StartupAppListActivity",
            targets.first().className
        )
        assertTrue(targets.any { it.packageName == "com.coloros.safecenter" })
    }

    @Test
    fun `major android vendors have explicit autostart destinations`() {
        listOf("Xiaomi", "Redmi", "vivo", "iQOO", "Huawei", "Honor").forEach { vendor ->
            assertTrue("missing target for $vendor", ScreenshotBackgroundStartupSupport.vendorAutostartTargets(vendor).isNotEmpty())
        }
        assertTrue(ScreenshotBackgroundStartupSupport.vendorAutostartTargets("Google").isEmpty())
    }

    @Test
    fun `unsupported or protected vendor pages fall back to this app before generic settings`() {
        val fallbacks = ScreenshotBackgroundStartupSupport.fallbackSettings()

        assertEquals(
            listOf(
                ScreenshotBackgroundStartupSupport.SettingsDestination.APP_DETAILS,
                ScreenshotBackgroundStartupSupport.SettingsDestination.APP_LIST,
                ScreenshotBackgroundStartupSupport.SettingsDestination.SYSTEM_SETTINGS
            ),
            fallbacks.map { it.destination }
        )
        assertTrue(fallbacks.first().packageScoped)
    }

    @Test
    fun `color os guidance describes the consequence and exact user task`() {
        val guidance = ScreenshotBackgroundStartupSupport.guidance("OPPO")

        assertTrue(guidance.required)
        assertTrue(guidance.message.contains("自启动"))
        assertTrue(guidance.message.contains("等到打开 App 才处理"))
        assertEquals("打开系统位置", guidance.actionLabel)
    }
}
