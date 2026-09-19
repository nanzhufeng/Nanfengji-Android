package com.nanzhufeng.expensecapture.data.capture

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class ShortcutProbeManifestTest {
    private val android = "http://schemas.android.com/apk/res/android"
    private fun xml(path: String) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
    }.newDocumentBuilder().parse(File("src/main/$path"))

    @Test fun `capture service cannot intercept touchscreen input or inject replacement clicks`() {
        val services = xml("AndroidManifest.xml").getElementsByTagName("service")
        val service = (0 until services.length).map { services.item(it) as Element }
            .find { it.getAttributeNS(android, "name") == ".data.capture.ScreenCaptureAccessibilityService" }
        assertNotNull("Capture requires a system-bound shortcut service", service)
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", service!!.getAttributeNS(android, "permission"))
        assertEquals("@bool/screen_capture_service_supported", service.getAttributeNS(android, "enabled"))
        val config = xml("res/xml/screen_capture_accessibility_service.xml").documentElement
        val flags = config.getAttributeNS(android, "accessibilityFlags")
        assertTrue(flags.contains("flagRequestAccessibilityButton"))
        assertTrue(flags.contains("flagRetrieveInteractiveWindows"))
        assertFalse(flags.contains("flagRequestTouchExplorationMode"))
        assertFalse(flags.contains("flagRequestMultiFingerGestures"))
        assertFalse(flags.contains("flagSendMotionEvents"))
        assertFalse(flags.contains("flagRequest2FingerPassthrough"))
        assertEquals("true", config.getAttributeNS(android, "canRetrieveWindowContent"))
        assertEquals("true", config.getAttributeNS(android, "canTakeScreenshot"))
        assertEquals("false", config.getAttributeNS(android, "canRequestTouchExplorationMode"))
        assertEquals("false", config.getAttributeNS(android, "canPerformGestures"))
        assertEquals("false", config.getAttributeNS(android, "isAccessibilityTool"))
    }

    @Test fun `review process bridge is private and handled in the main process`() {
        val receivers = xml("AndroidManifest.xml").getElementsByTagName("receiver")
        val receiver = (0 until receivers.length).map { receivers.item(it) as Element }
            .single { it.getAttributeNS(android, "name") == ".ui.capture.review.CaptureReviewPromptReceiver" }
        assertEquals("false", receiver.getAttributeNS(android, "exported"))
        assertEquals("", receiver.getAttributeNS(android, "process"))
    }

    @Test fun `service is unavailable below Android 14`() {
        fun supported(path: String) = xml(path).getElementsByTagName("bool").item(0).textContent.trim()
        assertEquals("false", supported("res/values/screen_capture.xml"))
        assertEquals("true", supported("res/values-v34/screen_capture.xml"))
    }
}
