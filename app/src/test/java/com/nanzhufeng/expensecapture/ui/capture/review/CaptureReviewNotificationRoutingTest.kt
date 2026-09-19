package com.nanzhufeng.expensecapture.ui.capture.review

import android.app.Application
import android.app.NotificationManager
import com.nanzhufeng.expensecapture.MainActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = Application::class)
class CaptureReviewNotificationRoutingTest {
    @Test fun differentTasksWithTheSameHashKeepTheirOwnReviewDestinations() {
        val context = RuntimeEnvironment.getApplication()
        val presenter = CaptureReviewPromptPresenter(context, isMainProcess = { true })
        assertEquals("Aa".hashCode(), "BB".hashCode())
        presenter.present("Aa", null)
        presenter.present("BB", null)
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals("两笔待核对不能互相覆盖通知", 2, notifications.size)
        val destinations = notifications.map {
            shadowOf(it.contentIntent).savedIntent.getStringExtra(MainActivity.EXTRA_CAPTURE_REVIEW_TASK_KEY)
        }.toSet()
        assertEquals(setOf("Aa", "BB"), destinations)
    }
}
