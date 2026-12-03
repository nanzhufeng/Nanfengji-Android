package com.nanzhufeng.expensecapture.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nanzhufeng.expensecapture.data.capture.*
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ShortcutProbeTestApplication::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CaptureControlInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as ShortcutProbeTestApplication
    private val probe get() = app.shortcutProbe
    private val owner = Any()

    @After fun cleanup() { CaptureShortcutConnection.disconnect(owner) }

    private fun systemAuthorization(authorized: Boolean) {
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            if (authorized) CaptureComponents.service(app).flattenToString() else "")
        Settings.Secure.putString(app.contentResolver, "accessibility_gesture_targets",
            CaptureComponents.shortcut(app).flattenToString())
    }

    private fun show() {
        compose.setContent { ExpenseCaptureTheme { OneShotCaptureSettingsScreen(onBack = {}) } }
    }

    @Test fun savedGestureWithoutPermissionCanContinueOrCancelButNeverLooksEnabled() {
        probe.acceptAndEnable()
        systemAuthorization(false)
        show()
        compose.onNodeWithText("待授权").assertIsDisplayed()
        compose.onNodeWithText("已开启").assertDoesNotExist()
        compose.onNodeWithText("继续开启").performClick()
        compose.runOnIdle {
            val intent = shadowOf(app).nextStartedActivity
            assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", intent.action)
            assertEquals(CaptureComponents.service(app).flattenToString(), intent.getStringExtra(Intent.EXTRA_COMPONENT_NAME))
            assertFalse(readCaptureSystemAccess(app).serviceEnabled!!)
        }
        // Returning/cancelling the system prompt does not fabricate success.
        compose.onNodeWithText("待授权").assertIsDisplayed()
        compose.onNodeWithText("取消开启").performClick()
        compose.onNodeWithText("已关闭").assertIsDisplayed()
        compose.runOnIdle { assertFalse(probe.state.value.enabled) }
    }

    @Test fun duplicateGestureIsDetectedAndRepairKeepsServiceAuthorization() {
        probe.acceptAndEnable()
        probe.connect(listOf(ShortcutProbeDisplay(0, 412, 915, 0, 2, false)))
        systemAuthorization(true)
        val shortcut = CaptureComponents.shortcut(app).flattenToString()
        val worker = CaptureComponents.service(app).flattenToString()
        val key = "accessibility_gesture_targets"
        Settings.Secure.putString(app.contentResolver, key, "$worker:$shortcut")

        show()
        compose.onNodeWithText("双指手势设置冲突").assertIsDisplayed()
        compose.onNodeWithText("已开启").assertDoesNotExist()
        compose.onNodeWithText("修正双指手势").performClick()
        compose.runOnIdle {
            val intent = shadowOf(app).nextStartedActivity
            assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", intent.action)
            assertEquals(worker, intent.getStringExtra(Intent.EXTRA_COMPONENT_NAME))
            assertEquals("$worker:$shortcut", Settings.Secure.getString(app.contentResolver, key))
            assertTrue(readCaptureSystemAccess(app).serviceEnabled == true)
            Settings.Secure.putString(app.contentResolver, key, shortcut)
        }
        compose.onNodeWithText("已开启").assertIsDisplayed()
        compose.onNodeWithText("双指手势设置冲突").assertDoesNotExist()
    }

    @Test fun sharedGestureIsReportedAndVolumeOnlyRemainsReady() {
        probe.acceptAndEnable()
        probe.connect(listOf(ShortcutProbeDisplay(0, 412, 915, 0, 2, false)))
        systemAuthorization(true)
        val shortcut = CaptureComponents.shortcut(app).flattenToString()
        val gestureKey = "accessibility_gesture_targets"
        val volumeKey = "accessibility_shortcut_target_service"
        // Android built-in shortcut targets can use a feature ID instead of a flattened component.
        val otherTarget = "com.android.server.accessibility.MagnificationController"
        Settings.Secure.putString(app.contentResolver, gestureKey, "$shortcut:$otherTarget")
        Settings.Secure.putString(app.contentResolver, volumeKey, shortcut)

        show()
        compose.onNodeWithText("双指手势有多个目标").assertIsDisplayed()
        compose.onNodeWithText("查看手势设置").performClick()
        compose.runOnIdle {
            assertEquals("android.settings.ACCESSIBILITY_SHORTCUT_SETTINGS", shadowOf(app).nextStartedActivity.action)
            assertEquals("$shortcut:$otherTarget", Settings.Secure.getString(app.contentResolver, gestureKey))
            assertEquals(shortcut, Settings.Secure.getString(app.contentResolver, volumeKey))
            Settings.Secure.putString(app.contentResolver, gestureKey, otherTarget)
        }
        compose.onNodeWithText("双指手势有多个目标").assertDoesNotExist()
        compose.onNodeWithText("已开启").assertIsDisplayed()
    }

    @Test fun readyControlStopsTheWorkerAndNextEnableRechecksAuthorization() {
        probe.acceptAndEnable()
        probe.connect(listOf(ShortcutProbeDisplay(0, 412, 915, 0, 2, false)))
        systemAuthorization(true)
        var stopped = 0
        CaptureShortcutConnection.connect(owner, stop = {
            stopped++
            probe.disconnect()
            systemAuthorization(false)
        }) { true }
        show()
        compose.onNodeWithText("已开启").assertIsDisplayed()
        compose.onNodeWithText("关闭一键采集").performClick()
        compose.onNodeWithText("已关闭").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, stopped)
            assertFalse(probe.state.value.enabled)
            assertFalse(CaptureShortcutConnection.request(0))
        }
        compose.onNodeWithText("开启一键采集").performClick()
        compose.onNodeWithText("待授权").assertIsDisplayed()
        compose.onNodeWithText("已开启").assertDoesNotExist()
    }
}
