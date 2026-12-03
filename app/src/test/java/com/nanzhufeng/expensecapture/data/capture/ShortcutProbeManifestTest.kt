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

    @Test fun `system shortcut retains its old identity independently of the worker service`() {
        val manifest = xml("AndroidManifest.xml")
        val aliases = manifest.getElementsByTagName("activity-alias")
        val alias = (0 until aliases.length).map { aliases.item(it) as Element }
            .singleOrNull { it.getAttributeNS(android, "name") == ".data.capture.ScreenCaptureAccessibilityService" }
        assertNotNull("The existing shortcut identity must also resolve to an independent system target", alias)
        assertEquals(".data.capture.CaptureShortcutActivity", alias!!.getAttributeNS(android, "targetActivity"))
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", alias.getAttributeNS(android, "permission"))
        assertEquals("true", alias.getAttributeNS(android, "exported"))
        assertEquals("@bool/screen_capture_service_supported", alias.getAttributeNS(android, "enabled"))
        val categories = alias.getElementsByTagName("category")
        assertTrue((0 until categories.length).any {
            (categories.item(it) as Element).getAttributeNS(android, "name") == "android.intent.category.ACCESSIBILITY_SHORTCUT_TARGET"
        })
        val metadata = alias.getElementsByTagName("meta-data").item(0) as Element
        assertEquals("android.accessibilityshortcut.target", metadata.getAttributeNS(android, "name"))
        val config = xml("res/xml/screen_capture_accessibility_service.xml").documentElement
        assertFalse("The platform deletes button-service targets on transient unbind",
            config.getAttributeNS(android, "accessibilityFlags").contains("flagRequestAccessibilityButton"))
    }

    @Test fun `shortcut activity and service authorization have distinct component identities`() {
        val manifest = xml("AndroidManifest.xml")
        fun names(tag: String): Set<String> {
            val nodes = manifest.getElementsByTagName(tag)
            return (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(android, "name") }.toSet()
        }
        assertTrue("A shared identity opens the shortcut page instead of the service permission page",
            names("activity-alias").intersect(names("service")).isEmpty())
    }

    @Test fun `system shortcut cannot bring the ledger task in front of the capture source`() {
        val activities = xml("AndroidManifest.xml").getElementsByTagName("activity")
        val shortcut = (0 until activities.length).map { activities.item(it) as Element }
            .single { it.getAttributeNS(android, "name") == ".data.capture.CaptureShortcutActivity" }
        // NoDisplay hides a window, not its task. NEW_TASK must not reuse MainActivity's affinity.
        assertTrue("An absent affinity inherits the ledger task", shortcut.hasAttributeNS(android, "taskAffinity"))
        assertEquals("", shortcut.getAttributeNS(android, "taskAffinity"))
        assertEquals("true", shortcut.getAttributeNS(android, "excludeFromRecents"))
        assertEquals("@android:style/Theme.NoDisplay", shortcut.getAttributeNS(android, "theme"))
    }

    @Test fun `capture service cannot intercept touchscreen input or inject replacement clicks`() {
        val services = xml("AndroidManifest.xml").getElementsByTagName("service")
        val service = (0 until services.length).map { services.item(it) as Element }
            .find { it.getAttributeNS(android, "name") == ".data.capture.CaptureWorkerAccessibilityService" }
        assertNotNull("Capture requires a system-bound shortcut service", service)
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", service!!.getAttributeNS(android, "permission"))
        assertEquals("@bool/screen_capture_service_supported", service.getAttributeNS(android, "enabled"))
        val config = xml("res/xml/screen_capture_accessibility_service.xml").documentElement
        val flags = config.getAttributeNS(android, "accessibilityFlags")
        assertFalse(flags.contains("flagRequestAccessibilityButton"))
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
