package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import android.os.Looper
import android.view.WindowManager
import com.nanzhufeng.expensecapture.feedback.DynamicIslandView
import com.nanzhufeng.expensecapture.feedback.DynamicIslandWindow
import com.nanzhufeng.expensecapture.feedback.IslandKind
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.*
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScreenshotTerminalCancellationTest {
    @Test fun cancelledDelayedTerminalKeepsProcessingSafetyTimeout() = runTest {
        val context = RuntimeEnvironment.getApplication()
        ShadowSettings.setCanDrawOverlays(true)
        val overlay = ScreenshotCaptureOverlay(context)
        val island = DynamicIslandWindow.overlay(context)
        try {
            overlay.showProcessing()
            shadowOf(Looper.getMainLooper()).idle()
            val result = async {
                withTimeoutOrNull(100) { overlay.showAndAwait(ScreenshotCaptureDecision.IMPORTED) }
            }
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()
            advanceTimeBy(101)
            runCurrent()
            assertNull(result.await())
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1300))
            assertEquals(IslandKind.PROCESSING, island.visibleNotice?.kind)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9))
            assertNull("取消结果提示后，采集中也必须按安全时限退出", island.visibleNotice)
        } finally {
            island.close()
        }
    }

    @Test fun activeTerminalStillShowsSuccess() = runTest {
        val context = RuntimeEnvironment.getApplication()
        ShadowSettings.setCanDrawOverlays(true)
        val overlay = ScreenshotCaptureOverlay(context)
        val island = DynamicIslandWindow.overlay(context)
        try {
            val result = async { overlay.showAndAwait(ScreenshotCaptureDecision.IMPORTED, captureKey = "current") }
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()
            runCurrent()
            assertTrue(result.await())
            assertEquals(IslandKind.SUCCESS, island.visibleNotice?.kind)
        } finally {
            island.close()
        }
    }

    @Test fun timedOutTerminalMustNotAppearWhenTheMainThreadResumes() = runTest {
        val context = RuntimeEnvironment.getApplication()
        ShadowSettings.setCanDrawOverlays(true)
        val overlay = ScreenshotCaptureOverlay(context)
        val result = async {
            withTimeoutOrNull(100) {
                overlay.showAndAwait(ScreenshotCaptureDecision.IMPORTED, captureKey = "old-capture")
            }
        }
        runCurrent()
        advanceTimeBy(101)
        runCurrent()
        assertNull(result.await())
        try {
            shadowOf(Looper.getMainLooper()).idle()
            val windows = Shadow.extract<ShadowWindowManagerImpl>(context.getSystemService(WindowManager::class.java))
            assertFalse("已超时的旧采集不能在主线程恢复后补弹成功", windows.views.any { it is DynamicIslandView })
        } finally {
            overlay.dismiss()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
