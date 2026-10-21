package com.nanzhufeng.expensecapture.ui.settings

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import com.nanzhufeng.expensecapture.data.capture.ScreenCaptureAccessibilityService
import com.nanzhufeng.expensecapture.data.capture.ShortcutProbeDisplay
import com.nanzhufeng.expensecapture.data.capture.ShortcutProbeState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CaptureAccessibilitySetupTest {
    private val waiting = ShortcutProbeState(supported = true, consentAccepted = true, enabled = true)

    @Test fun enabledInAppButDisconnectedShowsTheMissingSystemStep() {
        val hint = captureSetupHint(waiting)
        assertEquals("请开启系统服务", hint.title)
        assertEquals("开启服务", hint.action)
        assertFalse(hint.instruction.contains("已下载的应用"))
    }

    @Test fun systemButtonAvailabilityDoesNotGateTheFlexibleGesture() {
        val hint = captureSetupHint(waiting.copy(connected = true,
            displays = listOf(ShortcutProbeDisplay(0, 1140, 2616, 0, 2, false))))
        assertEquals("启用采集", hint.title)
        assertFalse(hint.instruction.contains("45%"))
        assertEquals("", hint.action)
    }

    @Test fun availableSystemShortcutDoesNotReplaceTheFlexibleGestureInstruction() {
        val hint = captureSetupHint(waiting.copy(connected = true,
            displays = listOf(ShortcutProbeDisplay(0, 1140, 2616, 0, 2, true))))
        assertEquals("启用采集", hint.title)
        assertFalse(hint.instruction.contains("不需要贴住最底边"))
    }

    @Test fun callbackCountDoesNotReplaceCaptureOutcomeAndDisconnectTakesPriority() {
        val received = waiting.copy(connected = true, callbackCount = 2)
        assertEquals("启用采集", captureSetupHint(received).title)
        assertEquals(captureSetupHint(received.copy(callbackCount = 0)), captureSetupHint(received))
        assertEquals("请开启系统服务", captureSetupHint(received.copy(connected = false)).title)
    }

    @Test fun settingsExposeFlexibleGestureAndVolumeKeysButNoScreenButtonMethod() {
        val methods = captureMethodGuides()
        assertEquals(listOf("双指上划", "上下音量键"), methods.map { it.title })
        assertFalse(methods.first().description.contains("45%"))
        assertTrue(methods.last().description.contains("同时按住"))
        assertTrue(methods.last().requiresSystemSetup)
        assertFalse(methods.joinToString { it.title + it.description }.contains("悬浮按钮"))
    }

    @Test fun unsupportedAndDisabledStatesOfferNoMisleadingEnabledStatus() {
        assertEquals("暂不可用", captureSetupHint(waiting.copy(supported = false)).action)
        assertEquals("继续设置", captureSetupHint(waiting.copy(enabled = false)).action)
        assertEquals("开始设置", captureSetupHint(waiting.copy(consentAccepted = false)).action)
    }

    @Test fun opensOurServiceDetailsWithAFlattenedComponentString() {
        val context = RuntimeEnvironment.getApplication()
        val launched = mutableListOf<Intent>()
        assertEquals(CaptureSettingsDestination.SERVICE, openCaptureAccessibilitySettings(context) { launched += it })
        val intent = launched.single()
        assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", intent.action)
        assertEquals(ComponentName(context, ScreenCaptureAccessibilityService::class.java).flattenToString(),
            intent.getStringExtra(Intent.EXTRA_COMPONENT_NAME))
    }

    @Test fun vendorWithoutDetailsFallsBackToTheAccessibilityList() {
        val launched = mutableListOf<Intent>()
        val destination = openCaptureAccessibilitySettings(RuntimeEnvironment.getApplication()) {
            launched += it
            if (launched.size == 1) throw ActivityNotFoundException()
        }
        assertEquals(CaptureSettingsDestination.LIST, destination)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, launched.last().action)
        assertEquals(2, launched.size)
    }

    @Test fun blockedSettingsReturnsAnHonestManualSetupResult() {
        val destination = openCaptureAccessibilitySettings(RuntimeEnvironment.getApplication()) { throw SecurityException() }
        assertEquals(CaptureSettingsDestination.UNAVAILABLE, destination)
    }

    @Test fun shortcutEditingRequestsTheEditorNotTheServiceDetails() {
        val context = RuntimeEnvironment.getApplication()
        val launched = mutableListOf<Intent>()
        assertTrue(openCaptureShortcutSettings(context, navigate = { fail("Should use direct editor"); false }) { launched += it })
        assertEquals("android.settings.ACCESSIBILITY_SHORTCUT_SETTINGS", launched.single().action)
        assertArrayEquals(arrayOf(ComponentName(context, ScreenCaptureAccessibilityService::class.java).flattenToString()),
            launched.single().getBundleExtra(":settings:show_fragment_args")!!.getStringArray("targets"))
    }

    @Test fun protectedEditorUsesExplicitNavigationAndNeverSilentlyOpensTheList() {
        val launched = mutableListOf<Intent>()
        var navigationRequested = false
        assertTrue(openCaptureShortcutSettings(RuntimeEnvironment.getApplication(), navigate = {
            navigationRequested = true; true
        }) { launched += it; throw SecurityException() })
        assertTrue(navigationRequested)
        assertEquals(1, launched.size)
        assertFalse(openCaptureShortcutSettings(RuntimeEnvironment.getApplication(), navigate = { false }) { throw SecurityException() })
    }

    @Test fun readsEachActualBindingAndDoesNotCountAnotherServiceAsOurs() {
        val context = RuntimeEnvironment.getApplication()
        val component = ComponentName(context, ScreenCaptureAccessibilityService::class.java)
        Settings.Secure.putString(context.contentResolver, "accessibility_gesture_targets", component.flattenToString())
        Settings.Secure.putString(context.contentResolver, "accessibility_shortcut_target_service", "other.app/.Service")
        assertEquals(CaptureShortcutBindings(true, false, false), readCaptureShortcutBindings(context))
        Settings.Secure.putString(context.contentResolver, "accessibility_shortcut_target_service", component.flattenToShortString())
        assertEquals(CaptureShortcutBindings(true, true, false), readCaptureShortcutBindings(context))
    }

    @Test fun configuredStatusRequiresConsentAndARealSelectedShortcut() {
        assertEquals("未设置", captureConfigurationLabel(waiting, CaptureShortcutBindings(false, false, true)))
        assertEquals("已设置", captureConfigurationLabel(waiting, CaptureShortcutBindings(true, false, true)))
        assertEquals("已设置", captureConfigurationLabel(waiting, CaptureShortcutBindings(false, true, true)))
        assertEquals("未设置", captureConfigurationLabel(waiting, CaptureShortcutBindings(true, true, false)))
        assertEquals("未设置", captureConfigurationLabel(waiting.copy(enabled = false), CaptureShortcutBindings(true, true, true)))
        assertEquals("未设置", captureConfigurationLabel(waiting.copy(consentAccepted = false), CaptureShortcutBindings(true, true, true)))
    }

    @Test fun selectedServiceIsOffWhenSystemAccessibilityIsOff() {
        val context = RuntimeEnvironment.getApplication()
        val component = ComponentName(context, ScreenCaptureAccessibilityService::class.java)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, component.flattenToString())
        Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        assertEquals(false, readCaptureShortcutBindings(context).serviceEnabled)
        Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        assertEquals(true, readCaptureShortcutBindings(context).serviceEnabled)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "other.app/.Service")
        assertEquals(false, readCaptureShortcutBindings(context).serviceEnabled)
    }

    @Test fun serviceButtonShowsActualSwitchInsteadOfNavigationOrStaleConnectionState() {
        val on = CaptureShortcutBindings(true, false, true)
        val off = on.copy(serviceEnabled = false)
        assertEquals("采集开关 · 已开启", captureServiceButtonLabel(waiting.copy(connected = true), on))
        assertEquals("采集开关 · 未开启", captureServiceButtonLabel(waiting.copy(connected = true), off))
        assertEquals("未设置", captureConfigurationLabel(waiting.copy(connected = true), off))
        assertEquals("采集开关 · 未开启", captureServiceButtonLabel(waiting.copy(enabled = false), on))
        assertEquals("采集开关 · 未开启", captureServiceButtonLabel(waiting.copy(consentAccepted = false), on))
        assertEquals("采集开关 · 状态未知", captureServiceButtonLabel(waiting.copy(connected = true), on.copy(serviceEnabled = null)))
    }
    @Test fun authorizedServiceWithoutEitherShortcutNeverClaimsEnabled() {
        val state = waiting.copy(connected = true)
        assertEquals("采集开关 · 未设置", captureServiceButtonLabel(state, CaptureShortcutBindings(false, false, true)))
    }

    @Test fun configuredButDisconnectedReportsConnectionInsteadOfEnabled() {
        val bindings = CaptureShortcutBindings(true, false, true)
        assertEquals("采集开关 · 连接中", captureServiceButtonLabel(waiting, bindings))
        assertEquals("采集开关 · 连接异常", captureServiceButtonLabel(waiting.copy(connectionIssue = true), bindings))
        assertEquals("采集开关 · 已开启", captureServiceButtonLabel(waiting.copy(connected = true), bindings))
    }

}
