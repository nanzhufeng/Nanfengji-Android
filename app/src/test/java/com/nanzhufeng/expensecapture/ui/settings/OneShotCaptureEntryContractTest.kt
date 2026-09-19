package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class OneShotCaptureEntryContractTest {
    @Test fun twoDistinctDestinationsWithoutBottomSnackbarOrSilentServiceRedirect() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/OneShotCaptureSettingsScreen.kt").readText()
        assertFalse(source.contains("SnackbarHost"))
        assertFalse(source.contains("showSnackbar"))
        assertFalse(source.contains("|| !state.connected"))
        assertTrue(source.contains("requestSettings(false)"))
        assertTrue(source.contains("requestSettings(true)"))
        assertTrue(source.contains("手势与按键"))
        assertTrue(source.contains("openCaptureAccessibilitySettings(context)"))
        assertTrue(source.contains("openCaptureShortcutSettings(context)"))
    }
}
