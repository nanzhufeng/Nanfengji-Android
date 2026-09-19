package com.nanzhufeng.expensecapture.data.capture

import org.junit.Assert.*
import org.junit.Test

class ShortcutProbeTest {
    private val display = ShortcutProbeDisplay(7, 1140, 2616, 0, 2, false)

    @Test fun `callbacks require consent enabled supported and current connection`() {
        val probe = ShortcutProbe(true)
        val token = probe.connect(listOf(display))
        assertFalse(probe.onShortcut(token, 7, 10))
        probe.acceptAndEnable()
        assertTrue(probe.onShortcut(token, 7, 20))
        probe.disable()
        assertFalse(probe.onShortcut(token, 7, 30))
        assertEquals(1, probe.state.value.callbackCount)
        probe.disconnect()
        assertFalse(probe.onShortcut(token, 7, 40))
        val unsupported = ShortcutProbe(false)
        unsupported.acceptAndEnable()
        val oldToken = unsupported.connect(listOf(display))
        assertFalse(unsupported.onShortcut(oldToken, 7, 10))
        assertFalse(unsupported.state.value.enabled)
    }

    @Test fun `connection and availability are not shortcut events or device acceptance`() {
        val probe = ShortcutProbe(true)
        probe.acceptAndEnable()
        val token = probe.connect(listOf(display))
        probe.availability(token, 7, true)
        assertEquals(0, probe.state.value.callbackCount)
        assertNull(probe.state.value.lastCallbackAt)
        assertFalse(probe.onShortcut(token, 99, 10))
        probe.availability(token, 7, false)
        assertTrue(probe.onShortcut(token, 7, 20))
        assertEquals(7, probe.state.value.lastDisplayId)
    }

    @Test fun `reconnect invalidates callbacks and availability from the old controller`() {
        val probe = ShortcutProbe(true)
        probe.acceptAndEnable()
        val first = probe.connect(listOf(display))
        val second = probe.connect(listOf(display.copy(id = 13)))
        assertFalse(probe.onShortcut(first, 7, 10))
        probe.availability(first, 13, true)
        assertFalse(probe.state.value.displays.single().shortcutAvailable)
        assertTrue(probe.onShortcut(second, 13, 20))
        probe.disconnect(issue = true)
        assertFalse(probe.onShortcut(second, 13, 30))
        assertTrue(probe.state.value.connectionIssue)
    }

    @Test fun `probe shows duplicate deliveries instead of masking them`() {
        val probe = ShortcutProbe(true)
        probe.acceptAndEnable()
        val token = probe.connect(listOf(display))
        assertTrue(probe.onShortcut(token, 7, 10))
        assertTrue(probe.onShortcut(token, 7, 10))
        assertEquals(2, probe.state.value.callbackCount)
        probe.resetCounters()
        assertEquals(0, probe.state.value.callbackCount)
        assertNull(probe.state.value.lastDisplayId)
    }

    @Test fun `restored choice never restores connection or callback proof`() {
        var saved = false to false
        val first = ShortcutProbe(true, saveChoice = { consent, enabled -> saved = consent to enabled })
        first.acceptAndEnable()
        assertEquals(true to true, saved)
        val second = ShortcutProbe(true, saved.first, saved.second)
        assertTrue(second.state.value.enabled)
        assertFalse(second.state.value.connected)
        assertEquals(0, second.state.value.callbackCount)
        first.disable()
        assertEquals(true to false, saved)
        assertFalse(ShortcutProbe(true, false, true).state.value.enabled)
    }
}
