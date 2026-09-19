package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LegacyScreenshotRetirementTest {
    @Test fun upgradeAndRestoredSettingsCannotRestartAlbumWatchingOrDeletion() {
        val context = RuntimeEnvironment.getApplication()
        val stored = context.getSharedPreferences("screenshot_capture", Context.MODE_PRIVATE)
        stored.edit().putBoolean("enabled", true).putBoolean("desired_enabled", true)
            .putBoolean("auto_delete_enabled", true).putString("seen_id_order", "41,42").commit()
        val settings = SharedPreferencesScreenshotCapturePreferences(context)
        assertFalse(settings.settings.value.enabled)
        assertFalse(settings.settings.value.autoDeleteEnabled)
        assertFalse(settings.desiredEnabled())
        assertEquals(setOf(41L, 42L), settings.seenIds())
        settings.enable(1234L)
        settings.setAutoDeleteEnabled(true)
        assertTrue(settings.replaceDesiredEnabled(true))
        assertFalse(settings.settings.value.enabled)
        assertFalse(settings.settings.value.autoDeleteEnabled)
        assertFalse(settings.desiredEnabled())
    }

    @Test fun reconciliationCancelsOldJobsAndDirectSchedulingCannotBringThemBack() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("screenshot_capture", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).commit()
        val scheduler = context.getSystemService(JobScheduler::class.java)
        listOf(34111, 34112, 34113).forEach { id ->
            scheduler.schedule(JobInfo.Builder(id, ComponentName(context, ScreenshotCaptureJobService::class.java))
                .setMinimumLatency(1000).build())
        }
        assertEquals(3, scheduler.allPendingJobs.size)
        ScreenshotCaptureTriggerScheduler.reconcileDesiredState(context)
        assertTrue(scheduler.allPendingJobs.isEmpty())
        ScreenshotCaptureTriggerScheduler.ensureScheduled(context)
        ScreenshotCaptureTriggerScheduler.rearmAfterProcessing(context, 34111)
        assertTrue(scheduler.allPendingJobs.isEmpty())
    }
}
