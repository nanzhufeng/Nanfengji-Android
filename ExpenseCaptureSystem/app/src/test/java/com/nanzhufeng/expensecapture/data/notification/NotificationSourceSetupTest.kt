package com.nanzhufeng.expensecapture.data.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NotificationSourceSetupTest {
    @Test
    fun platformSetup_isShownAsStoppedEvenWhenThePlatformIsInstalled() {
        val source = NotificationSourceSetupReducer.reduce(
            platform = NotificationSourcePlatform.ALIPAY,
            installedPackages = setOf(NotificationSourcePlatform.ALIPAY.packageName),
            guidedPlatformIds = emptySet(),
            evidence = emptyList()
        )

        assertEquals(NotificationSourceSetupStatus.UNAVAILABLE, source.status)
        assertEquals("通知录入已停用", source.status.displayText())
    }

    @Test
    fun manifest_declaresEveryNotificationSourcePackageForVisibility() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        NotificationSourcePlatform.entries.forEach { platform ->
            assertTrue(
                "Manifest must declare ${platform.packageName} for package visibility",
                manifest.contains("android:name=\"${platform.packageName}\"")
            )
        }
    }

    @Test
    fun manifest_doesNotRegisterTheNotificationListener() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertFalse(manifest.contains("ExpenseNotificationListenerService"))
    }

    @Test
    fun allPlatformNotificationPackages_areDisabledForLedgerCapture() {
        NotificationSourcePlatform.entries.forEach { platform ->
            assertFalse(
                "通知录入已停用，不应接受${platform.displayName}的系统通知",
                isSupportedNotificationSourcePackage(platform.packageName)
            )
        }
        assertFalse(isSupportedNotificationSourcePackage("com.github.kr328.clash"))
    }
}
