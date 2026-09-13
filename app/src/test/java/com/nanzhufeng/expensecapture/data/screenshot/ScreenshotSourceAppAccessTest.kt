package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.os.Process
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScreenshotSourceAppAccessTest {
    @Test fun `permission revocation and missing history cannot admit screenshots`() {
        val app = RuntimeEnvironment.getApplication()
        val access = ScreenshotSourceAppAccess(app)
        val ops = shadowOf(app.getSystemService(AppOpsManager::class.java))
        ops.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_IGNORED)
        assertFalse(access.isGranted())
        assertFalse(access.allowsAt(System.currentTimeMillis()))
        ops.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        assertTrue(access.isGranted())
        assertFalse(access.allowsAt(System.currentTimeMillis()))
    }

    @Test fun `missing usage access defers a screenshot instead of treating it as permanently irrelevant`() {
        val app = RuntimeEnvironment.getApplication()
        val access = ScreenshotSourceAppAccess(app)
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_IGNORED)

        assertEquals(
            ScreenshotSourceAdmission.DEFER_UNTIL_ACCESS_GRANTED,
            access.admissionAt(System.currentTimeMillis())
        )
    }

    @Test fun `granted access with no attributable foreground remains pending instead of being mislabeled`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)

        assertEquals(
            ScreenshotSourceAdmission.INDETERMINATE,
            ScreenshotSourceAppAccess(app).admissionAt(System.currentTimeMillis())
        )
    }

    @Test fun `only a confirmed disallowed source advances the seen cursor`() {
        assertFalse(ScreenshotCaptureAdmissionPolicy.shouldMarkSeenForSource(
            ScreenshotSourceAdmission.DEFER_UNTIL_ACCESS_GRANTED))
        assertFalse(ScreenshotCaptureAdmissionPolicy.shouldMarkSeenForSource(
            ScreenshotSourceAdmission.INDETERMINATE))
        assertTrue(ScreenshotCaptureAdmissionPolicy.shouldMarkSeenForSource(
            ScreenshotSourceAdmission.REJECT))
    }

    @Test fun `delayed scan uses screenshot time not current foreground`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        val usage = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        fun event(pkg: String, type: Int, offset: Long) {
            usage.addEvent(EventBuilder.buildEvent().setPackage(pkg).setClass("Main")
                .setEventType(type).setTimeStamp(now + offset).build())
        }
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_RESUMED, -5000)
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_PAUSED, -3000)
        event(app.packageName, UsageEvents.Event.ACTIVITY_RESUMED, -2999)
        val access = ScreenshotSourceAppAccess(app)
        assertTrue(access.allowsAt(now - 4000))
        assertFalse(access.allowsAt(now - 2000))
        assertFalse(access.allowsAt(now))
    }

    @Test fun `launcher transition at screenshot time preserves the just interrupted allowed source`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        val usage = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        fun event(pkg: String, type: Int, offset: Long) {
            usage.addEvent(EventBuilder.buildEvent().setPackage(pkg).setClass("Main")
                .setEventType(type).setTimeStamp(now + offset).build())
        }
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_RESUMED, -6_000)
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_PAUSED, -10)
        event("com.android.launcher", UsageEvents.Event.ACTIVITY_RESUMED, 0)

        assertEquals(ScreenshotSourceAdmission.ALLOW, ScreenshotSourceAppAccess(app).admissionAt(now))
    }

    @Test fun `launcher transition published after capture still preserves an allowed source`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        val usage = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        fun event(pkg: String, type: Int, offset: Long) {
            usage.addEvent(EventBuilder.buildEvent().setPackage(pkg).setClass("Main")
                .setEventType(type).setTimeStamp(now + offset).build())
        }
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_RESUMED, -6_000)
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_PAUSED, 180)
        event("com.android.launcher", UsageEvents.Event.ACTIVITY_RESUMED, 220)

        assertEquals(ScreenshotSourceAdmission.ALLOW, ScreenshotSourceAppAccess(app).admissionAt(now))
    }

    @Test fun `real switch to an unlisted app is never accepted as a system screenshot transition`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        val usage = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        fun event(pkg: String, type: Int, offset: Long) {
            usage.addEvent(EventBuilder.buildEvent().setPackage(pkg).setClass("Main")
                .setEventType(type).setTimeStamp(now + offset).build())
        }
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_RESUMED, -6_000)
        event("com.taobao.taobao", UsageEvents.Event.ACTIVITY_PAUSED, -10)
        event("com.android.chrome", UsageEvents.Event.ACTIVITY_RESUMED, 0)

        assertEquals(ScreenshotSourceAdmission.REJECT, ScreenshotSourceAppAccess(app).admissionAt(now))
    }
}
